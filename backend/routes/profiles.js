const express = require('express');
const fs = require('node:fs');
const path = require('node:path');
const { randomUUID } = require('node:crypto');
const sharp = require('sharp');
const { requireUser } = require('../middleware/require-user');

const strings = { displayName: 60, username: 24, bio: 180, statusText: 64, school: 100, major: 80, className: 48, birthDate: 10 };
const flags = ['showBio', 'showStudy', 'showBirth'];
const idPattern = /^[0-9a-f-]{36}$/;

function valid(body) {
    if (!body || typeof body !== 'object' || Array.isArray(body)) return false;
    for (const [key, value] of Object.entries(body)) {
        if (flags.includes(key)) {
            if (typeof value !== 'boolean') return false;
        } else if (!Object.hasOwn(strings, key) || typeof value !== 'string' || value.length > strings[key]
            || (value && !value.trim()) || /[\x00-\x1f\x7f\p{Cs}]/u.test(value)) return false;
        else body[key] = value.trim();
    }
    if (!body.displayName || (body.username && !/^[a-zA-Z][a-zA-Z0-9_]{2,23}$/.test(body.username))) return false;
    if (body.birthDate) {
        const date = new Date(body.birthDate);
        if (!/^\d{4}-\d{2}-\d{2}$/.test(body.birthDate) || body.birthDate < '1900-01-01'
                || !Number.isFinite(+date) || date > new Date() || date.toISOString().slice(0, 10) !== body.birthDate) return false;
    }
    return true;
}

function profileRouter(db, authenticate, publish, databasePath) {
    const router = express.Router();
    const guard = requireUser(authenticate);
    const directory = path.resolve(databasePath + '.media');
    const file = (key, thumb = false) => {
        if (!idPattern.test(key)) throw new Error('Invalid asset');
        return path.join(directory, key + (thumb ? '-thumb' : '') + '.jpg');
    };
    const remove = key => {
        if (key) for (const thumb of [false, true]) {
            fs.promises.unlink(file(key, thumb)).catch(error => {
                if (error.code !== 'ENOENT') console.warn('Profile media cleanup failed');
            });
        }
    };
    const columns = db.prepare(`SELECT a.id, a.displayName, p.username, p.bio, p.status_text AS statusText,
        p.school, p.major, p.class_name AS className, p.birth_date AS birthDate, p.show_bio AS showBio,
        p.show_study AS showStudy, p.show_birth AS showBirth, p.avatar, p.cover, p.updated_at AS updatedAt
        FROM account_users a LEFT JOIN profiles p ON p.user_id=a.id WHERE a.id=?`);
    const posts = db.prepare('SELECT id,body,created_at AS createdAt FROM feed_posts WHERE author_id=? ORDER BY created_at DESC,id DESC LIMIT 20');
    const count = db.prepare('SELECT count(*) AS n FROM feed_posts WHERE author_id=?');
    const stats = db.prepare(`SELECT (SELECT count(*) FROM contacts WHERE owner_id=?) AS contacts,
        (SELECT count(*) FROM memberships m JOIN conversations c ON c.id=m.conversation_id
            WHERE c.type='GROUP' AND m.user_id=?) AS groups`);
    const friend = db.prepare('SELECT 1 FROM contacts WHERE owner_id=? AND contact_user_id=?');
    function read(actor, id) {
        const row = columns.get(id);
        if (!row) return null;
        const { avatar, cover, ...result } = row;
        result.hasAvatar = !!avatar;
        result.hasCover = !!cover;
        result.postCount = count.get(id).n;
        result.posts = posts.all(id);
        result.mine = actor === id;
        if (result.mine) {
            Object.assign(result, stats.get(id, id));
            result.showBio = row.showBio !== 0;
            result.showBirth = !!row.showBirth;
            result.showStudy = !!row.showStudy;
        } else {
            result.contact = !!friend.get(actor, id);
            if (!row.showBio) { delete result.bio; delete result.statusText; }
            if (!row.showStudy) { delete result.school; delete result.major; delete result.className; }
            if (!row.showBirth) delete result.birthDate;
            for (const key of flags) delete result[key];
        }
        return result;
    }
    function save(id, action) {
        db.exec('BEGIN IMMEDIATE');
        let version;
        try {
            version = Math.max(Date.now(), (columns.get(id).updatedAt || 0) + 1);
            db.prepare(`INSERT INTO profiles (user_id,updated_at) VALUES (?,?)
                ON CONFLICT(user_id) DO UPDATE SET updated_at=excluded.updated_at`).run(id, version);
            action();
            db.exec('COMMIT');
        } catch (error) {
            db.exec('ROLLBACK');
            throw error;
        }
        publish(id, version);
    }
    const fail = (res, status, code) => res.status(status).json({ error: { code } });
    router.use((req, res, next) => { res.set('Cache-Control', 'private, no-store'); next(); }, guard);
    router.get('/:id', (req, res) => {
        const actor = req.auth.userId;
        const result = read(actor, req.params.id === 'me' ? actor : req.params.id);
        return result ? res.json(result) : fail(res, 404, 'NOT_FOUND');
    });
    router.put('/me', express.json({ limit: '8kb' }), guard, (req, res) => {
        const id = req.auth.userId;
        const b = req.body;
        if (!valid(b)) return fail(res, 400, 'INVALID_PROFILE');
        const old = read(id, id);
        const v = { ...old, ...b };
        if (v.username && db.prepare('SELECT 1 FROM profiles WHERE username=? AND user_id<>?').get(v.username, id))
            return fail(res, 409, 'USERNAME_TAKEN');
        save(id, () => {
            db.prepare('UPDATE account_users SET displayName=? WHERE id=?').run(v.displayName, id);
            db.prepare(`UPDATE profiles SET username=?,bio=?,status_text=?,school=?,major=?,class_name=?,
              birth_date=?,show_bio=?,show_study=?,show_birth=? WHERE user_id=?`).run(
                v.username || null, v.bio || null, v.statusText || null, v.school || null, v.major || null,
                v.className || null, v.birthDate || null, +v.showBio, +v.showStudy, +v.showBirth, id);
        });
        res.json(read(id, id));
    });
    function kind(req, res, next) {
        if (!['avatar','cover'].includes(req.params.kind)) return fail(res, 404, 'NOT_FOUND');
        next();
    }
    router.get('/:id/:kind', kind, (req, res) => {
        const id = req.params.id === 'me' ? req.auth.userId : req.params.id;
        const asset = columns.get(id)?.[req.params.kind];
        if (!asset) return fail(res, 404, 'NO_IMAGE');
        res.set('X-Content-Type-Options', 'nosniff');
        res.sendFile(file(asset, req.query.size === 'thumb' && req.params.kind === 'avatar'), { cacheControl: false });
    });
    function replace(req, res, key) {
        const id = req.auth.userId;
        const field = req.params.kind;
        const previous = columns.get(id)[field];
        save(id, () => db.prepare('UPDATE profiles SET ' + field + '=? WHERE user_id=?').run(key, id));
        remove(previous);
        res.json(read(id, id));
    }
    router.delete('/me/:kind', kind, (req, res) => replace(req, res, null));
    router.put('/me/:kind', kind, express.raw({ type: 'image/jpeg', limit: '2mb', inflate: false }), guard,
        async (req, res) => {
            if (!Buffer.isBuffer(req.body)) return fail(res, 415, 'JPEG_REQUIRED');
            const avatar = req.params.kind === 'avatar';
            const width = avatar ? 512 : 1280;
            const height = avatar ? 512 : 640;
            let image;
            try {
                const input = sharp(req.body, { limitInputPixels: 4096 * 4096, failOn: 'warning' });
                const meta = await input.metadata();
                if (meta.format !== 'jpeg' || !meta.width || !meta.height || meta.width > 4096 || meta.height > 4096)
                    return fail(res, 400, 'INVALID_IMAGE');
                image = await input.rotate().resize(width, height, { fit: 'cover' }).jpeg({ quality: 88 }).toBuffer();
            } catch { return fail(res, 400, 'INVALID_IMAGE'); }
            const key = randomUUID();
            try {
                await fs.promises.mkdir(directory, { recursive: true, mode: 0o700 });
                await fs.promises.writeFile(file(key), image, { flag: 'wx', mode: 0o600 });
                if (avatar) {
                    const thumb = await sharp(image).resize(128).jpeg({ quality: 84 }).toBuffer();
                    await fs.promises.writeFile(file(key, true), thumb, { flag: 'wx', mode: 0o600 });
                }
                if (authenticate(req.get('Authorization'))?.userId !== req.auth.userId) {
                    remove(key);
                    return fail(res, 401, 'UNAUTHENTICATED');
                }
                replace(req, res, key);
            } catch (error) {
                if (columns.get(req.auth.userId)?.[req.params.kind] !== key) remove(key);
                throw error;
            }
        });
    router.use((error, req, res, next) => {
        if (res.headersSent) return next(error);
        const status = error.status || 500;
        fail(res, status, status === 413 ? 'PAYLOAD_TOO_LARGE' : status < 500 ? 'INVALID_REQUEST' : 'PROFILE_UNAVAILABLE');
    });
    return router;
}

module.exports = { profileRouter };

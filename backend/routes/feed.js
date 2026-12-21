const express = require('express');
const { authenticatedJson } = require('../middleware/require-user');

const uuid = value => typeof value === 'string' && /^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/.test(value);
const validBody = value => typeof value === 'string' && /[^\p{White_Space}\uFEFF]/u.test(value)
    && !/[\p{Cs}\x00-\x08\x0b\x0c\x0e-\x1f\x7f-\x9f]/u.test(value)
    && Array.from(value).length <= 4000;
const MAX_ATTACHMENT = 4 * 1024 * 1024;

function parseAttachment(value) {
    if (value === undefined || value === null) return null;
    if (typeof value !== 'object' || Array.isArray(value) ||
            Object.keys(value).some(k => !['filename', 'mime', 'data'].includes(k))) return false;
    const { filename, mime, data } = value;
    if (typeof filename !== 'string' || !filename.trim() || Array.from(filename).length > 120 ||
            /[\\/\p{Cc}\p{Cs}]/u.test(filename) || filename.trim() === '.' || filename.trim() === '..' ||
            typeof data !== 'string' || data.length > Math.ceil(MAX_ATTACHMENT / 3) * 4 ||
            data.length % 4 !== 0 || !/^[A-Za-z0-9+/]+={0,2}$/.test(data)) return false;
    const bytes = Buffer.from(data, 'base64');
    if (!bytes.length || bytes.length > MAX_ATTACHMENT || bytes.toString('base64') !== data) return false;
    const png = bytes.length >= 8 && bytes.subarray(0, 8).equals(Buffer.from([137,80,78,71,13,10,26,10]));
    const jpeg = bytes.length >= 3 && bytes[0] === 255 && bytes[1] === 216 && bytes[2] === 255;
    const webp = bytes.length >= 12 && bytes.toString('ascii', 0, 4) === 'RIFF' && bytes.toString('ascii', 8, 12) === 'WEBP';
    const pdf = bytes.length >= 5 && bytes.toString('ascii', 0, 5) === '%PDF-';
    let text = false;
    if (mime === 'text/plain') {
        try { new TextDecoder('utf-8', { fatal: true }).decode(bytes); text = !bytes.includes(0); } catch { /* invalid UTF-8 */ }
    }
    if (!((mime === 'image/png' && png) || (mime === 'image/jpeg' && jpeg) ||
            (mime === 'image/webp' && webp) || (mime === 'application/pdf' && pdf) || text)) return false;
    return { filename: filename.trim(), mime, bytes };
}

function feedRouter(db, authenticate, publish = () => {}) {
    const router = express.Router();
    router.use((req, res, next) => { res.set('Cache-Control', 'no-store'); next(); });
    router.use(authenticatedJson(authenticate, '6mb'));
    const post = db.prepare(`SELECT p.id, p.author_id AS authorId, u.displayName AS authorName,
        p.kind, p.body, p.created_at AS createdAt,
        (SELECT count(*) FROM feed_replies r WHERE r.post_id = p.id) AS replyCount
        FROM feed_posts p JOIN account_users u ON u.id = p.author_id WHERE p.id = ?`);
    const list = db.prepare(`SELECT p.id, p.author_id AS authorId, u.displayName AS authorName,
        p.kind, p.body, p.created_at AS createdAt,
        (SELECT count(*) FROM feed_replies r WHERE r.post_id = p.id) AS replyCount
        FROM feed_posts p JOIN account_users u ON u.id = p.author_id
        WHERE (p.created_at, p.id) < (?, ?) ORDER BY p.created_at DESC, p.id DESC LIMIT 31`);
    const replyList = db.prepare(`SELECT r.id, r.post_id AS postId, r.author_id AS authorId,
        u.displayName AS authorName, r.body, r.created_at AS createdAt
        FROM feed_replies r JOIN account_users u ON u.id = r.author_id
        WHERE r.post_id = ? ORDER BY r.created_at, r.id LIMIT 100`);
    const attachment = db.prepare('SELECT filename, mime_type AS mime, size_bytes AS size FROM feed_attachments WHERE post_id = ?');
    const attachmentContent = db.prepare('SELECT filename, mime_type AS mime, content FROM feed_attachments WHERE post_id = ?');
    function decorate(row, actor) { return { ...row, mine: row.authorId === actor, attachment: attachment.get(row.id) || null }; }

    router.get('/posts', (req, res) => {
        if (Object.keys(req.query).some(k => k !== 'before')) return res.status(400).json({ error: { code: 'INVALID_INPUT' } });
        let time = '9999-12-31T23:59:59.999Z', id = '';
        if (req.query.before !== undefined) {
            if (!uuid(req.query.before)) return res.status(400).json({ error: { code: 'INVALID_INPUT' } });
            const cursor = post.get(req.query.before);
            if (!cursor) return res.status(400).json({ error: { code: 'INVALID_CURSOR' } });
            time = cursor.createdAt; id = cursor.id;
        }
        const items = list.all(time, id);
        const more = items.length > 30;
        if (more) items.pop();
        res.json({ items: items.map(item => decorate(item, req.auth.userId)),
            nextCursor: more ? items.at(-1).id : null });
    });
    router.post('/posts', (req, res) => {
        const b = req.body;
        if (!b || Object.keys(b).some(k => !['id', 'body', 'kind', 'attachment'].includes(k)) || !uuid(b.id)
                || !validBody(b.body) || !['QUESTION', 'AI_SHARE'].includes(b.kind)) {
            return res.status(400).json({ error: { code: 'INVALID_INPUT' } });
        }
        const file = parseAttachment(b.attachment);
        if (file === false) return res.status(400).json({ error: { code: 'INVALID_ATTACHMENT' } });
        const existing = post.get(b.id);
        if (existing) {
            const oldFile = attachmentContent.get(b.id);
            if (existing.authorId !== req.auth.userId || existing.body !== b.body || existing.kind !== b.kind ||
                    Boolean(oldFile) !== Boolean(file) || (oldFile && (oldFile.filename !== file.filename ||
                    oldFile.mime !== file.mime || !Buffer.from(oldFile.content).equals(file.bytes))))
                return res.status(409).json({ error: { code: 'POST_CONFLICT' } });
            return res.status(200).json(decorate(existing, req.auth.userId));
        }
        db.exec('BEGIN IMMEDIATE');
        try {
            db.prepare('INSERT INTO feed_posts VALUES (?, ?, ?, ?, ?)')
                .run(b.id, req.auth.userId, b.kind, b.body, new Date().toISOString());
            if (file) db.prepare('INSERT INTO feed_attachments VALUES (?, ?, ?, ?, ?)')
                .run(b.id, file.filename, file.mime, file.bytes, file.bytes.length);
            db.exec('COMMIT');
        } catch (error) { db.exec('ROLLBACK'); throw error; }
        publish(b.id);
        res.status(201).json(decorate(post.get(b.id), req.auth.userId));
    });
    router.get('/posts/:id/attachment', (req, res) => {
        if (!uuid(req.params.id) || !post.get(req.params.id)) return res.status(404).json({ error: { code: 'NOT_FOUND' } });
        const file = attachmentContent.get(req.params.id);
        if (!file) return res.status(404).json({ error: { code: 'NOT_FOUND' } });
        res.set('X-Content-Type-Options', 'nosniff');
        res.set('Content-Disposition', "attachment; filename=\"download\"; filename*=UTF-8''" + encodeURIComponent(file.filename));
        res.type(file.mime).send(Buffer.from(file.content));
    });
    router.get('/posts/:id/replies', (req, res) => {
        if (!uuid(req.params.id) || !post.get(req.params.id)) return res.status(404).json({ error: { code: 'NOT_FOUND' } });
        res.json({ items: replyList.all(req.params.id) });
    });
    router.post('/posts/:id/replies', (req, res) => {
        const b = req.body;
        if (!uuid(req.params.id) || !post.get(req.params.id)) return res.status(404).json({ error: { code: 'NOT_FOUND' } });
        if (!b || Object.keys(b).some(k => !['id', 'body'].includes(k)) || !uuid(b.id) || !validBody(b.body))
            return res.status(400).json({ error: { code: 'INVALID_INPUT' } });
        const old = db.prepare('SELECT post_id, author_id, body FROM feed_replies WHERE id = ?').get(b.id);
        if (old) {
            if (old.post_id !== req.params.id || old.author_id !== req.auth.userId || old.body !== b.body)
                return res.status(409).json({ error: { code: 'REPLY_CONFLICT' } });
            return res.status(200).json({ id: b.id });
        }
        if (db.prepare('SELECT count(*) AS n FROM feed_replies WHERE post_id = ?').get(req.params.id).n >= 100)
            return res.status(409).json({ error: { code: 'REPLY_LIMIT' } });
        db.prepare('INSERT INTO feed_replies VALUES (?, ?, ?, ?, ?)')
            .run(b.id, req.params.id, req.auth.userId, b.body, new Date().toISOString());
        publish(req.params.id);
        res.status(201).json({ id: b.id });
    });
    router.delete('/posts/:id', (req, res) => {
        const row = uuid(req.params.id) && post.get(req.params.id);
        if (!row) return res.status(404).json({ error: { code: 'NOT_FOUND' } });
        if (row.authorId !== req.auth.userId) return res.status(403).json({ error: { code: 'FORBIDDEN' } });
        db.prepare('DELETE FROM feed_posts WHERE id = ?').run(row.id);
        publish(row.id);
        res.sendStatus(204);
    });
    router.use((error, req, res, next) => {
        if (res.headersSent) return next(error);
        if (error.status === 413) return res.status(413).json({ error: { code: 'PAYLOAD_TOO_LARGE' } });
        if (error.status >= 400 && error.status < 500) return res.status(error.status).json({ error: { code: 'INVALID_INPUT' } });
        res.status(500).json({ error: { code: 'INTERNAL_ERROR' } });
    });
    return router;
}

module.exports = { feedRouter, parseAttachment };

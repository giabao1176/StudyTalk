const express = require('express');
const { authenticatedJson } = require('../middleware/require-user');

const uuid = value => typeof value === 'string' && /^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/.test(value);
const validBody = value => typeof value === 'string' && /[^\p{White_Space}\uFEFF]/u.test(value)
    && !/[\p{Cs}\x00-\x08\x0b\x0c\x0e-\x1f\x7f-\x9f]/u.test(value)
    && Array.from(value).length <= 4000;

function feedRouter(db, authenticate) {
    const router = express.Router();
    router.use((req, res, next) => { res.set('Cache-Control', 'no-store'); next(); });
    router.use(authenticatedJson(authenticate, '32kb'));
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
        res.json({ items: items.map(item => ({ ...item, mine: item.authorId === req.auth.userId })),
            nextCursor: more ? items.at(-1).id : null });
    });
    router.post('/posts', (req, res) => {
        const b = req.body;
        if (!b || Object.keys(b).some(k => !['id', 'body', 'kind'].includes(k)) || !uuid(b.id)
                || !validBody(b.body) || !['QUESTION', 'AI_SHARE'].includes(b.kind)) {
            return res.status(400).json({ error: { code: 'INVALID_INPUT' } });
        }
        const existing = post.get(b.id);
        if (existing) {
            if (existing.authorId !== req.auth.userId || existing.body !== b.body || existing.kind !== b.kind)
                return res.status(409).json({ error: { code: 'POST_CONFLICT' } });
            return res.status(200).json({ ...existing, mine: true });
        }
        db.prepare('INSERT INTO feed_posts VALUES (?, ?, ?, ?, ?)')
            .run(b.id, req.auth.userId, b.kind, b.body, new Date().toISOString());
        res.status(201).json({ ...post.get(b.id), mine: true });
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
        res.status(201).json({ id: b.id });
    });
    router.delete('/posts/:id', (req, res) => {
        const row = uuid(req.params.id) && post.get(req.params.id);
        if (!row) return res.status(404).json({ error: { code: 'NOT_FOUND' } });
        if (row.authorId !== req.auth.userId) return res.status(403).json({ error: { code: 'FORBIDDEN' } });
        db.prepare('DELETE FROM feed_posts WHERE id = ?').run(row.id);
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

module.exports = { feedRouter };

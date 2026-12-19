const express = require('express');
const { messageService, ChatError } = require('../services/messages');
const { requireUser } = require('../middleware/require-user');

function check(condition) {
    if (!condition) throw new ChatError(400, 'INVALID_INPUT');
}

function uuid(id) {
    check(typeof id === 'string' && /^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/.test(id));
    return id;
}

function limit(query, key) {
    check(Object.keys(query).every(name => name === 'limit' || name === key));
    const value = query.limit ?? '30';
    check(typeof value === 'string' && /^(?:[1-9]|[1-4]\d|50)$/.test(value));
    return Number(value);
}

function messageRouter(db, publish, authenticate) {
    const service = messageService(db, publish);
    const router = express.Router();
    router.use((req, res, next) => {
        res.set('Cache-Control', 'no-store');
        next();
    });

    router.get('/chat', (req, res) => {
        const after = req.query.after === undefined ? '' : uuid(req.query.after);
        res.json(service.list(req.auth.userId, after, limit(req.query, 'after')));
    });

    const path = '/conversations/:id/messages';
    router.get(path, (req, res) => {
        const before = req.query.before === undefined ? null : uuid(req.query.before);
        res.json(service.read(req.auth.userId, uuid(req.params.id), before, limit(req.query, 'before')));
    });

    // A session can be revoked while the request body is arriving.
    router.post(path, express.json({ limit: '32kb' }), requireUser(authenticate), (req, res) => {
        check(!Object.keys(req.query).length && req.body && req.body.type === 'TEXT');
        check(Object.keys(req.body).every(k => ['clientMessageId', 'type', 'body'].includes(k)));
        const { body, clientMessageId } = req.body;
        check(typeof body === 'string' && /[^\p{White_Space}\uFEFF]/u.test(body)
            && !/[\p{Cs}\x00-\x08\x0b\x0c\x0e-\x1f\x7f-\x9f]/u.test(body)
            && Array.from(body).length <= 4000);
        const result = service.send(req.auth.userId, uuid(req.params.id), uuid(clientMessageId), body);
        res.status(result.created ? 201 : 200).json(result.message);
    });

    router.use((error, req, res, next) => {
        if (res.headersSent) return next(error);
        if (error instanceof ChatError) return res.status(error.status).json({ error: { code: error.code } });
        if (error.status === 413) return res.status(413).json({ error: { code: 'PAYLOAD_TOO_LARGE' } });
        if (error.status >= 400 && error.status < 500) {
            return res.status(error.status).json({ error: { code: 'INVALID_INPUT' } });
        }
        res.status(500).json({ error: { code: 'INTERNAL_ERROR' } });
    });
    return router;
}

module.exports = { messageRouter };

const express = require('express');
const { messageService, ChatError } = require('../services/messages');
const { requireUser } = require('../middleware/require-user');
const { parseAttachment } = require('./feed');

function check(condition) {
    if (!condition) throw new ChatError(400, 'INVALID_INPUT');
}

function uuid(id) {
    check(typeof id === 'string' && /^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}$/.test(id));
    return id;
}

function limit(query, key, files = false) {
    check(Object.keys(query).every(name => name === 'limit' || name === key || (files && name === 'includeAttachments')));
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
    router.post('/conversations/:id/read', express.json({ limit: '2kb' }), requireUser(authenticate), (req, res) => {
        check(!Object.keys(req.query).length && req.body && Object.keys(req.body).length === 1);
        res.json(service.markRead(req.auth.userId, uuid(req.params.id), uuid(req.body.messageId)));
    });
    router.get(path, (req, res) => {
        const before = req.query.before === undefined ? null : uuid(req.query.before);
        check(req.query.includeAttachments === undefined || req.query.includeAttachments === '1');
        res.json(service.read(req.auth.userId, uuid(req.params.id), before, limit(req.query, 'before', true), req.query.includeAttachments === '1'));
    });

    router.post('/conversations/:id/files', express.json({ limit: '6mb' }), requireUser(authenticate), (req, res) => {
        check(!Object.keys(req.query).length && req.body && Object.keys(req.body).every(k => ['clientMessageId', 'attachment'].includes(k)));
        const file = parseAttachment(req.body.attachment);
        check(file && file !== false);
        const result = service.sendFile(req.auth.userId, uuid(req.params.id), uuid(req.body.clientMessageId), file);
        res.status(result.created ? 201 : 200).json(result.message);
    });

    router.get(path + '/:messageId/attachment', (req, res) => {
        check(!Object.keys(req.query).length);
        const file = service.download(req.auth.userId, uuid(req.params.id), uuid(req.params.messageId));
        res.set('X-Content-Type-Options', 'nosniff');
        res.set('Content-Disposition', "attachment; filename=\"download\"; filename*=UTF-8''" + encodeURIComponent(file.filename));
        res.type(file.mime).send(Buffer.from(file.content));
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

const express = require('express');
const { createContactsService, ContactsError } = require('../services/contacts');
const { requireUser } = require('../middleware/require-user');

const uuidPattern = /^[\da-f]{8}-[\da-f]{4}-[\da-f]{4}-[\da-f]{4}-[\da-f]{12}$/i;

function validate(condition) {
    if (!condition) throw new ContactsError(400, 'INVALID_INPUT');
}

function uuid(value) {
    validate(typeof value === 'string' && uuidPattern.test(value));
    return value.toLowerCase();
}

function fields(value, allowed) {
    validate(value && typeof value === 'object' && !Array.isArray(value));
    validate(Object.keys(value).every(key => allowed.includes(key)));
}

function pagination(query) {
    fields(query, ['cursor', 'limit']);
    const { limit = '20', cursor } = query;
    validate(typeof limit === 'string' && /^(?:[1-9]\d?|100)$/.test(limit));
    return { cursor: cursor === undefined ? '' : uuid(cursor), limit: Number(limit) };
}

function createRouterShell(authenticate) {
    const router = express.Router();
    const recheckUser = requireUser(authenticate);
    router.use((req, res, next) => {
        res.set('Cache-Control', 'no-store');
        next();
    });
    router.use(express.json({ limit: '16kb' }));
    // Body parsing yields to the event loop: a logout may revoke the session in between.
    router.use((req, res, next) => req.body === undefined ? next() : recheckUser(req, res, next));
    return router;
}

function attachErrorHandler(router) {
    router.use((error, req, res, next) => {
        if (res.headersSent) return next(error);
        if (error instanceof ContactsError) {
            if (error.retryAfter) res.set('Retry-After', String(error.retryAfter));
            return res.status(error.status).json({ error: { code: error.code } });
        }
        if (error.status >= 400 && error.status < 500) {
            const code = error.status === 413 ? 'PAYLOAD_TOO_LARGE' : 'INVALID_INPUT';
            return res.status(error.status).json({ error: { code } });
        }
        if (error.code === 'ERR_SQLITE_ERROR') {
            return res.status(503).json({ error: { code: 'DATABASE_UNAVAILABLE' } });
        }
        res.status(500).json({ error: { code: 'INTERNAL_ERROR' } });
    });
}

function contactsRouter(db, authenticate) {
    const service = createContactsService(db);
    const router = createRouterShell(authenticate);

    // Keep phone numbers out of URLs, access logs and caches.
    router.post('/lookup', (req, res) => {
        fields(req.query, []);
        fields(req.body, ['phone']);
        const { phone } = req.body;
        validate(typeof phone === 'string' && /^0[0-9]{9}$/.test(phone));
        res.json(service.lookup(req.auth.userId, phone));
    });

    router.get('/', (req, res) => {
        res.json(service.listContacts(req.auth.userId, pagination(req.query)));
    });

    router.post('/', (req, res) => {
        fields(req.query, []);
        fields(req.body, ['userId']);
        const result = service.addContact(req.auth.userId, uuid(req.body.userId));
        res.status(result.created ? 201 : 200).json({ contact: result.contact });
    });

    router.delete('/:userId', (req, res) => {
        fields(req.query, []);
        validate(!req.headers['transfer-encoding'] && Number(req.headers['content-length'] || 0) === 0);
        service.removeContact(req.auth.userId, uuid(req.params.userId));
        res.status(204).end();
    });

    attachErrorHandler(router);
    return router;
}

function directRouter(db, authenticate) {
    const service = createContactsService(db);
    const router = createRouterShell(authenticate);

    router.get('/', (req, res) => {
        res.json(service.listDirect(req.auth.userId, pagination(req.query)));
    });

    router.post('/', (req, res) => {
        fields(req.query, []);
        fields(req.body, ['peerUserId']);
        const result = service.openDirect(req.auth.userId, uuid(req.body.peerUserId));
        res.status(result.created ? 201 : 200).json({ conversation: result.conversation });
    });

    attachErrorHandler(router);
    return router;
}

module.exports = { contactsRouter, directRouter };

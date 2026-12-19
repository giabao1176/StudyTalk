const express = require('express');
const { authenticatedJson } = require('../middleware/require-user');
const { createGroupService, GroupError, MAX_MEMBERS } = require('../services/groups');

const uuidPattern = /^[\da-f]{8}-[\da-f]{4}-[\da-f]{4}-[\da-f]{4}-[\da-f]{12}$/i;

function validate(condition) {
    if (!condition) throw new GroupError(400, 'INVALID_INPUT');
}

function uuid(value) {
    validate(typeof value === 'string' && uuidPattern.test(value));
    return value.toLowerCase();
}

function fields(value, allowed) {
    validate(value && typeof value === 'object' && !Array.isArray(value));
    validate(Object.keys(value).every(key => allowed.includes(key)));
}

function groupName(value) {
    validate(typeof value === 'string');
    const name = value.replace(/^[\p{White_Space}\uFEFF]+|[\p{White_Space}\uFEFF]+$/gu, '');
    validate(name.length > 0 && !/[\p{Cc}\p{Cs}]/u.test(name) && Array.from(name).length <= 100);
    return name;
}

function pagination(query, allowType = false) {
    fields(query, allowType ? ['type', 'cursor', 'limit'] : ['cursor', 'limit']);
    validate(query.type === undefined || query.type === 'GROUP');
    const { limit = '20', cursor } = query;
    validate(typeof limit === 'string' && /^(?:[1-9]\d?|100)$/.test(limit));
    return { cursor: cursor === undefined ? '' : uuid(cursor), limit: Number(limit) };
}

function groupRouter(db, authenticate, publish) {
    const groups = createGroupService(db, publish);
    const router = express.Router();
    router.use((req, res, next) => {
        res.set('Cache-Control', 'no-store');
        next();
    });
    router.use(authenticatedJson(authenticate, '16kb'));

    router.post('/', (req, res) => {
        fields(req.body, ['type', 'name', 'memberIds']);
        validate(req.body.type === 'GROUP');
        const name = groupName(req.body.name);
        const { memberIds = [] } = req.body;
        validate(Array.isArray(memberIds) && memberIds.length < MAX_MEMBERS);
        const ids = memberIds.map(uuid).sort();
        validate(!ids.includes(req.auth.userId) && new Set(ids).size === ids.length);
        const key = req.get('Idempotency-Key');
        const result = groups.create(req.auth.userId, {
            name, memberIds: ids, requestId: key === undefined ? null : uuid(key)
        });
        res.status(result.created ? 201 : 200).json(result.group);
    });

    router.get('/', (req, res) => {
        res.json(groups.list(req.auth.userId, pagination(req.query, true)));
    });

    router.get('/:id', (req, res) => {
        res.json(groups.get(req.auth.userId, uuid(req.params.id)));
    });

    router.get('/:id/members', (req, res) => {
        res.json(groups.members(req.auth.userId, uuid(req.params.id), pagination(req.query)));
    });

    // Keep the phone out of URLs, access logs and cache keys.
    router.post('/:id/member-lookup', (req, res) => {
        fields(req.query, []);
        fields(req.body, ['phone']);
        const { phone } = req.body;
        validate(typeof phone === 'string' && /^0[0-9]{9}$/.test(phone));
        res.json(groups.lookup(req.auth.userId, uuid(req.params.id), phone));
    });

    router.patch('/:id', (req, res) => {
        fields(req.body, ['name']);
        res.json(groups.rename(req.auth.userId, uuid(req.params.id), groupName(req.body.name)));
    });

    function changeMembership(action) {
        return (req, res) => {
            validate(!req.headers['transfer-encoding'] && Number(req.headers['content-length'] || 0) === 0);
            action(req.auth.userId, uuid(req.params.id), uuid(req.params.userId));
            res.status(204).end();
        };
    }

    router.put('/:id/members/:userId', changeMembership(groups.add));
    router.delete('/:id/members/:userId', changeMembership(groups.remove));

    router.use((error, req, res, next) => {
        if (res.headersSent) return next(error);
        if (error instanceof GroupError) {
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
    return router;
}

module.exports = { groupRouter };

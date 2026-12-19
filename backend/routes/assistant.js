const express = require('express');
const { authenticatedJson } = require('../middleware/require-user');
const { TASKS } = require('../services/ai-provider');

const PAGE_SIZE = 20;
const WINDOW = 60000;
const UUID = /^[\da-f]{8}-[\da-f]{4}-[\da-f]{4}-[\da-f]{4}-[\da-f]{12}$/;

function fail(res, status, code) {
    return res.status(status).json({ error: { code } });
}

function validText(value, limit) {
    return typeof value === 'string' && !!value.trim() && Array.from(value).length <= limit &&
        !/[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f\p{Cs}]/u.test(value);
}

function assistantRouter(db, authenticate, provider, timeoutMs) {
    const router = express.Router();
    const source = provider?.source ?? 'disabled';
    const projection = 'SELECT id, mode, question, answer, source, created_at AS createdAt FROM ai_history ';
    const existing = db.prepare(projection + 'WHERE user_id = ? AND request_id = ?');
    const page = db.prepare(projection + 'WHERE user_id = ? AND id < ? ORDER BY id DESC LIMIT ?');
    const erase = db.prepare('DELETE FROM ai_history WHERE user_id = ?');
    const insert = db.prepare('INSERT INTO ai_history ' +
        '(user_id, request_id, mode, question, answer, source, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)');
    const pending = new Map();
    const attempts = new Map();

    router.use((req, res, next) => {
        res.set('Cache-Control', 'no-store');
        next();
    });
    router.use(authenticatedJson(authenticate, '32kb'));

    router.get('/history', (req, res) => {
        const { before } = req.query;
        if (Object.keys(req.query).some(key => key !== 'before') ||
            (before !== undefined && (typeof before !== 'string' || !/^[1-9]\d*$/.test(before) ||
                !Number.isSafeInteger(Number(before))))) return fail(res, 400, 'INVALID_INPUT');
        const items = page.all(req.auth.userId, Number(before ?? Number.MAX_SAFE_INTEGER), PAGE_SIZE + 1);
        const more = items.length > PAGE_SIZE;
        if (more) items.pop();
        res.json({ source, items, nextCursor: more ? items.at(-1).id : null });
    });

    router.delete('/history', (req, res) => {
        if (Object.keys(req.query).length || req.headers['transfer-encoding'] ||
                Number(req.headers['content-length'] || 0)) return fail(res, 400, 'INVALID_INPUT');
        const owner = req.auth.userId;
        erase.run(owner);
        // A slow answer must not repopulate history after a confirmed deletion.
        pending.get(owner)?.abort();
        res.status(204).end();
    });

    router.post('/questions', async (req, res) => {
        const body = req.body;
        if (Object.keys(req.query).length || !body || Array.isArray(body) ||
            Object.keys(body).some(key => !['mode', 'question', 'requestId'].includes(key)) ||
            typeof body.mode !== 'string' || !Object.hasOwn(TASKS, body.mode) ||
            typeof body.requestId !== 'string' || !UUID.test(body.requestId) ||
            !validText(body.question, 4000)) return fail(res, 400, 'INVALID_INPUT');
        const { mode, requestId } = body;
        const question = body.question.trim();
        const owner = req.auth.userId;
        // Only the mock accepts legacy requests without an explicit source confirmation.
        const expected = req.get('X-AI-Source');
        if (provider && (source !== 'mock' || expected !== undefined) && expected !== source) {
            return fail(res, 409, 'AI_SOURCE_CHANGED');
        }
        const previous = existing.get(owner, requestId);
        if (previous) {
            if (previous.question !== question || previous.mode !== mode) return fail(res, 409, 'REQUEST_CONFLICT');
            return res.json(previous);
        }
        if (!provider) return fail(res, 503, 'AI_DISABLED');
        if (pending.has(owner)) return fail(res, 409, 'AI_BUSY');
        const now = Date.now();
        for (const [id, times] of attempts) if (times.at(-1) <= now - WINDOW) attempts.delete(id);
        const recent = (attempts.get(owner) || []).filter(time => time > now - WINDOW);
        if (recent.length >= 5) {
            res.set('Retry-After', String(Math.ceil((recent[0] + WINDOW - now) / 1000)));
            return fail(res, 429, 'AI_LIMIT');
        }
        attempts.set(owner, [...recent, now]);

        const controller = new AbortController();
        const { signal } = controller;
        pending.set(owner, controller);
        let timedOut = false;
        const timer = setTimeout(() => {
            timedOut = true;
            controller.abort();
        }, timeoutMs);
        const disconnect = () => controller.abort();
        res.once('close', disconnect);
        try {
            let answer;
            try {
                const cancelled = new Promise((_, reject) =>
                    signal.addEventListener('abort', () => reject(new Error('Aborted')), { once: true }));
                answer = await Promise.race([provider.answer({ mode, question, signal }), cancelled]);
            } catch {
                if (res.destroyed) return;
                // A revoked client must lock the screen even if the provider also failed.
                if (authenticate(req.get('Authorization'))?.userId !== owner) return fail(res, 401, 'UNAUTHENTICATED');
                if (timedOut) return fail(res, 504, 'AI_TIMEOUT');
                if (signal.aborted) return fail(res, 409, 'AI_CANCELLED');
                return fail(res, 502, 'AI_UNAVAILABLE');
            }
            if (signal.aborted || res.destroyed) return;
            if (authenticate(req.get('Authorization'))?.userId !== owner) return fail(res, 401, 'UNAUTHENTICATED');
            if (!validText(answer, 8000)) return fail(res, 502, 'AI_INVALID_RESPONSE');
            // No transaction stays open while the provider is running. One insert commits the pair.
            insert.run(owner, requestId, mode, question, answer.trim(), source, Date.now());
            res.status(201).json(existing.get(owner, requestId));
        } finally {
            clearTimeout(timer);
            res.off('close', disconnect);
            pending.delete(owner);
        }
    });

    router.use((err, req, res, next) => {
        if (res.headersSent) return next(err);
        if (err.status === 413) return fail(res, 413, 'PAYLOAD_TOO_LARGE');
        if (err.status >= 400 && err.status < 500) return fail(res, 400, 'INVALID_INPUT');
        return fail(res, 503, 'AI_UNAVAILABLE');
    });
    return router;
}

module.exports = { assistantRouter };

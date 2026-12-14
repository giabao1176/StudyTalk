// Local fixture for verify-groups.cjs --revocation. No external providers or persistent data.
const assert = require('node:assert/strict');
const { randomBytes, randomUUID } = require('node:crypto');
const { once } = require('node:events');
const { createServer } = require('node:http');
const { createRequire } = require('node:module');
const express = createRequire(require.resolve('../../backend/server'))('express');
const { setTimeout: wait } = require('node:timers/promises');
const { openDatabase } = require('../../backend/database/open');
const { requireUser } = require('../../backend/middleware/require-user');
const { groupRouter } = require('../../backend/routes/groups');
const { assistantRouter } = require('../../backend/routes/assistant');
const { MockAiProvider } = require('../../backend/services/ai-provider');
const { attachRealtime } = require('../../backend/services/realtime');

module.exports = async function verifyRevocation(scenario) {
    const { db, account } = openDatabase(':memory:', randomBytes(32));
    const app = express();
    const server = createServer(app);
    let rejectOnce = false;
    let revokeOnHeartbeat = false;
    let expired = 0;
    const expire = () => {
        expired = db.prepare('UPDATE account_sessions SET exp=0 WHERE exp>0').run().changes;
    };
    let upgrades = 0;
    let failedChecks = 0;
    let snapshots = 0;
    let checks = 0;
    let asks = 0;
    let holdQuestion;
    let httpRejections = 0;
    const publish = attachRealtime(server, db, bearer => {
        if (revokeOnHeartbeat) {
            revokeOnHeartbeat = false;
            expire();
        }
        if (!rejectOnce) return account.authenticate(bearer);
        rejectOnce = false;
        // One erroneous 4401. /me still accepts the same token. No rename event is published.
        db.prepare("UPDATE conversations SET name = 'Reconnected'").run();
        return null;
    }, 1200);
    server.on('upgrade', () => upgrades++);
    app.use(async (req, res, next) => {
        const path = req.path;
        // Let the preceding REST snapshot finish. Dropping it before the heartbeat gives the
        // client a normal transport failure, for which a reconnect is correct.
        if (expired && (path === '/api/account/me' || failedChecks > 0)) {
            if (path === '/api/account/me') failedChecks++;
            return req.socket.destroy();
        }
        if (holdQuestion && path === '/api/ai/questions' && asks === 1) {
            await holdQuestion.promise;
            expire();
            res.on('finish', () => { if (res.statusCode === 401) httpRejections++; });
        }
        if (path === '/api/account/me') checks++;
        if (path === '/api/conversations' && req.method === 'GET') snapshots++;
        next();
    });
    app.use(account.handler);
    app.use('/api/conversations', requireUser(account.authenticate), groupRouter(db, publish));
    const mock = new MockAiProvider();
    const provider = { source: 'mock', answer: async input => {
        if (++asks === 2) await wait(3000);
        return mock.answer(input);
    } };
    app.use('/api/ai', requireUser(account.authenticate), assistantRouter(db, account.authenticate, provider, 10000));

    try {
        server.listen(8080, '127.0.0.1');
        await once(server, 'listening');
        await scenario('first');
        // A synthetic member with no credentials or session, only for the confirmation dialog.
        const member = randomUUID();
        db.prepare("INSERT INTO account_users(id,phone,displayName,salt,digest) VALUES(?,?,'Member','','')")
            .run(member, member);
        db.prepare("INSERT INTO memberships SELECT id, ?, 'MEMBER' FROM conversations").run(member);
        for (const mode of ['groups', 'ai', 'http']) {
            console.log('Checking revocation via', mode === 'http' ? 'HTTP 401' : 'WebSocket 4401', mode);
            const name = mode === 'groups' ? 'reject-groups' : 'reject-ai';
            asks = 0;
            if (mode === 'http') holdQuestion = Promise.withResolvers();
            const active = scenario(name);
            if (name === 'reject-groups') {
                await active.step('revalidate');
                upgrades = checks = snapshots = 0;
                rejectOnce = true;
            }
            await active.step('revoke');
            if (name === 'reject-groups') {
                assert.equal(checks, 1, 'one successful recheck');
                assert.equal(upgrades, 1, 'one replacement socket');
                assert.ok(snapshots > 0, 'replacement socket must fetch the list');
            } else if (mode === 'ai') {
                // Allow the second POST to reach the delayed mock before revoking the session.
                for (let i = 0; i < 40 && asks < 2; i++) await wait(50);
                assert.equal(asks, 2);
            }
            failedChecks = upgrades = 0;
            if (holdQuestion) holdQuestion.resolve();
            else revokeOnHeartbeat = true;
            await active;
            assert.equal(expired, 1, 'exactly one live login was revoked');
            if (mode === 'http') assert.equal(httpRejections, 1);
            assert.ok(failedChecks > 0, 'recheck was not interrupted');
            const before = failedChecks;
            await scenario('locked-start'); // New instrumentation process, still offline.
            assert.ok(failedChecks > before);
            assert.equal(upgrades, 0, 'revoked login must not retry');
            expired = 0;
            await scenario('expired'); // /me now returns 401, allowing a fresh login.
        }
        assert.equal(db.prepare('SELECT count(*) AS n FROM ai_history').get().n, 2);
    } finally {
        server.close();
        server.closeAllConnections();
        db.close();
    }
};

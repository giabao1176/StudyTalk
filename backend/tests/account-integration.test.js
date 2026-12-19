const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { accountApi } = require('../account/server.cjs');
const { requireUser } = require('../middleware/require-user');
const { testSettings, testUser, withServer } = require('./http');

for (const route of ['/conversations', '/ai/questions']) {
    test('logout while reading JSON prevents side effects on ' + route, async t => {
        const settings = testSettings(t);
        let calls = 0;
        settings.aiProvider = { source: 'mock', answer: () => { calls++; return 'fixture'; } };
        await withServer(settings, async (call, base, server) => {
            const { token } = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
            const db = new DatabaseSync(settings.databasePath);
            try {
                // Simulate logout in the disposable fixture after headers, before JSON is complete.
                server.prependOnceListener('request', req => {
                    req.once('data', () => db.exec('DELETE FROM account_sessions'));
                });
                const body = route === '/conversations' ? { type: 'GROUP', name: 'Java' }
                    : { mode: 'quiz', question: 'Room', requestId: randomUUID() };
                await call('POST', route, 401, token, body);
                assert.equal(calls, 0);
                assert.equal(db.prepare('SELECT count(*) n FROM conversations').get().n, 0);
                assert.equal(db.prepare('SELECT count(*) n FROM ai_history').get().n, 0);
            } finally {
                db.close();
            }
        });
    });
}

// Exercise the Express adapter against the same on-disk Account sessions as the HTTP server.
function verify(guard, token, expectedId) {
    const req = { get: () => 'Bearer ' + token };
    let status;
    const res = {
        set() {},
        status(code) { status = code; return this; },
        json(body) { assert.equal(body.error.code, 'UNAUTHENTICATED'); }
    };
    guard(req, res, () => { status = 200; });
    assert.equal(status, expectedId ? 200 : 401);
    assert.equal(req.auth?.userId, expectedId);
}

test('Account JWT, membership FK, logout isolation and restart share one SQLite file', async t => {
    const settings = testSettings(t);
    const fields = testUser(1, 'An');
    const id = randomUUID();
    const { registered, login } = await withServer(settings, async call => {
        const registered = await call('POST', '/account/register', 201, null, fields);
        const login = await call('POST', '/account/login', 200, null, fields);
        assert.equal(login.token.split('.').length, 3);
        assert.equal(login.user.id, registered.user.id);
        await call('GET', '/account/me', 401, login.token + 'x');
        const db = new DatabaseSync(settings.databasePath);
        try {
            const guard = requireUser(accountApi(db, settings.jwtSecret).authenticate);
            verify(guard, login.token, login.user.id);
            verify(guard, login.token + 'x', undefined);
            db.prepare("INSERT INTO conversations VALUES (?, 'GROUP', 'Java')").run(id);
            db.prepare("INSERT INTO memberships VALUES (?, ?, 'ADMIN')").run(id, login.user.id);
            assert.deepEqual(db.prepare('PRAGMA foreign_key_check').all(), []);
            await call('POST', '/account/logout', 200, registered.token, {});
            verify(guard, registered.token, undefined);
            verify(guard, login.token, login.user.id);
        } finally {
            db.close();
        }
        return { registered, login };
    });
    await withServer(settings, async call => {
        await call('GET', '/account/me', 401, registered.token);
        const me = await call('GET', '/account/me', 200, login.token);
        assert.deepEqual(me.user, login.user);
        const db = new DatabaseSync(settings.databasePath, { readOnly: true });
        try {
            const member = db.prepare(`SELECT a.id, m.role FROM account_users a JOIN memberships m
                ON a.id = m.user_id WHERE m.conversation_id = ?`).get(id);
            assert.equal(member.id, me.user.id);
            assert.equal(member.role, 'ADMIN');
            assert.equal(db.prepare("SELECT 1 FROM sqlite_schema WHERE name='users'").get(), undefined);
        } finally {
            db.close();
        }
    });
});

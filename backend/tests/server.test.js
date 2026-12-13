const test = require('node:test');
const assert = require('node:assert/strict');
const { once } = require('node:events');
const { randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const express = require('express');
const { startServer } = require('../server');
const { readSettings } = require('../config/settings');
const { seedDemo } = require('../database/seed-demo');
const { requireUser } = require('../middleware/require-user');
const { healthRouter } = require('../routes/health');
const { tempDatabasePath } = require('./temp-db');

async function closeServer(server) {
    await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()));
}

test('default port is 8080 and invalid ports are rejected', () => {
    assert.equal(readSettings({}).port, 8080);
    assert.throws(() => readSettings({ PORT: 'abc' }), /PORT/);
});

test('real server starts on an isolated database and serves public health', async t => {
    const server = await startServer({ host: '127.0.0.1', port: 0, databasePath: tempDatabasePath(t) });
    try {
        const url = 'http://127.0.0.1:' + server.address().port;
        const response = await fetch(url + '/api/health');
        assert.equal(response.status, 200);
        assert.equal(response.headers.get('cache-control'), 'no-store');
        assert.equal(response.headers.has('x-powered-by'), false);
        assert.deepEqual(await response.json(), { status: 'ok' });
        assert.equal((await fetch(url + '/api/groups')).status, 404);
    } finally {
        await closeServer(server);
    }
});

test('a server restart preserves the group and its members on disk', async t => {
    const databasePath = tempDatabasePath(t);
    const settings = { host: '127.0.0.1', port: 0, databasePath };
    const query = `SELECT c.id, c.name, u.id AS user_id, u.display_name, m.role
                   FROM conversations c JOIN memberships m ON c.id = m.conversation_id
                   JOIN users u ON u.id = m.user_id ORDER BY u.id`;
    let before;
    for (const firstStart of [true, false]) {
        const server = await startServer(settings);
        try {
            const response = await fetch('http://127.0.0.1:' + server.address().port + '/api/health');
            assert.equal(response.status, 200);
            assert.deepEqual(await response.json(), { status: 'ok' });
            const db = new DatabaseSync(databasePath, { readOnly: !firstStart });
            try {
                if (firstStart) {
                    seedDemo(db);
                    db.prepare('UPDATE conversations SET name = ?').run(randomUUID());
                    before = db.prepare(query).all();
                    assert.equal(before.length, 2);
                } else {
                    assert.deepEqual(db.prepare(query).all(), before);
                    assert.deepEqual(db.prepare('PRAGMA foreign_key_check').all(), []);
                }
            } finally {
                db.close();
            }
        } finally {
            await closeServer(server);
        }
    }
});

test('health returns 503 for a database failure without exposing details', async () => {
    const app = express();
    app.use('/api', healthRouter(() => { throw new Error('test database failure'); }));
    const server = app.listen(0, '127.0.0.1');
    try {
        await once(server, 'listening');
        const response = await fetch('http://127.0.0.1:' + server.address().port + '/api/health');
        assert.equal(response.status, 503);
        assert.deepEqual(await response.json(), { error: { code: 'DATABASE_UNAVAILABLE' } });
    } finally {
        await closeServer(server);
    }
});

test('auth middleware takes identity only from the injected verifier', async () => {
    assert.throws(() => requireUser(), /verifier/);
    const userId = randomUUID();
    const sampleToken = randomUUID();
    const app = express();
    const guard = requireUser(async token => {
        if (token === 'unavailable') throw new Error('private verifier detail');
        if (token === 'sample') return 'sample-1';
        return token === sampleToken ? userId.toUpperCase() : null;
    });
    app.get('/test', guard, (req, res) => res.json(req.auth));
    const server = app.listen(0, '127.0.0.1');
    try {
        await once(server, 'listening');
        const url = 'http://127.0.0.1:' + server.address().port + '/test';
        for (const authorization of ['', 'Basic test', 'Bearer rejected', 'Bearer sample']) {
            const response = await fetch(url, { headers: { authorization } });
            assert.equal(response.status, 401);
            assert.equal(response.headers.get('www-authenticate'), 'Bearer');
            assert.deepEqual(await response.json(), { error: { code: 'UNAUTHENTICATED' } });
        }
        const unavailable = await fetch(url, { headers: { authorization: 'Bearer unavailable' } });
        assert.equal(unavailable.status, 503);
        assert.deepEqual(await unavailable.json(), { error: { code: 'AUTH_UNAVAILABLE' } });
        const response = await fetch(url, { headers: { authorization: 'Bearer ' + sampleToken } });
        assert.equal(response.status, 200);
        assert.deepEqual(await response.json(), { userId });
    } finally {
        await closeServer(server);
    }
});

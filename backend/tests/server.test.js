const test = require('node:test');
const assert = require('node:assert/strict');
const { once } = require('node:events');
const { randomUUID } = require('node:crypto');
const express = require('express');
const { startServer } = require('../server');
const { readSettings } = require('../config/settings');
const { requireUser } = require('../middleware/require-user');
const { healthRouter } = require('../routes/health');
const { tempDatabasePath } = require('./temp-db');
const { isFetchBlockedPort, startFetchCompatible } = require('../config/fetch-port');

async function closeServer(server) {
    await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()));
}

test('default port is 8080 and invalid ports are rejected', () => {
    assert.equal(readSettings({}).port, 8080);
    assert.throws(() => readSettings({ PORT: 'abc' }), /PORT/);
    assert.equal(isFetchBlockedPort(6000), true);
    assert.equal(isFetchBlockedPort(8080), false);
});

test('TURN configuration must be complete and use a TURN URI', () => {
    assert.equal(readSettings({}).callTurn, null);
    assert.throws(() => readSettings({ CALL_TURN_URL: 'turn:relay.example' }), /CALL_TURN/);
    assert.throws(() => readSettings({ CALL_TURN_URL: 'https://relay.example', CALL_TURN_USERNAME: 'a', CALL_TURN_PASSWORD: 'b' }), /CALL_TURN/);
    assert.deepEqual(readSettings({ CALL_TURN_URL: 'turns:relay.example:5349', CALL_TURN_USERNAME: 'a', CALL_TURN_PASSWORD: 'b' }).callTurn,
        { urls: ['turns:relay.example:5349'], username: 'a', credential: 'b' });
});

test('test server retries a port blocked by fetch', async () => {
    let starts = 0, closes = 0;
    const server = await startFetchCompatible(async () => {
        const port = starts++ === 0 ? 6000 : 8080;
        return { address: () => ({ port }), close: callback => { closes++; callback(); } };
    });
    assert.equal(server.address().port, 8080);
    assert.equal(starts, 2);
    assert.equal(closes, 1);
});

test('real server starts on an isolated database and serves public health', async t => {
    const databasePath = tempDatabasePath(t);
    const server = await startFetchCompatible(() => startServer({ host: '127.0.0.1', port: 0, databasePath }));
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

test('health returns 503 for a database failure without exposing details', async () => {
    const app = express();
    app.use('/api', healthRouter(() => { throw new Error('test database failure'); }));
    const server = await startFetchCompatible(async () => {
        const current = app.listen(0, '127.0.0.1'); await once(current, 'listening'); return current;
    });
    try {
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
    const guard = requireUser(header => {
        if (header === 'Bearer unavailable') throw new Error('private verifier detail');
        return header === 'Bearer ' + sampleToken ? { userId } : null;
    });
    app.get('/test', guard, (req, res) => res.json(req.auth));
    const server = await startFetchCompatible(async () => {
        const current = app.listen(0, '127.0.0.1'); await once(current, 'listening'); return current;
    });
    try {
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

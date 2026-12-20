const assert = require('node:assert/strict');
const { randomBytes } = require('node:crypto');
const { startServer } = require('../server');
const { tempDatabasePath } = require('./temp-db');
const { startFetchCompatible } = require('../config/fetch-port');

function testSettings(t) {
    return {
        host: '127.0.0.1', port: 0,
        databasePath: tempDatabasePath(t),
        jwtSecret: randomBytes(32)
    };
}

function testUser(number, displayName) {
    return {
        phone: String(number).padStart(10, '0'),
        displayName, password: randomBytes(16).toString('hex')
    };
}

async function withServer(settings, run) {
    const server = settings.port === 0 ? await startFetchCompatible(() => startServer(settings)) : await startServer(settings);
    const base = 'http://127.0.0.1:' + server.address().port + '/api';
    async function call(method, path, status, token, body, extraHeaders = {}) {
        const headers = { ...extraHeaders };
        if (token) headers.Authorization = 'Bearer ' + token;
        if (body !== undefined) headers['Content-Type'] = 'application/json';
        const response = await fetch(base + path, { method, headers, body: JSON.stringify(body) });
        assert.equal(response.status, status, method + ' ' + path);
        if (status === 204) {
            assert.equal(await response.text(), '');
            return;
        }
        return response.json();
    }
    try {
        return await run(call, base, server);
    } finally {
        await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()));
    }
}

module.exports = { testSettings, testUser, withServer };

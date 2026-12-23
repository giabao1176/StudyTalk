const test = require('node:test');
const assert = require('node:assert/strict');
const { once } = require('node:events');
const { randomUUID, createHmac } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { WebSocket } = require('ws');
const { testSettings, testUser, withServer } = require('./http');

const register = (call, n) => call('POST', '/account/register', 201, null, testUser(n, 'Student ' + n));
const group = { type: 'GROUP', name: 'Java' };
const event = (type, conversationId) => ({ version: 1, type: 'group.' + type, conversationId });

function socket(base, token, options, suffix = '') {
    return new WebSocket(base.replace('http:', 'ws:') + '/realtime' + suffix, {
        headers: token ? { Authorization: 'Bearer ' + token } : {}, ...options
    });
}

async function refused(base, token, status = 401, suffix) {
    const client = socket(base, token, {}, suffix);
    const [error] = await new Promise(resolve => {
        client.once('error', e => resolve([e]));
        client.once('open', () => resolve([new Error('Unexpected upgrade')]));
    });
    assert.match(error.message, new RegExp('server response: ' + status));
}

async function connect(base, token, options) {
    const client = socket(base, token, options);
    const messages = [];
    client.on('message', text => messages.push(JSON.parse(text)));
    await once(client, 'open');
    // Pong is ordered after earlier events on this socket, including when expecting zero messages.
    async function drain() {
        const pong = once(client, 'pong', { signal: AbortSignal.timeout(3000) });
        client.ping();
        await pong;
        return messages.splice(0);
    }
    return { client, messages, drain };
}

test('feed changes reach active accounts without content and retries do not emit duplicates', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const first = await connect(base, a.token);
        const second = await connect(base, b.token);
        const id = randomUUID(), reply = randomUUID();
        const item = { id, kind: 'QUESTION', body: 'Nội dung riêng của bài thử' };
        await call('POST', '/feed/posts', 201, a.token, item);
        await call('POST', '/feed/posts', 200, a.token, item);
        await call('POST', `/feed/posts/${id}/replies`, 201, b.token, { id: reply, body: 'Phản hồi' });
        await call('POST', `/feed/posts/${id}/replies`, 200, b.token, { id: reply, body: 'Phản hồi' });
        await call('DELETE', `/feed/posts/${id}`, 403, b.token);
        await call('DELETE', `/feed/posts/${id}`, 204, a.token);
        const expected = Array.from({ length: 3 }, () => ({ version: 1, type: 'feed.changed', postId: id }));
        assert.deepEqual(await first.drain(), expected);
        assert.deepEqual(await second.drain(), expected);
    });
});

test('feed broadcasts recheck a revoked session before delivery', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const revoked = await connect(base, a.token);
        const valid = await connect(base, b.token);
        const closed = once(revoked.client, 'close', { signal: AbortSignal.timeout(3000) });
        await call('POST', '/account/logout', 200, a.token, {});
        const id = randomUUID();
        await call('POST', '/feed/posts', 201, b.token, { id, kind: 'QUESTION', body: 'Hello' });
        const [code] = await closed;
        assert.equal(code, 4401);
        assert.deepEqual(revoked.messages, []);
        assert.deepEqual(await valid.drain(), [{ version: 1, type: 'feed.changed', postId: id }]);
    });
});

test('feed reconnect can recover posts created while offline through REST', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const first = await connect(base, b.token);
        const closed = once(first.client, 'close', { signal: AbortSignal.timeout(3000) });
        first.client.close();
        await closed;
        const id = randomUUID();
        await call('POST', '/feed/posts', 201, a.token, { id, kind: 'QUESTION', body: 'Bài lúc mất mạng' });
        await call('POST', `/feed/posts/${id}/replies`, 201, a.token, { id: randomUUID(), body: 'Lời giải' });
        const reconnected = await connect(base, b.token);
        const page = await call('GET', '/feed/posts', 200, b.token);
        const saved = page.items.find(item => item.id === id);
        assert.equal(saved.body, 'Bài lúc mất mạng');
        assert.equal(saved.replyCount, 1);
        assert.equal((await call('GET', `/feed/posts/${id}/replies`, 200, b.token)).items[0].body, 'Lời giải');
        assert.deepEqual(await reconnected.drain(), []);
    });
});

test('upgrade requires a signed, unexpired JWT, a live session and an exact URL', async t => {
    const settings = testSettings(t);
    await withServer(settings, async (call, base) => {
        const { token } = await register(call, 1);
        await refused(base);
        await refused(base, token + 'x');
        await refused(base, token, 404, '?unused=1');
        const [header, payload] = token.split('.');
        const claims = JSON.parse(Buffer.from(payload, 'base64url'));
        const data = header + '.' + Buffer.from(JSON.stringify({ ...claims, exp: 1 })).toString('base64url');
        await refused(base, data + '.' + createHmac('sha256', settings.jwtSecret).update(data).digest('base64url'));
        await call('POST', '/account/logout', 200, token);
        await refused(base, token);
    });
});

test('only current members across devices get changes, removed devices get only invalidation', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const c = await register(call, 3);
        const admin = await connect(base, a.token);
        const first = await connect(base, b.token);
        const second = await connect(base, b.token);
        const outsider = await connect(base, c.token);
        const key = { 'Idempotency-Key': randomUUID() };
        const { id } = await call('POST', '/conversations', 201, a.token, group, key);
        await call('POST', '/conversations', 200, a.token, group, key);
        const path = '/conversations/' + id;
        const target = path + '/members/' + b.user.id;
        await call('PUT', target, 204, a.token);
        await call('PUT', target, 204, a.token);
        await call('PATCH', path, 200, a.token, { name: 'XML' });
        await call('PATCH', path, 403, b.token, { name: 'Denied' });
        await call('DELETE', target, 204, a.token);
        await call('DELETE', target, 204, a.token);
        await call('PATCH', path, 200, a.token, { name: 'Private' });
        const expected = ['member_added', 'renamed', 'invalidated'].map(type => event(type, id));
        assert.deepEqual(await first.drain(), expected);
        assert.deepEqual(await second.drain(), expected);
        assert.deepEqual(await outsider.drain(), []);
        assert.deepEqual(await admin.drain(), ['created', 'member_added', 'renamed', 'member_removed', 'renamed']
            .map(type => event(type, id)));
    });
});

test('rollback after inserting a group and admin never emits an event', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await register(call, 1);
        const admin = await connect(base, a.token);
        await call('POST', '/conversations', 409, a.token, { ...group, memberIds: [randomUUID()] });
        assert.deepEqual(await admin.drain(), []);
        assert.deepEqual((await call('GET', '/conversations', 200, a.token)).items, []);
    });
});

test('publish rechecks each session even before heartbeat, keeping other sessions active', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const fields = testUser(1, 'An');
        const a = await call('POST', '/account/register', 201, null, fields);
        const b = await call('POST', '/account/login', 200, null, fields);
        const old = await connect(base, a.token);
        const current = await connect(base, b.token);
        const closed = once(old.client, 'close', { signal: AbortSignal.timeout(5000) });
        await call('POST', '/account/logout', 200, a.token);
        const { id } = await call('POST', '/conversations', 201, b.token, group);
        assert.equal((await closed)[0], 4401);
        assert.deepEqual(old.messages, []);
        assert.deepEqual(await current.drain(), [event('created', id)]);
    });
});

test('heartbeat evicts a silent device and closes an expired SQLite session', async t => {
    const settings = { ...testSettings(t), heartbeatMs: 150 };
    await withServer(settings, async (call, base) => {
        const a = await register(call, 1);
        const silent = await connect(base, a.token, { autoPong: false });
        const dropped = once(silent.client, 'close', { signal: AbortSignal.timeout(4000) });
        const active = await connect(base, a.token);
        await dropped;
        assert.deepEqual(await active.drain(), []);
        const closed = once(active.client, 'close', { signal: AbortSignal.timeout(4000) });
        const db = new DatabaseSync(settings.databasePath);
        try {
            db.exec('UPDATE account_sessions SET exp=0');
        } finally {
            db.close();
        }
        assert.equal((await closed)[0], 4401);
        await refused(base, a.token);
    });
});

test('only current members receive one content-free chat notification per committed message', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const c = await register(call, 3);
        const { id } = await call('POST', '/conversations', 201, a.token, { ...group, memberIds: [b.user.id] });
        const peer = await connect(base, b.token);
        const outsider = await connect(base, c.token);
        const url = '/conversations/' + id + '/messages';
        const data = { type: 'TEXT', clientMessageId: randomUUID(), body: 'Private' };
        await call('POST', url, 201, a.token, data);
        await call('POST', url, 200, a.token, data);
        await call('POST', url, 409, a.token, { ...data, body: 'changed' });
        assert.deepEqual(await peer.drain(), [{ version: 1, type: 'chat.message', conversationId: id }]);
        await call('DELETE', '/conversations/' + id + '/members/' + b.user.id, 204, a.token);
        await call('POST', url, 201, a.token, { ...data, clientMessageId: randomUUID() });
        assert.deepEqual(await peer.drain(), [event('invalidated', id)]);
        assert.deepEqual(await outsider.drain(), []);
    });
});

test('file upload notifies only current members once without exposing content', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await register(call, 1), b = await register(call, 2), c = await register(call, 3);
        const { id } = await call('POST', '/conversations', 201, a.token, { ...group, memberIds: [b.user.id] });
        const peer = await connect(base, b.token), outsider = await connect(base, c.token);
        const data = { clientMessageId: randomUUID(), attachment: {
            filename: 'example.txt', mime: 'text/plain', data: Buffer.from('Private file').toString('base64')
        }};
        const url = '/conversations/' + id + '/files';
        await call('POST', url, 201, a.token, data);
        await call('POST', url, 200, a.token, data);
        assert.deepEqual(await peer.drain(), [{ version: 1, type: 'chat.message', conversationId: id }]);
        assert.deepEqual(await outsider.drain(), []);
    });
});

test('read events notify current members without user or message details and are idempotent', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await register(call, 1), b = await register(call, 2), c = await register(call, 3);
        const { id } = await call('POST', '/conversations', 201, a.token, { ...group, memberIds: [b.user.id] });
        const message = await call('POST', '/conversations/' + id + '/messages', 201, a.token,
            { type: 'TEXT', clientMessageId: randomUUID(), body: 'Private' });
        const peer = await connect(base, a.token), outsider = await connect(base, c.token);
        const url = '/conversations/' + id + '/read';
        await call('POST', url, 200, b.token, { messageId: message.id });
        await call('POST', url, 200, b.token, { messageId: message.id });
        assert.deepEqual(await peer.drain(), [{ version: 1, type: 'chat.read', conversationId: id }]);
        assert.deepEqual(await outsider.drain(), []);
    });
});

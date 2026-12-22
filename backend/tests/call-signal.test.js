const test = require('node:test');
const assert = require('node:assert/strict');
const { once } = require('node:events');
const { WebSocket } = require('ws');
const { testSettings, testUser, withServer } = require('./http');

async function connect(base, token) {
    const client = new WebSocket(base.replace('http:', 'ws:') + '/call-signal', {
        headers: { Authorization: 'Bearer ' + token }
    });
    const queue = [];
    client.on('message', raw => queue.push(JSON.parse(raw)));
    await once(client, 'open', { signal: AbortSignal.timeout(5000) });
    return {
        client,
        send: value => client.send(JSON.stringify(value)),
        next: async () => {
            const end = Date.now() + 5000;
            while (!queue.length && Date.now() < end) await new Promise(resolve => setTimeout(resolve, 10));
            if (!queue.length) throw new Error('Timed out waiting for signalling');
            return queue.shift();
        }
    };
}

test('call signalling authenticates members, enforces four users and forwards only to participants', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const users = [];
        for (let i = 1; i <= 6; i++) users.push(await call('POST', '/account/register', 201, null, testUser(i, `User ${i}`)));
        const group = await call('POST', '/conversations', 201, users[0].token,
            { type: 'GROUP', name: 'Call', memberIds: users.slice(1, 5).map(u => u.user.id) });
        const peers = [];
        for (const user of users) peers.push(await connect(base, user.token));
        peers[5].send({ type: 'join', conversationId: group.id });
        assert.deepEqual(await peers[5].next(), { type: 'error', code: 'NOT_FOUND' });
        for (let i = 0; i < 4; i++) {
            peers[i].send({ type: 'join', conversationId: group.id });
            const joined = await peers[i].next();
            assert.equal(joined.type, 'joined');
            assert.equal(joined.participantIds.length, i + 1);
            for (let j = 0; j < i; j++) assert.equal((await peers[j].next()).type, 'peer.joined');
        }
        peers[4].send({ type: 'join', conversationId: group.id });
        assert.deepEqual(await peers[4].next(), { type: 'error', code: 'CALL_FULL' });
        peers[0].send({ type: 'signal', to: users[1].user.id, kind: 'offer', payload: 'test-sdp' });
        const signal = await peers[1].next();
        assert.equal(signal.type, 'signal'); assert.equal(signal.from, users[0].user.id); assert.equal(signal.payload, 'test-sdp');
        peers[0].send({ type: 'signal', to: users[4].user.id, kind: 'offer', payload: 'test-sdp' });
        assert.deepEqual(await peers[0].next(), { type: 'error', code: 'PEER_UNAVAILABLE' });
        peers[1].send({ type: 'leave' });
        assert.equal((await peers[1].next()).type, 'left');
        for (const i of [0, 2, 3]) assert.equal((await peers[i].next()).type, 'peer.left');
        peers[4].send({ type: 'join', conversationId: group.id });
        assert.equal((await peers[4].next()).type, 'joined');
        for (const peer of peers) peer.client.terminate();
    });
});

test('call signalling rejects missing session and disconnects after logout', async t => {
    await withServer({ ...testSettings(t), heartbeatMs: 50 }, async (call, base) => {
        const user = await call('POST', '/account/register', 201, null, testUser(1, 'User'));
        const invalid = new WebSocket(base.replace('http:', 'ws:') + '/call-signal');
        const [error] = await once(invalid, 'error', { signal: AbortSignal.timeout(5000) });
        assert.match(error.message, /401/);
        const peer = await connect(base, user.token);
        const closed = once(peer.client, 'close', { signal: AbortSignal.timeout(5000) });
        await call('POST', '/account/logout', 200, user.token, {});
        assert.equal((await closed)[0], 4401);
    });
});

test('removed group member is disconnected and remaining peers are notified', async t => {
    await withServer({ ...testSettings(t), heartbeatMs: 100 }, async (call, base) => {
        const a = await call('POST', '/account/register', 201, null, testUser(1, 'A'));
        const b = await call('POST', '/account/register', 201, null, testUser(2, 'B'));
        const group = await call('POST', '/conversations', 201, a.token,
            { type: 'GROUP', name: 'Test', memberIds: [b.user.id] });
        const x = await connect(base, a.token), y = await connect(base, b.token);
        x.send({ type: 'join', conversationId: group.id }); await x.next();
        y.send({ type: 'join', conversationId: group.id }); await y.next(); await x.next();
        const closed = once(y.client, 'close', { signal: AbortSignal.timeout(5000) });
        await call('DELETE', `/conversations/${group.id}/members/${b.user.id}`, 204, a.token);
        assert.equal((await closed)[0], 1008);
        const left = await x.next();
        assert.equal(left.type, 'peer.left'); assert.equal(left.userId, b.user.id);
        x.client.terminate();
    });
});

test('only one signalling socket per account and malformed frames are rejected', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const a = await call('POST', '/account/register', 201, null, testUser(1, 'A'));
        const first = await connect(base, a.token);
        const duplicate = new WebSocket(base.replace('http:', 'ws:') + '/call-signal', {
            headers: { Authorization: 'Bearer ' + a.token }
        });
        const [error] = await once(duplicate, 'error', { signal: AbortSignal.timeout(5000) });
        assert.match(error.message, /409/);
        const closed = once(first.client, 'close', { signal: AbortSignal.timeout(5000) });
        first.client.send('{');
        assert.equal((await closed)[0], 1008);
    });
});

test('the first participant invites only current conversation members', async t => {
    await withServer(testSettings(t), async (call, base) => {
        const users = [];
        for (let i = 1; i <= 3; i++) users.push(await call('POST', '/account/register', 201, null, testUser(i, `User ${i}`)));
        const group = await call('POST', '/conversations', 201, users[0].token,
            { type: 'GROUP', name: 'Test', memberIds: [users[1].user.id] });
        const channels = [];
        for (const user of users) {
            const socket = new WebSocket(base.replace('http:', 'ws:') + '/realtime', { headers: { Authorization: 'Bearer ' + user.token } });
            const events = [];
            socket.on('message', raw => events.push(JSON.parse(raw)));
            await once(socket, 'open', { signal: AbortSignal.timeout(5000) });
            channels.push({ socket, events });
        }
        const starter = await connect(base, users[0].token);
        starter.send({ type: 'join', conversationId: group.id });
        const joined = await starter.next();
        assert.equal(joined.type, 'joined');
        for (const { socket } of channels) {
            const pong = once(socket, 'pong', { signal: AbortSignal.timeout(5000) });
            socket.ping(); await pong;
        }
        assert.deepEqual(channels[0].events, []);
        assert.deepEqual(channels[1].events, [{ version: 1, type: 'call.invite', conversationId: group.id, callId: joined.id }]);
        assert.deepEqual(channels[2].events, []);
        starter.send({ type: 'leave' });
        assert.equal((await starter.next()).type, 'left');
        const invited = await connect(base, users[1].token);
        invited.send({ type: 'join', conversationId: group.id, callId: joined.id });
        assert.deepEqual(await invited.next(), { type: 'error', code: 'NOT_FOUND' });
        invited.client.terminate();
        starter.client.terminate(); channels.forEach(({ socket }) => socket.terminate());
    });
});

test('ICE configuration requires a session and returns only configured relay settings', async t => {
    const relay = { urls: ['turn:turn.example.test:3478'], username: 'fixture', credential: 'fixture-password' };
    await withServer({ ...testSettings(t), callTurn: relay }, async (call, base) => {
        const user = await call('POST', '/account/register', 201, null, testUser(1, 'User'));
        await call('GET', '/calls/ice', 401);
        const response = await fetch(base + '/calls/ice', { headers: { Authorization: 'Bearer ' + user.token } });
        assert.equal(response.status, 200);
        assert.equal(response.headers.get('cache-control'), 'no-store');
        const data = await response.json();
        assert.deepEqual(data.iceServers[1], relay);
        await call('POST', '/account/logout', 200, user.token, {});
        await call('GET', '/calls/ice', 401, user.token);
    });
});

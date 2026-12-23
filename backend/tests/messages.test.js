const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { readdirSync } = require('node:fs');
const nodePath = require('node:path');
const { testSettings, testUser, withServer } = require('./http');

const register = (call, n) => call('POST', '/account/register', 201, null, testUser(n, 'Student ' + n));
const draft = body => ({ clientMessageId: randomUUID(), type: 'TEXT', body });
const path = id => '/conversations/' + id + '/messages';

test('file messages persist, retry safely and are restricted to members', async t => {
    const settings = testSettings(t);
    await withServer(settings, async (call, base) => {
        const a = await register(call, 1), b = await register(call, 2), outsider = await register(call, 3);
        const id = await group(call, a, [b.user.id]);
        const data = { clientMessageId: randomUUID(), attachment: {
            filename: 'bai-tap.txt', mime: 'text/plain', data: Buffer.from('Bài tập').toString('base64')
        }};
        const url = '/conversations/' + id + '/files';
        const first = await call('POST', url, 201, a.token, data);
        assert.equal(first.type, 'FILE');
        const summary = (await call('GET', '/chat', 200, b.token)).items.find(item => item.id === id);
        assert.equal(summary.lastMessage, '📎 bai-tap.txt');
        assert.equal(summary.lastMessageAt, first.createdAt);
        assert.deepEqual(await call('POST', url, 200, a.token, data), first);
        await call('POST', url, 409, a.token, { ...data, attachment: { ...data.attachment, filename: 'khac.txt' } });
        await call('POST', url, 404, outsider.token, { ...data, clientMessageId: randomUUID() });
        await call('POST', url, 400, a.token, { ...data, clientMessageId: randomUUID(), attachment: { ...data.attachment, mime: 'application/pdf' } });
        assert.equal((await call('GET', path(id), 200, b.token)).items.length, 0);
        assert.deepEqual((await call('GET', path(id) + '?includeAttachments=1', 200, b.token)).items, [first]);
        const endpoint = base + path(id) + '/' + first.id + '/attachment';
        let response = await fetch(endpoint, { headers: { Authorization: 'Bearer ' + b.token } });
        assert.equal(response.status, 200);
        assert.equal(await response.text(), 'Bài tập');
        response = await fetch(endpoint, { headers: { Authorization: 'Bearer ' + outsider.token } });
        assert.equal(response.status, 404);
        await call('DELETE', '/conversations/' + id + '/members/' + b.user.id, 204, a.token);
        response = await fetch(endpoint, { headers: { Authorization: 'Bearer ' + b.token } });
        assert.equal(response.status, 404);
    });
});

test('existing database is backed up before adding chat file storage', async t => {
    const settings = testSettings(t);
    let user;
    await withServer(settings, async call => { user = await register(call, 8); });
    const db = new DatabaseSync(settings.databasePath);
    db.exec('DROP TABLE chat_attachment_content');
    db.close();
    await withServer(settings, async call => {
        await call('GET', '/chat', 200, user.token);
    });
    const names = readdirSync(nodePath.dirname(settings.databasePath));
    assert.equal(names.filter(n => n.includes('.before-chat-attachments-')).length, 1);
});

test('existing database is backed up before adding read receipts', async t => {
    const settings = testSettings(t);
    let user;
    await withServer(settings, async call => { user = await register(call, 9); });
    const db = new DatabaseSync(settings.databasePath);
    db.exec('DROP TABLE chat_read_receipts');
    db.close();
    await withServer(settings, async call => { await call('GET', '/chat', 200, user.token); });
    const names = readdirSync(nodePath.dirname(settings.databasePath));
    assert.equal(names.filter(n => n.includes('.before-read-receipts-')).length, 1);
});

test('upgrades profiles and read receipts together with one backup', async t => {
    const settings = testSettings(t);
    let user;
    await withServer(settings, async call => { user = await register(call, 10); });
    const old = new DatabaseSync(settings.databasePath);
    old.exec('DROP TABLE chat_read_receipts; DROP TABLE profiles');
    old.close();
    await withServer(settings, async call => { await call('GET', '/chat', 200, user.token); });
    const names = readdirSync(nodePath.dirname(settings.databasePath));
    assert.equal(names.filter(n => n.includes('.before-read-receipts-')).length, 1);
    assert.equal(names.filter(n => n.includes('.before-profiles-')).length, 0);
    const upgraded = new DatabaseSync(settings.databasePath);
    try {
        assert.equal(upgraded.prepare("SELECT count(*) n FROM sqlite_master WHERE type='table' AND name IN ('profiles', 'chat_read_receipts')").get().n, 2);
        assert.equal(upgraded.prepare('SELECT count(*) n FROM account_users WHERE id=?').get(user.user.id).n, 1);
    } finally { upgraded.close(); }
});

async function group(call, owner, memberIds = []) {
    const result = await call('POST', '/conversations', 201, owner.token, { type: 'GROUP', name: 'Chat', memberIds });
    return result.id;
}

test('revocation during JSON upload prevents saving a chat message', async t => {
    const settings = testSettings(t);
    await withServer(settings, async (call, base, server) => {
        const a = await register(call, 1);
        const id = await group(call, a);
        const db = new DatabaseSync(settings.databasePath);
        try {
            server.prependOnceListener('request', req => {
                req.once('data', () => db.prepare('DELETE FROM account_sessions WHERE userId = ?').run(a.user.id));
            });
            await call('POST', path(id), 401, a.token, draft('Should not be saved'));
            assert.equal(db.prepare('SELECT count(*) n FROM messages').get().n, 0);
        } finally {
            db.close();
        }
    });
});

test('two accounts exchange text, retries are unique, revocation also blocks replay', async t => {
    const settings = testSettings(t);
    const saved = await withServer(settings, async call => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const c = await register(call, 3);
        const id = await group(call, a, [b.user.id]);
        const url = path(id);
        const data = draft('Ôn bài 📖\nLúc 8 giờ?');
        await call('GET', url, 401);
        await call('POST', url, 401, null, data);
        await call('GET', '/chat', 401);
        assert.deepEqual((await call('GET', '/chat', 200, c.token)).items, []);
        for (const method of ['GET', 'POST']) {
            await call(method, url, 404, c.token, method === 'POST' ? data : undefined);
        }
        const first = await call('POST', url, 201, a.token, data);
        assert.equal(first.senderId, a.user.id);
        assert.equal(first.senderName, a.user.displayName);
        assert.equal(first.body, data.body);
        assert.deepEqual(await call('POST', url, 200, a.token, data), first);
        await call('POST', url, 409, a.token, { ...data, body: 'changed' });
        const reply = await call('POST', url, 201, b.token, { ...data, body: 'OK' });
        assert.notEqual(first.id, reply.id);
        assert.deepEqual((await call('GET', url, 200, a.token)).items, [reply, first]);
        await call('DELETE', '/conversations/' + id + '/members/' + b.user.id, 204, a.token);
        await call('GET', url, 404, b.token);
        await call('POST', url, 404, b.token, { ...data, body: 'OK' });
        return { url, token: a.token, first, reply };
    });
    await withServer(settings, async call => {
        const page = await call('GET', saved.url, 200, saved.token);
        assert.deepEqual(page.items, [saved.reply, saved.first]);
    });
});

test('DIRECT uses the peer name and cursor pages do not skip older text on a concurrent send', async t => {
    const settings = testSettings(t);
    await withServer(settings, async call => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const id = randomUUID();
        // Contacts has no server creation endpoint on main yet.
        const db = new DatabaseSync(settings.databasePath);
        try {
            db.prepare("INSERT INTO conversations (id, type) VALUES (?, 'DIRECT')").run(id);
            for (const actor of [a, b]) {
                db.prepare("INSERT INTO memberships VALUES (?, ?, 'MEMBER')").run(id, actor.user.id);
            }
        } finally { db.close(); }
        const url = path(id);
        assert.deepEqual((await call('GET', '/chat', 200, b.token)).items,
            [{ id, type: 'DIRECT', peerUserId: a.user.id, name: a.user.displayName, lastMessage: null, lastMessageAt: null, unreadCount: 0 }]);
        const first = await call('POST', url, 201, a.token, draft('first'));
        const second = await call('POST', url, 201, b.token, draft('second'));
        const summary = (await call('GET', '/chat', 200, b.token)).items.find(item => item.id === id);
        assert.equal(summary.lastMessage, 'second');
        assert.equal(summary.lastMessageAt, second.createdAt);
        const page = await call('GET', url + '?limit=1', 200, a.token);
        assert.equal(page.conversation.name, b.user.displayName);
        assert.equal(page.conversation.peerUserId, b.user.id);
        assert.equal(page.nextCursor, second.id);
        await call('POST', url, 201, a.token, draft('third'));
        const older = await call('GET', url + '?before=' + page.nextCursor, 200, b.token);
        assert.deepEqual(older.items, [first]);
        assert.equal(older.nextCursor, null);
        const other = await group(call, a);
        await call('GET', path(other) + '?before=' + first.id, 400, a.token);
        const list = await call('GET', '/chat?limit=1', 200, a.token);
        const next = await call('GET', '/chat?after=' + list.nextCursor, 200, a.token);
        assert.deepEqual([...list.items, ...next.items].map(item => item.id), [id, other].sort());
    });
});

test('read markers are private, monotonic and removed with membership', async t => {
    const settings = testSettings(t);
    const saved = await withServer(settings, async call => {
        const a = await register(call, 1), b = await register(call, 2), outsider = await register(call, 3);
        const id = await group(call, a, [b.user.id]);
        const url = path(id), mark = '/conversations/' + id + '/read';
        const first = await call('POST', url, 201, a.token, draft('first'));
        const own = await call('POST', url, 201, b.token, draft('own'));
        const last = await call('POST', url, 201, a.token, draft('last'));
        const count = async token => (await call('GET', '/chat', 200, token)).items.find(item => item.id === id).unreadCount;
        assert.equal(await count(b.token), 2);
        await call('POST', mark, 404, outsider.token, {messageId:first.id});
        await call('POST', mark, 400, b.token, {messageId:randomUUID()});
        assert.equal((await call('POST', mark, 200, b.token, {messageId:own.id})).messageId, own.id);
        assert.equal(await count(b.token), 1);
        assert.equal((await call('POST', mark, 200, b.token, {messageId:first.id})).messageId, own.id);
        assert.equal(await count(b.token), 1);
        await call('POST', mark, 200, b.token, {messageId:last.id});
        assert.equal(await count(b.token), 0);
        return {id, a, b, mark};
    });
    await withServer(settings, async call => {
        assert.equal((await call('GET', '/chat', 200, saved.b.token)).items.find(x => x.id === saved.id).unreadCount, 0);
        await call('DELETE', '/conversations/' + saved.id + '/members/' + saved.b.user.id, 204, saved.a.token);
        await call('POST', saved.mark, 404, saved.b.token, {messageId:randomUUID()});
    });
    const db = new DatabaseSync(settings.databasePath);
    try { assert.equal(db.prepare('SELECT count(*) n FROM chat_read_receipts WHERE user_id=?').get(saved.b.user.id).n, 0); }
    finally { db.close(); }
});

test('rejects invalid payloads, spoofed identity, malformed cursors and unexpected parameters', async t => {
    await withServer(testSettings(t), async call => {
        const a = await register(call, 1);
        const url = path(await group(call, a));
        for (const data of [draft(' \n\u00a0'), draft(null), draft('\0'), draft('\ud800'), draft('🎓'.repeat(4001)),
            { ...draft('text'), senderId: a.user.id }, { ...draft('text'), type: 'FILE' },
            { ...draft('text'), clientMessageId: 'x' }, {}]) {
            await call('POST', url, 400, a.token, data);
        }
        for (const query of ['?limit=0', '?limit=51', '?before=', '?limit=2&limit=3', '?userId=x']) {
            await call('GET', url + query, 400, a.token);
        }
        await call('POST', url, 413, a.token, draft('a'.repeat(33000)));
        assert.deepEqual((await call('GET', url, 200, a.token)).items, []);
        await call('POST', url, 201, a.token, draft('🎓'.repeat(4000)));
    });
});

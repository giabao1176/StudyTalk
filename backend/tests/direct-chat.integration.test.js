const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { existsSync } = require('node:fs');
const { DatabaseSync } = require('node:sqlite');
const path = require('node:path');
const { testSettings, testUser, withServer } = require('./http');

// The Chat module is developed separately. Run this test when both modules are integrated.
const chatPresent = existsSync(path.join(__dirname, '../routes/messages.js'));

test('contacts create a private DIRECT used by both participants to exchange messages',
    { skip: chatPresent ? false : 'Chat module is not integrated on this branch' }, async t => {
        const settings = testSettings(t);
        const saved = await withServer(settings, async call => {
            const a = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
            const b = await call('POST', '/account/register', 201, null, testUser(2, 'Binh'));
            const c = await call('POST', '/account/register', 201, null, testUser(3, 'Chi'));
            const found = await call('POST', '/contacts/lookup', 200, a.token, { phone: b.user.phone });
            assert.equal(found.candidate.userId, b.user.id);
            await call('POST', '/contacts', 201, a.token, { userId: b.user.id });
            const direct = await call('POST', '/conversations/direct', 201, a.token, { peerUserId: b.user.id });
            const id = direct.conversation.id;
            const reverse = await call('POST', '/conversations/direct', 200, b.token, { peerUserId: a.user.id });
            assert.equal(reverse.conversation.id, id);
            const messages = '/conversations/' + id + '/messages';
            const draft = { type: 'TEXT', clientMessageId: randomUUID(), body: 'Chào bạn!' };
            await call('GET', messages, 401);
            await call('GET', messages, 404, c.token);
            await call('POST', messages, 404, c.token, draft);
            const first = await call('POST', messages, 201, a.token, draft);
            assert.deepEqual(await call('POST', messages, 200, a.token, draft), first);
            const reply = await call('POST', messages, 201, b.token,
                { type: 'TEXT', clientMessageId: randomUUID(), body: 'Chào An!' });
            assert.deepEqual((await call('GET', messages, 200, a.token)).items, [reply, first]);
            assert.deepEqual((await call('GET', messages, 200, b.token)).items, [reply, first]);
            assert.equal((await call('GET', '/chat', 200, b.token)).items[0].id, id);
            await call('DELETE', '/contacts/' + b.user.id, 204, a.token);
            assert.deepEqual((await call('GET', messages, 200, a.token)).items, [reply, first]);
            return { messages, token: a.token, items: [reply, first] };
        });
        await withServer(settings, async call => {
            assert.deepEqual((await call('GET', saved.messages, 200, saved.token)).items, saved.items);
        });
    });

test('chat rejects a message when its session is revoked while reading JSON',
    { skip: chatPresent ? false : 'Chat module is not integrated on this branch' }, async t => {
        const settings = testSettings(t);
        await withServer(settings, async (call, base, server) => {
            const a = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
            const b = await call('POST', '/account/register', 201, null, testUser(2, 'Binh'));
            const direct = await call('POST', '/conversations/direct', 201, a.token, { peerUserId: b.user.id });
            const db = new DatabaseSync(settings.databasePath);
            try {
                server.prependOnceListener('request', req => {
                    req.once('data', () => db.prepare('DELETE FROM account_sessions WHERE userId = ?').run(a.user.id));
                });
                await call('POST', '/conversations/' + direct.conversation.id + '/messages', 401, a.token,
                    { type: 'TEXT', clientMessageId: randomUUID(), body: 'Hello' });
                assert.equal(db.prepare('SELECT count(*) n FROM messages').get().n, 0);
            } finally {
                db.close();
            }
        });
    });

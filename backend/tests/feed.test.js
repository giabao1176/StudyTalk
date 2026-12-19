const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { readdirSync } = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');
const { testSettings, testUser, withServer } = require('./http');

test('feed requires login, allows shared questions and replies, restricts deletion and survives restart', async t => {
    const settings = testSettings(t);
    const saved = await withServer(settings, async call => {
        const a = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
        const b = await call('POST', '/account/register', 201, null, testUser(2, 'Binh'));
        await call('GET', '/feed/posts', 401);
        const id = randomUUID(), reply = randomUUID();
        const item = { id, kind: 'QUESTION', body: 'Làm sao dùng Room?' };
        await call('POST', '/feed/posts', 201, a.token, item);
        await call('POST', '/feed/posts', 200, a.token, item);
        await call('POST', '/feed/posts', 409, b.token, item);
        const visible = (await call('GET', '/feed/posts', 200, b.token)).items[0];
        assert.equal(visible.body, item.body);
        assert.equal(visible.mine, false);
        assert.equal((await call('GET', '/feed/posts', 200, a.token)).items[0].mine, true);
        await call('POST', `/feed/posts/${id}/replies`, 201, b.token, { id: reply, body: 'Dùng DAO nhé.' });
        await call('POST', `/feed/posts/${id}/replies`, 200, b.token, { id: reply, body: 'Dùng DAO nhé.' });
        assert.equal((await call('GET', `/feed/posts/${id}/replies`, 200, a.token)).items.length, 1);
        await call('DELETE', `/feed/posts/${id}`, 403, b.token);
        await call('POST', '/feed/posts', 400, a.token, { id: randomUUID(), kind: 'QUESTION', body: '  ' });
        return { a, id };
    });
    await withServer(settings, async call => {
        assert.equal((await call('GET', '/feed/posts', 200, saved.a.token)).items[0].replyCount, 1);
        await call('DELETE', `/feed/posts/${saved.id}`, 204, saved.a.token);
        assert.equal((await call('GET', '/feed/posts', 200, saved.a.token)).items.length, 0);
    });
});

test('existing database is backed up and upgraded without losing users', async t => {
    const settings = testSettings(t);
    const a = await withServer(settings, async call => call('POST', '/account/register', 201, null, testUser(1, 'An')));
    const db = new DatabaseSync(settings.databasePath);
    db.exec('DROP TABLE feed_replies; DROP TABLE feed_posts'); db.close();
    await withServer(settings, async call => {
        assert.equal((await call('GET', '/account/me', 200, a.token)).user.id, a.user.id);
        assert.deepEqual((await call('GET', '/feed/posts', 200, a.token)).items, []);
    });
    assert.equal(readdirSync(path.dirname(settings.databasePath)).filter(n => n.includes('.before-feed-')).length, 1);
});

test('revoking the session while uploading prevents a feed post', async t => {
    const settings = testSettings(t);
    await withServer(settings, async (call, base, server) => {
        const a = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
        const db = new DatabaseSync(settings.databasePath);
        try {
            server.prependOnceListener('request', req => {
                req.once('data', () => db.prepare('DELETE FROM account_sessions WHERE userId = ?').run(a.user.id));
            });
            await call('POST', '/feed/posts', 401, a.token, { id: randomUUID(), kind: 'QUESTION', body: 'Nội dung thử' });
            assert.equal(db.prepare('SELECT count(*) AS n FROM feed_posts').get().n, 0);
        } finally { db.close(); }
    });
});

test('feed pagination returns each existing post once across pages', async t => {
    const settings = testSettings(t);
    await withServer(settings, async call => {
        const a = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
        const ids = new Set();
        for (let i = 0; i < 32; i++) {
            const id = randomUUID(); ids.add(id);
            await call('POST', '/feed/posts', 201, a.token, { id, kind: 'QUESTION', body: 'Câu hỏi ' + i });
        }
        const first = await call('GET', '/feed/posts', 200, a.token);
        assert.equal(first.items.length, 30);
        assert.ok(first.nextCursor);
        const second = await call('GET', '/feed/posts?before=' + first.nextCursor, 200, a.token);
        assert.equal(second.items.length, 2);
        assert.equal(second.nextCursor, null);
        assert.deepEqual(new Set([...first.items, ...second.items].map(row => row.id)), ids);
    });
});

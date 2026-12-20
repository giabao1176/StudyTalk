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
    db.exec('DROP TABLE feed_attachments; DROP TABLE feed_replies; DROP TABLE feed_posts'); db.close();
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

test('feed attachment is atomic, authenticated, type-checked and removed with the post', async t => {
    const settings = testSettings(t);
    const { id, token, data } = await withServer(settings, async (call, base) => {
        const a = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
        const b = await call('POST', '/account/register', 201, null, testUser(2, 'Binh'));
        const id = randomUUID();
        const data = Buffer.from('Bài tập thử', 'utf8');
        const body = { id, kind: 'QUESTION', body: 'Bài tập', attachment: {
            filename: 'baitap.txt', mime: 'text/plain', data: data.toString('base64')
        } };
        await call('POST', '/feed/posts', 400, a.token, { ...body, id: randomUUID(),
            attachment: { ...body.attachment, mime: 'image/png' } });
        await call('POST', '/feed/posts', 400, a.token, { ...body, id: randomUUID(),
            attachment: { ...body.attachment, filename: '../bad.txt' } });
        await call('POST', '/feed/posts', 400, a.token, { ...body, id: randomUUID(),
            attachment: { ...body.attachment, data: 'not-base64!' } });
        await call('POST', '/feed/posts', 400, a.token, { ...body, id: randomUUID(),
            attachment: { ...body.attachment, data: Buffer.alloc(4 * 1024 * 1024 + 1, 65).toString('base64') } });
        const created = await call('POST', '/feed/posts', 201, a.token, body);
        assert.deepEqual(created.attachment, { filename: 'baitap.txt', mime: 'text/plain', size: data.length });
        await call('POST', '/feed/posts', 200, a.token, body);
        await call('POST', '/feed/posts', 409, a.token, { ...body, attachment: null });
        await call('POST', '/feed/posts', 409, a.token, { ...body,
            attachment: { ...body.attachment, data: Buffer.from('khác').toString('base64') } });
        await call('GET', `/feed/posts/${id}/attachment`, 401);
        const downloaded = await fetch(base + `/feed/posts/${id}/attachment`, { headers: { Authorization: 'Bearer ' + b.token } });
        assert.equal(downloaded.status, 200);
        assert.equal(downloaded.headers.get('x-content-type-options'), 'nosniff');
        assert.deepEqual(Buffer.from(await downloaded.arrayBuffer()), data);
        return { id, token: a.token, data };
    });
    await withServer(settings, async (call, base) => {
        const result = await fetch(base + `/feed/posts/${id}/attachment`, { headers: { Authorization: 'Bearer ' + token } });
        assert.deepEqual(Buffer.from(await result.arrayBuffer()), data);
        await call('DELETE', `/feed/posts/${id}`, 204, token);
        await call('GET', `/feed/posts/${id}/attachment`, 404, token);
    });
});

test('existing feed is backed up before attachment migration', async t => {
    const settings = testSettings(t);
    const a = await withServer(settings, async call => call('POST', '/account/register', 201, null, testUser(1, 'An')));
    const db = new DatabaseSync(settings.databasePath);
    db.exec('DROP TABLE feed_attachments'); db.close();
    await withServer(settings, async call => {
        assert.equal((await call('GET', '/account/me', 200, a.token)).user.id, a.user.id);
        assert.deepEqual((await call('GET', '/feed/posts', 200, a.token)).items, []);
    });
    assert.equal(readdirSync(path.dirname(settings.databasePath)).filter(n => n.includes('.before-feed-attachments-')).length, 1);
});

test('supported file signatures round-trip through authenticated feed API', async t => {
    const settings = testSettings(t);
    await withServer(settings, async (call, base) => {
        const a = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
        const b = await call('POST', '/account/register', 201, null, testUser(2, 'Binh'));
        // The server validates signatures, not full decoding or malware safety.
        const samples = [
            ['image/png', 'hinh.png', Buffer.from([137, 80, 78, 71, 13, 10, 26, 10, 1, 2])],
            ['image/jpeg', 'hinh.jpg', Buffer.from([255, 216, 255, 1, 2])],
            ['image/webp', 'hinh.webp', Buffer.from('RIFF1234WEBPdemo', 'ascii')],
            ['application/pdf', 'bai.pdf', Buffer.from('%PDF-1.7\nfixture', 'ascii')],
            ['text/plain', 'bai.txt', Buffer.from('Ôn tập Android', 'utf8')]
        ];
        for (const [mime, filename, bytes] of samples) {
            const id = randomUUID();
            const created = await call('POST', '/feed/posts', 201, a.token, {
                id, kind: 'QUESTION', body: 'Bài tập thử',
                attachment: { filename, mime, data: bytes.toString('base64') }
            });
            assert.deepEqual(created.attachment, { filename, mime, size: bytes.length });
            const downloaded = await fetch(base + `/feed/posts/${id}/attachment`, {
                headers: { Authorization: 'Bearer ' + b.token }
            });
            assert.equal(downloaded.status, 200);
            assert.equal(downloaded.headers.get('content-type').split(';')[0], mime);
            assert.deepEqual(Buffer.from(await downloaded.arrayBuffer()), bytes);
        }
    });
});

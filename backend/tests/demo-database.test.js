const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { randomBytes } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { createDemoDatabase, users } = require('../tools/create-demo-db');
const { withServer } = require('./http');

test('demo database seeds all features, can be used after restart and never overwrites existing data', async t => {
    const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-demo-test-'));
    t.after(() => fs.rmSync(directory, { recursive: true, force: true }));
    const databasePath = path.join(directory, 'fixture.sqlite');
    const password = randomBytes(16).toString('hex');
    await createDemoDatabase(databasePath, password);
    const before = fs.readFileSync(databasePath);
    await assert.rejects(createDemoDatabase(databasePath, password), /already exists/);
    assert.deepEqual(fs.readFileSync(databasePath), before);
    await assert.rejects(createDemoDatabase(path.join(directory, 'other.sqlite'), ''), /STUDYTALK_DEMO_PASSWORD/);
    const db = new DatabaseSync(databasePath, { readOnly: true });
    try {
        assert.equal(db.prepare('SELECT COUNT(*) n FROM account_users').get().n, 4);
        assert.equal(db.prepare('SELECT COUNT(*) n FROM account_sessions').get().n, 0);
        assert.equal(db.prepare('SELECT COUNT(*) n FROM contacts').get().n, 6);
        assert.equal(db.prepare('SELECT COUNT(*) n FROM conversations').get().n, 2);
        assert.equal(db.prepare('SELECT COUNT(*) n FROM messages').get().n, 4);
        assert.equal(db.prepare('SELECT COUNT(*) n FROM ai_history').get().n, 4);
        assert.equal(db.prepare('SELECT COUNT(*) n FROM feed_posts').get().n, 2);
        assert.equal(db.prepare('SELECT COUNT(*) n FROM feed_replies').get().n, 1);
        assert.equal(db.prepare('SELECT COUNT(*) n FROM feed_attachments').get().n, 1);
        assert.deepEqual(db.prepare('PRAGMA foreign_key_check').all(), []);
    } finally { db.close(); }
    await withServer({ host: '127.0.0.1', port: 0, databasePath, jwtSecret: randomBytes(32) }, async call => {
        const a = await call('POST', '/account/login', 200, null, { phone: users[0][0], password });
        const b = await call('POST', '/account/login', 200, null, { phone: users[1][0], password });
        assert.equal((await call('GET', '/contacts', 200, a.token)).items.length, 3);
        const direct = (await call('GET', '/conversations/direct', 200, b.token)).items[0];
        assert.equal((await call('GET', `/conversations/${direct.id}/messages`, 200, b.token)).items.length, 2);
        assert.equal((await call('GET', '/conversations?type=GROUP', 200, b.token)).items.length, 1);
        assert.equal((await call('GET', '/ai/history', 200, a.token)).items.length, 1);
        assert.equal((await call('GET', '/feed/posts', 200, a.token)).items.length, 2);
    });
});

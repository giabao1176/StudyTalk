const test = require('node:test');
const assert = require('node:assert/strict');
const { existsSync, readFileSync } = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');
const { randomUUID } = require('node:crypto');
const { openDatabase } = require('../database/open');
const { seedDemo } = require('../database/seed-demo');
const { tempDatabasePath } = require('./temp-db');

test('creates all five tables and preserves data when reopened', t => {
    const filename = tempDatabasePath(t);
    const id = randomUUID();
    let db = openDatabase(filename);
    try {
        const tables = db.prepare("SELECT name FROM sqlite_schema WHERE type = 'table' ORDER BY name").all();
        assert.deepEqual(tables.map(row => row.name), [
            'attachments', 'conversations', 'memberships', 'messages', 'users'
        ]);
        assert.equal(db.prepare('SELECT count(*) AS n FROM users').get().n, 0);
        db.prepare('INSERT INTO users (id, display_name) VALUES (?, ?)').run(id, "Test O'Brien");
    } finally {
        db.close();
    }
    assert.ok(existsSync(filename));
    db = openDatabase(filename);
    try {
        assert.equal(db.prepare('SELECT display_name FROM users WHERE id = ?').get(id).display_name, "Test O'Brien");
        assert.equal(db.prepare('PRAGMA foreign_keys').get().foreign_keys, 1);
    } finally {
        db.close();
    }
});

test('independent paths keep test fixtures out of another database', t => {
    const first = openDatabase(tempDatabasePath(t));
    const second = openDatabase(tempDatabasePath(t));
    try {
        seedDemo(first);
        assert.equal(first.prepare('SELECT count(*) AS n FROM users').get().n, 2);
        assert.equal(second.prepare('SELECT count(*) AS n FROM users').get().n, 0);
    } finally {
        first.close();
        second.close();
    }
});

test('does not initialize a second user directory in an existing unversioned database', t => {
    const filename = tempDatabasePath(t);
    const db = new DatabaseSync(filename);
    db.exec('CREATE TABLE account_users (id TEXT PRIMARY KEY)');
    db.close();
    assert.throws(() => openDatabase(filename).close(), /unversioned/);
    const original = new DatabaseSync(filename, { readOnly: true });
    try {
        assert.equal(original.prepare('PRAGMA user_version').get().user_version, 0);
        const tables = original.prepare("SELECT name FROM sqlite_schema WHERE type = 'table'").all();
        assert.deepEqual(tables.map(row => row.name), ['account_users']);
    } finally {
        original.close();
    }
});

test('refuses an incomplete schema even if the health query could read users', t => {
    const filename = tempDatabasePath(t);
    const db = openDatabase(filename);
    db.exec('DROP TABLE attachments');
    db.close();
    assert.throws(() => openDatabase(filename).close(), /attachments/);
});

test('refuses a v2 database missing a validation trigger', t => {
    const filename = tempDatabasePath(t);
    const db = openDatabase(filename);
    db.exec('DROP TRIGGER check_attachments_UPDATE');
    db.close();
    assert.throws(() => openDatabase(filename).close(), /Missing StudyTalk trigger/);
});

function createV1Database(filename) {
    const db = new DatabaseSync(filename);
    db.exec(readFileSync(path.join(__dirname, '../database/schema.sql'), 'utf8'));
    db.exec('PRAGMA user_version = 1');
    seedDemo(db);
    return db;
}

test('upgrades a populated v1 file once and preserves its memberships', t => {
    const filename = tempDatabasePath(t);
    const db = createV1Database(filename);
    const query = 'SELECT * FROM memberships ORDER BY user_id';
    const original = db.prepare(query).all();
    db.close();
    for (let i = 0; i < 2; i++) {
        const upgraded = openDatabase(filename);
        try {
            assert.equal(upgraded.prepare('PRAGMA user_version').get().user_version, 2);
            assert.deepEqual(upgraded.prepare(query).all(), original);
            assert.deepEqual(upgraded.prepare('PRAGMA foreign_key_check').all(), []);
            assert.throws(() => upgraded.prepare('UPDATE users SET display_name = ?').run('\t'), /display_name/);
        } finally {
            upgraded.close();
        }
    }
});

test('invalid legacy data rolls back the migration and leaves v1 intact', t => {
    const filename = tempDatabasePath(t);
    const db = createV1Database(filename);
    db.prepare('UPDATE conversations SET name = ?').run('\u00a0');
    db.close();
    assert.throws(() => openDatabase(filename).close(), /Invalid conversations.name/);
    const original = new DatabaseSync(filename, { readOnly: true });
    try {
        assert.equal(original.prepare('PRAGMA user_version').get().user_version, 1);
        assert.equal(original.prepare('SELECT name FROM conversations').get().name, '\u00a0');
        assert.equal(original.prepare("SELECT count(*) AS n FROM sqlite_schema WHERE type = 'trigger'").get().n, 0);
    } finally {
        original.close();
    }
});

test('rejects an unsupported schema version without altering existing data', t => {
    const filename = tempDatabasePath(t);
    const db = openDatabase(filename);
    try {
        db.exec('PRAGMA user_version = 99');
    } finally {
        db.close();
    }
    assert.throws(() => openDatabase(filename), /Unsupported StudyTalk database schema version: 99/);
    const reopened = new DatabaseSync(filename);
    try {
        assert.equal(reopened.prepare('PRAGMA user_version').get().user_version, 99);
    } finally {
        reopened.close();
    }
});

test('demo seed is repeatable and memberships require existing users and conversations', t => {
    const db = openDatabase(':memory:');
    t.after(() => db.close());
    seedDemo(db);
    seedDemo(db);
    assert.equal(db.prepare('SELECT count(*) AS n FROM memberships').get().n, 2);
    const { conversation_id, user_id } = db.prepare('SELECT * FROM memberships LIMIT 1').get();
    const add = db.prepare("INSERT INTO memberships VALUES (?, ?, 'MEMBER')");
    assert.throws(() => add.run(conversation_id, user_id), /UNIQUE constraint/);
    assert.throws(() => add.run(randomUUID(), user_id), /FOREIGN KEY constraint/);
    assert.throws(() => add.run(conversation_id, randomUUID()), /FOREIGN KEY constraint/);
    assert.throws(() => db.exec("UPDATE memberships SET role = 'OWNER'"), /CHECK constraint/);
});

test('messages reject duplicate retries and attachments require an existing message', t => {
    const db = openDatabase(':memory:');
    t.after(() => db.close());
    seedDemo(db);
    const { conversation_id, user_id } = db.prepare('SELECT * FROM memberships LIMIT 1').get();
    const addMessage = db.prepare(`INSERT INTO messages (id, conversation_id, sender_id, client_message_id, type, body)
                                   VALUES (?, ?, ?, ?, 'TEXT', ?)`);
    const clientId = randomUUID();
    const messageId = randomUUID();
    addMessage.run(messageId, conversation_id, user_id, clientId, 'Test');
    assert.throws(() => addMessage.run(randomUUID(), conversation_id, user_id, clientId, 'Test'), /UNIQUE constraint/);
    const attach = db.prepare('INSERT INTO attachments (id, message_id, storage_key, mime_type, size_bytes) VALUES (?, ?, ?, ?, ?)');
    assert.throws(() => attach.run(randomUUID(), randomUUID(), 'test-file', 'text/plain', 4), /FOREIGN KEY constraint/);
    attach.run(randomUUID(), messageId, 'test-file', 'text/plain', 4);
    assert.throws(() => attach.run(randomUUID(), messageId, 'test-file', 'text/plain', 4), /UNIQUE constraint/);
    for (const size of ['invalid', 3.25, -1]) {
        assert.throws(() => attach.run(randomUUID(), messageId, 'bad-size', 'text/plain', size), /size_bytes/);
        assert.throws(() => db.prepare('UPDATE attachments SET size_bytes = ?').run(size), /size_bytes/);
    }
});

test('conversation type and group name are checked', t => {
    const db = openDatabase(':memory:');
    t.after(() => db.close());
    const add = db.prepare('INSERT INTO conversations (id, type, name) VALUES (?, ?, ?)');
    assert.throws(() => add.run(randomUUID(), 'OTHER', 'Test'), /CHECK constraint/);
    assert.throws(() => add.run(randomUUID(), 'GROUP', null), /name/);
    add.run(randomUUID(), 'DIRECT', null);
});

test('rejects blank Unicode names on insert and update', t => {
    const db = openDatabase(':memory:');
    t.after(() => db.close());
    seedDemo(db);
    const blank = ' \t\n\u00a0\u202f\u3000';
    const user = db.prepare('INSERT INTO users (id, display_name) VALUES (?, ?)');
    const group = db.prepare("INSERT INTO conversations (id, type, name) VALUES (?, 'GROUP', ?)");
    assert.throws(() => user.run(randomUUID(), blank), /display_name/);
    assert.throws(() => group.run(randomUUID(), blank), /name/);
    assert.throws(() => db.prepare('UPDATE conversations SET name = ?').run(blank), /name/);
});

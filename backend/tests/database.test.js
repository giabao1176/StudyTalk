const test = require('node:test');
const assert = require('node:assert/strict');
const { existsSync, readdirSync } = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');
const { randomBytes, randomUUID } = require('node:crypto');
const { accountApi } = require('../account/server.cjs');
const { openDatabase } = require('../database/open');
const { tempDatabasePath } = require('./temp-db');
const { testUser, testSettings, withServer } = require('./http');

function backups(filename) {
    const directory = path.dirname(filename);
    return readdirSync(directory).filter(name => name.startsWith('test.sqlite.before-groups-'))
        .map(name => path.join(directory, name));
}

// Prepare an Account-only database through Hai's unmodified registration handler.
async function createAccountOnly(filename, key) {
    const db = new DatabaseSync(filename);
    try {
        let result;
        await accountApi(db, key).handler({
            method: 'POST', url: '/api/account/register', headers: {},
            socket: { remoteAddress: '127.0.0.1' }, body: testUser(1, 'An')
        }, {
            writeHead(status) { assert.equal(status, 201); },
            end(json) { result = JSON.parse(json); }
        });
        return result;
    } finally {
        db.close();
    }
}

test('upgrades a populated Account file once, retaining the original user, password and session', async t => {
    const settings = testSettings(t);
    const file = settings.databasePath;
    const account = await createAccountOnly(file, settings.jwtSecret);
    const snapshot = db => ({
        users: db.prepare('SELECT * FROM account_users').all(),
        sessions: db.prepare('SELECT * FROM account_sessions').all()
    });
    const original = new DatabaseSync(file, { readOnly: true });
    const before = snapshot(original);
    original.close();
    for (let i = 0; i < 2; i++) {
        await withServer(settings, async call => {
            const me = await call('GET', '/account/me', 200, account.token);
            assert.deepEqual(me.user, account.user);
        });
        const db = new DatabaseSync(file, { readOnly: true });
        try {
            assert.deepEqual(snapshot(db), before);
            assert.deepEqual(db.prepare('PRAGMA foreign_key_check').all(), []);
            assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check, 'ok');
        } finally {
            db.close();
        }
    }
    assert.equal(backups(file).length, 1);
    const backup = new DatabaseSync(backups(file)[0], { readOnly: true });
    try {
        assert.deepEqual(snapshot(backup), before);
        assert.equal(backup.prepare("SELECT 1 FROM sqlite_schema WHERE name = 'memberships'").get(), undefined);
    } finally {
        backup.close();
    }
});

test('a failed upgrade rolls back DDL without losing existing Account sessions', async t => {
    const file = tempDatabasePath(t);
    const key = randomBytes(32);
    const existing = await createAccountOnly(file, key);
    const db = new DatabaseSync(file);
    db.exec('CREATE INDEX memberships_by_user ON account_users(phone)');
    db.close();
    assert.throws(() => openDatabase(file, key), /already exists/);
    const reopened = new DatabaseSync(file);
    try {
        const session = accountApi(reopened, key).authenticate('Bearer ' + existing.token);
        assert.equal(session.userId, existing.user.id);
        assert.equal(reopened.prepare("SELECT 1 FROM sqlite_schema WHERE name='conversations'").get(), undefined);
    } finally {
        reopened.close();
    }
});

for (const version of [0, 1, 2, 99]) {
    test('refuses an unrelated or legacy users table without mutation, version ' + version, t => {
        const file = tempDatabasePath(t);
        const original = new DatabaseSync(file);
        original.exec(`CREATE TABLE users (id TEXT PRIMARY KEY);
            INSERT INTO users VALUES ('preserve'); PRAGMA user_version = ${version}`);
        original.close();
        assert.throws(() => openDatabase(file, randomBytes(32)), /Expected an Account database/);
        const db = new DatabaseSync(file, { readOnly: true });
        try {
            assert.equal(db.prepare('PRAGMA user_version').get().user_version, version);
            assert.equal(db.prepare('SELECT id FROM users').get().id, 'preserve');
            assert.equal(db.prepare("SELECT 1 FROM sqlite_schema WHERE name='account_users'").get(), undefined);
        } finally {
            db.close();
        }
    });
}

test('refuses an incomplete schema even if the health query could read account_users', t => {
    const file = tempDatabasePath(t);
    const key = randomBytes(32);
    const { db } = openDatabase(file, key);
    db.exec('DROP TABLE attachments');
    db.close();
    assert.throws(() => openDatabase(file, key), /attachments/);
});

test('independent paths keep account data isolated, foreign keys stay enabled after reopening', async t => {
    const first = testSettings(t);
    const second = testSettings(t);
    await withServer(first, call => call('POST', '/account/register', 201, null, testUser(1, "O'Brien")));
    assert.ok(existsSync(first.databasePath));
    for (const settings of [first, second]) {
        const { db } = openDatabase(settings.databasePath, settings.jwtSecret);
        try {
            assert.equal(db.prepare('PRAGMA foreign_keys').get().foreign_keys, 1);
            assert.equal(db.prepare('SELECT displayName FROM account_users').get()?.displayName,
                settings === first ? "O'Brien" : undefined);
        } finally {
            db.close();
        }
    }
});

async function withMember(t, run) {
    const settings = testSettings(t);
    const result = await withServer(settings, call =>
        call('POST', '/account/register', 201, null, testUser(1, 'An')));
    const { db } = openDatabase(settings.databasePath, settings.jwtSecret);
    try {
        const id = randomUUID();
        db.prepare("INSERT INTO conversations VALUES (?, 'GROUP', 'Java')").run(id);
        db.prepare("INSERT INTO memberships VALUES (?, ?, 'ADMIN')").run(id, result.user.id);
        run(db, id, result.user.id);
    } finally {
        db.close();
    }
}

test('memberships require real users, valid roles, existing conversations and unique pairs', t =>
    withMember(t, (db, id, userId) => {
        const add = db.prepare("INSERT INTO memberships VALUES (?, ?, 'MEMBER')");
        assert.throws(() => add.run(id, userId), /UNIQUE constraint/);
        assert.throws(() => add.run(randomUUID(), userId), /FOREIGN KEY constraint/);
        assert.throws(() => add.run(id, randomUUID()), /FOREIGN KEY constraint/);
        assert.throws(() => db.exec("UPDATE memberships SET role = 'OWNER'"), /CHECK constraint/);
    }));

test('messages reject duplicate retries and unknown senders, attachments validate ID, key and size', t =>
    withMember(t, (db, id, userId) => {
        const add = db.prepare(`INSERT INTO messages (id, conversation_id, sender_id, client_message_id, type, body)
                                VALUES (?, ?, ?, ?, 'TEXT', 'Test')`);
        const clientId = randomUUID();
        const messageId = randomUUID();
        assert.throws(() => add.run(messageId, id, randomUUID(), clientId), /FOREIGN KEY constraint/);
        add.run(messageId, id, userId, clientId);
        assert.throws(() => add.run(randomUUID(), id, userId, clientId), /UNIQUE constraint/);
        const attach = db.prepare("INSERT INTO attachments VALUES (?, ?, ?, 'text/plain', ?)");
        assert.throws(() => attach.run(randomUUID(), randomUUID(), 'test-file', 4), /FOREIGN KEY constraint/);
        attach.run(randomUUID(), messageId, 'test-file', 4);
        assert.throws(() => attach.run(randomUUID(), messageId, 'test-file', 4), /UNIQUE constraint/);
        for (const size of ['invalid', 3.25, -1]) {
            assert.throws(() => attach.run(randomUUID(), messageId, 'bad-size', size), /size_bytes/);
            assert.throws(() => db.prepare('UPDATE attachments SET size_bytes = ?').run(size), /size_bytes/);
        }
    }));

test('conversation type and group name are checked on insert and update', t => {
    const { db } = openDatabase(':memory:', randomBytes(32));
    t.after(() => db.close());
    const add = db.prepare('INSERT INTO conversations (id, type, name) VALUES (?, ?, ?)');
    assert.throws(() => add.run(randomUUID(), 'OTHER', 'Test'), /CHECK constraint/);
    assert.throws(() => add.run(randomUUID(), 'GROUP', null), /CHECK constraint/);
    add.run(randomUUID(), 'DIRECT', null);
    const blank = ' \t\n\u00a0\u202f\u3000';
    assert.throws(() => add.run(randomUUID(), 'GROUP', blank), /CHECK constraint/);
    add.run(randomUUID(), 'GROUP', 'Java');
    assert.throws(() => db.prepare("UPDATE conversations SET name = ? WHERE type = 'GROUP'").run(blank), /CHECK constraint/);
});

test('upgrades an existing PR #5 database once while retaining AI history and groups', async t => {
    const settings = testSettings(t);
    const { token, groupId } = await withServer(settings, async call => {
        const signup = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
        const group = await call('POST', '/conversations', 201, signup.token, { type: 'GROUP', name: 'Demo' });
        return { token: signup.token, groupId: group.id };
    });
    const db = new DatabaseSync(settings.databasePath);
    db.exec('DROP TABLE direct_conversations; DROP TABLE contacts;');
    db.close();
    for (let i = 0; i < 2; i++) {
        await withServer(settings, async call => {
            assert.equal((await call('GET', '/conversations/' + groupId, 200, token)).myRole, 'ADMIN');
            assert.deepEqual(await call('GET', '/contacts', 200, token), { items: [], nextCursor: null });
        });
    }
    const contactBackups = readdirSync(path.dirname(settings.databasePath))
        .filter(name => name.includes('.before-contacts-'));
    assert.equal(contactBackups.length, 1);
});

test('contacts and direct_conversations enforce self-exclusion, ordering and foreign keys', async t => {
    const settings = testSettings(t);
    const { a, b } = await withServer(settings, async call => {
        const a = (await call('POST', '/account/register', 201, null, testUser(1, 'An'))).user.id;
        const b = (await call('POST', '/account/register', 201, null, testUser(2, 'Binh'))).user.id;
        return { a, b };
    });
    const { db } = openDatabase(settings.databasePath, settings.jwtSecret);
    try {
        const addContact = db.prepare('INSERT INTO contacts VALUES (?, ?, 1)');
        assert.throws(() => addContact.run(a, a), /CHECK constraint/);
        assert.throws(() => addContact.run(a, randomUUID()), /FOREIGN KEY constraint/);
        addContact.run(a, b);
        assert.throws(() => addContact.run(a, b), /UNIQUE constraint/);

        const convId = randomUUID();
        db.prepare("INSERT INTO conversations VALUES (?, 'DIRECT', NULL)").run(convId);
        const addDirect = db.prepare('INSERT INTO direct_conversations VALUES (?, ?, ?, 1)');
        const [low, high] = a < b ? [a, b] : [b, a];
        assert.throws(() => addDirect.run(high, low, convId), /CHECK constraint/);
        assert.throws(() => addDirect.run(low, low, convId), /CHECK constraint/);
        assert.throws(() => addDirect.run(low, high, randomUUID()), /FOREIGN KEY constraint/);
        addDirect.run(low, high, convId);
    } finally {
        db.close();
    }
});

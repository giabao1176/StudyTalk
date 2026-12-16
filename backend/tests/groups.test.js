const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { testSettings, testUser, withServer } = require('./http');

const path = '/conversations';
const create = (name, memberIds = []) => ({ type: 'GROUP', name, memberIds });

async function register(call, n) {
    const fields = testUser(n, String.fromCharCode(64 + n));
    const signup = await call('POST', '/account/register', 201, null, fields);
    const { user, token } = await call('POST', '/account/login', 200, null, fields);
    assert.equal(user.id, signup.user.id);
    return { id: user.id, token, otherSession: signup.token };
}

function checkDatabase(settings, check) {
    const db = new DatabaseSync(settings.databasePath, { readOnly: true });
    try {
        assert.deepEqual(db.prepare('PRAGMA foreign_key_check').all(), []);
        assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check, 'ok');
        check(db);
    } finally {
        db.close();
    }
}

test('A creates, adds B, shares group and roster with B, excludes C and revokes B immediately', async t => {
    const settings = testSettings(t);
    const { a, b, id } = await withServer(settings, async call => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const c = await register(call, 3);
        const group = await call('POST', path, 201, a.token, create('  Ôn Java  '));
        assert.match(group.id, /^[0-9a-f-]{36}$/);
        assert.deepEqual(group, { id: group.id, type: 'GROUP', name: 'Ôn Java', memberCount: 1, myRole: 'ADMIN' });
        const detail = path + '/' + group.id;
        const roster = detail + '/members';
        const target = roster + '/' + b.id;

        await Promise.all([call('PUT', target, 204, a.token), call('PUT', target, 204, a.token)]);
        await call('PUT', roster + '/' + a.id, 204, a.token);
        for (const actor of [a, b]) {
            const expected = { ...group, memberCount: 2, myRole: actor === a ? 'ADMIN' : 'MEMBER' };
            assert.deepEqual(await call('GET', detail, 200, actor.token), expected);
            assert.deepEqual(await call('GET', path + '?type=GROUP', 200, actor.token),
                { items: [expected], nextCursor: null });
            const page = await call('GET', roster, 200, actor.token);
            assert.equal(page.nextCursor, null);
            assert.deepEqual(page.items.sort((x, y) => x.displayName.localeCompare(y.displayName)), [
                { userId: a.id, displayName: 'A', role: 'ADMIN' },
                { userId: b.id, displayName: 'B', role: 'MEMBER' }
            ]);
        }
        assert.deepEqual(await call('GET', path, 200, c.token), { items: [], nextCursor: null });
        for (const actor of [b, c]) {
            const status = actor === b ? 403 : 404;
            for (const [method, url, data] of [
                ['PATCH', detail, { name: 'Rejected' }], ['PUT', roster + '/' + c.id], ['DELETE', target]
            ]) {
                const error = await call(method, url, status, actor.token, data);
                assert.equal(error.error.code, status === 403 ? 'FORBIDDEN' : 'NOT_FOUND');
            }
        }
        await call('GET', detail, 404, c.token);
        await call('GET', roster, 404, c.token);
        await call('GET', detail + '?userId=' + a.id, 404, c.token);
        const renamed = await call('PATCH', detail, 200, a.token, { name: 'Ôn XML' });
        assert.equal(renamed.name, 'Ôn XML');
        assert.equal((await call('GET', detail, 200, b.token)).name, 'Ôn XML');
        await call('PATCH', '/account/me', 200, b.token, { displayName: 'B mới' });
        const afterProfile = await call('GET', roster, 200, a.token);
        assert.equal(afterProfile.items.find(m => m.userId === b.id).displayName, 'B mới');

        await call('DELETE', target, 204, a.token);
        await call('DELETE', target, 204, a.token);
        await call('GET', detail, 404, b.token);
        await call('GET', roster, 404, b.token);
        assert.deepEqual((await call('GET', path, 200, b.token)).items, []);
        const denied = await call('DELETE', roster + '/' + a.id, 409, a.token);
        assert.equal(denied.error.code, 'ADMIN_PROTECTED');
        assert.equal((await call('GET', detail, 200, a.token)).memberCount, 1);
        return { a, b, id: group.id };
    });

    await withServer(settings, async call => {
        const detail = path + '/' + id;
        const saved = await call('GET', detail, 200, a.token);
        assert.deepEqual(saved, { id, type: 'GROUP', name: 'Ôn XML', myRole: 'ADMIN', memberCount: 1 });
        await call('GET', detail, 404, b.token);
    });
    checkDatabase(settings, db => {
        assert.equal(db.prepare('SELECT count(*) AS n FROM memberships').get().n, 1);
    });
});

test('same-name groups isolate roles, edits and removal by conversation UUID', async t => {
    await withServer(testSettings(t), async call => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const first = await call('POST', path, 201, a.token, create('Java', [b.id]));
        const second = await call('POST', path, 201, b.token, create('Java', [a.id]));
        assert.notEqual(first.id, second.id);
        const mine = path + '/' + first.id;
        const other = path + '/' + second.id;
        assert.equal((await call('GET', mine, 200, a.token)).myRole, 'ADMIN');
        assert.equal((await call('GET', other, 200, a.token)).myRole, 'MEMBER');
        await call('PATCH', other, 403, a.token, { name: 'Android' });
        await call('PATCH', mine, 200, a.token, { name: 'Android' });
        assert.equal((await call('GET', other, 200, b.token)).name, 'Java');
        await call('DELETE', mine + '/members/' + b.id, 204, a.token);
        await call('GET', mine, 404, b.token);
        assert.equal((await call('GET', other, 200, b.token)).memberCount, 2);
    });
});

test('all seven endpoints require a live Account JWT and logout affects only its session', async t => {
    const settings = testSettings(t);
    await withServer(settings, async call => {
        const a = await register(call, 1);
        const group = await call('POST', path, 201, a.token, create('Test'));
        const detail = path + '/' + group.id;
        const target = detail + '/members/' + a.id;
        await call('POST', '/account/logout', 200, a.token, {});
        for (const token of [null, a.otherSession + 'x', a.token]) {
            for (const [method, url] of [['POST', path], ['GET', path], ['GET', detail],
                ['GET', detail + '/members'], ['PATCH', detail], ['PUT', target], ['DELETE', target]]) {
                const response = await call(method, url, 401, token);
                assert.deepEqual(response, { error: { code: 'UNAUTHENTICATED' } });
            }
        }
        await call('GET', detail, 200, a.otherSession);
    });
});

test('failed invite rolls back the group, creator and other memberships, then the same key succeeds', async t => {
    const settings = testSettings(t);
    await withServer(settings, async call => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const key = { 'Idempotency-Key': randomUUID() };
        const unknown = 'ffffffff-ffff-4fff-bfff-ffffffffffff';
        const failed = await call('POST', path, 409, a.token, create('Rollback', [b.id, unknown]), key);
        assert.equal(failed.error.code, 'MEMBER_UNAVAILABLE');
        checkDatabase(settings, db => {
            for (const table of ['conversations', 'memberships', 'group_creations']) {
                assert.equal(db.prepare('SELECT count(*) AS n FROM ' + table).get().n, 0);
            }
        });
        const group = await call('POST', path, 201, a.token, create('Java', [b.id]), key);
        assert.equal(group.memberCount, 2);
        const detail = path + '/' + group.id;
        await call('PUT', detail + '/members/' + unknown, 409, a.token);
        assert.equal((await call('GET', detail, 200, b.token)).memberCount, 2);
    });
});

test('retry key survives restart, distinguishes callers and payloads, and never duplicates memberships', async t => {
    const settings = testSettings(t);
    const key = { 'Idempotency-Key': randomUUID() };
    const { a, b, c, group } = await withServer(settings, async call => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const c = await register(call, 3);
        const group = await call('POST', path, 201, a.token, create('Java', [b.id, c.id]), key);
        assert.equal(group.memberCount, 3);
        return { a, b, c, group };
    });
    await withServer(settings, async call => {
        const replay = await call('POST', path, 200, a.token, create(' Java ', [c.id, b.id.toUpperCase()]), key);
        assert.deepEqual(replay, group);
        const conflict = await call('POST', path, 409, a.token, create('XML', [b.id, c.id]), key);
        assert.equal(conflict.error.code, 'IDEMPOTENCY_CONFLICT');
        const other = await call('POST', path, 201, b.token, create('Java', [a.id]), key);
        assert.notEqual(other.id, group.id);
        assert.equal((await call('GET', path, 200, a.token)).items.length, 2);
        assert.equal((await call('GET', path + '/' + group.id + '/members', 200, a.token)).items.length, 3);
    });
});

test('group and roster cursors are stable, scoped to the caller and exclude DIRECT conversations', async t => {
    const settings = testSettings(t);
    await withServer(settings, async call => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        const first = await call('POST', path, 201, a.token, create('Same', [b.id]));
        const second = await call('POST', path, 201, a.token, create('Same'));
        const direct = randomUUID();
        const db = new DatabaseSync(settings.databasePath);
        try {
            db.prepare("INSERT INTO conversations VALUES (?, 'DIRECT', NULL)").run(direct);
            db.prepare("INSERT INTO memberships VALUES (?, ?, 'MEMBER')").run(direct, a.id);
        } finally {
            db.close();
        }
        const detail = path + '/' + direct;
        await call('GET', detail, 404, a.token);
        await call('GET', detail + '/members', 404, a.token);
        await call('PATCH', detail, 404, a.token, { name: 'No' });
        await call('PUT', detail + '/members/' + b.id, 404, a.token);
        await call('DELETE', detail + '/members/' + a.id, 404, a.token);
        for (const [url, expected, key] of [
            [path, [first.id, second.id], 'id'],
            [path + '/' + first.id + '/members', [a.id, b.id], 'userId']
        ]) {
            const p1 = await call('GET', url + '?limit=1', 200, a.token);
            assert.equal(p1.nextCursor, p1.items[0][key]);
            const p2 = await call('GET', url + '?limit=1&cursor=' + p1.nextCursor, 200, a.token);
            assert.equal(p2.nextCursor, null);
            assert.deepEqual([...p1.items, ...p2.items].map(item => item[key]), expected.sort());
        }
    });
});

test('invalid names, sample IDs, caller overrides, roles, malformed filters and oversized JSON are rejected', async t => {
    await withServer(testSettings(t), async call => {
        const a = await register(call, 1);
        const b = await register(call, 2);
        for (const body of [
            create(' \t\u00a0\u202f'), create('x'.repeat(101)), create('a\u0000b'), create(99),
            create('X', [a.id]), create('X', ['sample-1']), create('X', [b.id, b.id.toUpperCase()]),
            create('X', [null]), create('X', {}), create('X', Array.from({ length: 100 }, () => randomUUID())),
            { ...create('X'), userId: b.id }, { ...create('X'), role: 'ADMIN' }, { type: 'DIRECT', name: 'X' }
        ]) {
            assert.equal((await call('POST', path, 400, a.token, body)).error.code, 'INVALID_INPUT');
        }
        await call('POST', path, 400, a.token, create('X'), { 'Idempotency-Key': 'sample' });
        await call('POST', path, 413, a.token, create('x'.repeat(17000)));
        for (const suffix of ['/123', '?limit=0', '?limit=101', '?cursor=x', '?type=DIRECT', '?userId=' + b.id]) {
            await call('GET', path + suffix, 400, a.token);
        }
        assert.deepEqual((await call('GET', path, 200, a.token)).items, []);
        const group = await call('POST', path, 201, a.token, create('Valid', [b.id]));
        const detail = path + '/' + group.id;
        await call('PATCH', detail, 400, b.token, { userId: a.id, name: 'No' });
        await call('PATCH', detail, 400, a.token, { name: '\u3000' });
        await call('PUT', detail + '/members/' + b.id, 400, a.token, { role: 'ADMIN' });
        assert.equal((await call('GET', detail, 200, b.token)).myRole, 'MEMBER');
    });
});

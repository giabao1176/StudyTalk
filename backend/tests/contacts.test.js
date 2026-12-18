const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { testSettings, testUser, withServer } = require('./http');

async function register(call, n, name) {
    const fields = testUser(n, name);
    const signup = await call('POST', '/account/register', 201, null, fields);
    const { user, token } = await call('POST', '/account/login', 200, null, fields);
    assert.equal(user.id, signup.user.id);
    return { ...user, token, otherSession: signup.token };
}

for (const route of ['/contacts', '/conversations/direct', '/contacts/lookup']) {
    test('revocation while receiving JSON prevents access to ' + route, async t => {
        const settings = testSettings(t);
        await withServer(settings, async (call, base, server) => {
            const a = await register(call, 1, 'An');
            const b = await register(call, 2, 'Binh');
            const db = new DatabaseSync(settings.databasePath);
            try {
                server.prependOnceListener('request', req => {
                    req.once('data', () => db.prepare('DELETE FROM account_sessions WHERE userId = ?').run(a.id));
                });
                const body = route === '/contacts' ? { userId: b.id }
                    : route === '/conversations/direct' ? { peerUserId: b.id } : { phone: b.phone };
                await call('POST', route, 401, a.token, body);
                assert.equal(db.prepare('SELECT count(*) n FROM contacts').get().n, 0);
                assert.equal(db.prepare('SELECT count(*) n FROM direct_conversations').get().n, 0);
            } finally {
                db.close();
            }
        });
    });
}

test('all contacts and direct routes require an active Account JWT', t =>
    withServer(testSettings(t), async call => {
        const a = await register(call, 1, 'An');
        const b = await register(call, 2, 'Binh');
        await call('POST', '/account/logout', 200, a.token, {});
        for (const token of [null, a.otherSession + 'x', a.token]) {
            for (const [method, path, body] of [
                ['POST', '/contacts/lookup', { phone: b.phone }],
                ['GET', '/contacts'],
                ['POST', '/contacts', { userId: b.id }],
                ['DELETE', '/contacts/' + b.id],
                ['GET', '/conversations/direct'],
                ['POST', '/conversations/direct', { peerUserId: b.id }]
            ]) {
                const res = await call(method, path, 401, token, body);
                assert.deepEqual(res, { error: { code: 'UNAUTHENTICATED' } });
            }
        }
        await call('GET', '/contacts', 200, a.otherSession);
    }));

test('lookup, add, list, profile refresh and remove contacts safely', t =>
    withServer(testSettings(t), async call => {
        const a = await register(call, 1, 'An');
        const b = await register(call, 2, 'Binh');
        const c = await register(call, 3, 'Chi');

        assert.deepEqual(await call('POST', '/contacts/lookup', 200, a.token, { phone: a.phone }), { candidate: null });
        assert.deepEqual(await call('POST', '/contacts/lookup', 200, a.token, { phone: '0999999999' }), { candidate: null });

        const found = await call('POST', '/contacts/lookup', 200, a.token, { phone: b.phone });
        assert.deepEqual(found, {
            candidate: { userId: b.id, displayName: 'Binh', phone: b.phone, isContact: false }
        });

        const added = await call('POST', '/contacts', 201, a.token, { userId: b.id });
        assert.equal(added.contact.userId, b.id);
        assert.equal(added.contact.displayName, 'Binh');
        assert.equal(added.contact.phone, b.phone);
        assert.equal(typeof added.contact.createdAt, 'number');

        const duplicate = await call('POST', '/contacts', 200, a.token, { userId: b.id.toUpperCase() });
        assert.deepEqual(duplicate, added);

        const afterLookup = await call('POST', '/contacts/lookup', 200, a.token, { phone: b.phone });
        assert.equal(afterLookup.candidate.isContact, true);

        await call('POST', '/contacts', 201, a.token, { userId: c.id });
        // Contact list reflects latest Account displayName and stays scoped to owner.
        await call('PATCH', '/account/me', 200, b.token, { displayName: 'Binh Updated' });
        assert.equal((await call('GET', '/contacts', 200, b.token)).items.length, 0);

        const p1 = await call('GET', '/contacts?limit=1', 200, a.token);
        assert.equal(p1.items.length, 1);
        assert.equal(p1.nextCursor, p1.items[0].userId);
        const p2 = await call('GET', '/contacts?limit=1&cursor=' + p1.nextCursor, 200, a.token);
        assert.equal(p2.nextCursor, null);
        const combined = [...p1.items, ...p2.items];
        assert.equal(combined.length, 2);
        assert.equal(combined.find(x => x.userId === b.id).displayName, 'Binh Updated');

        await call('DELETE', '/contacts/' + b.id, 204, a.token);
        await call('DELETE', '/contacts/' + b.id, 204, a.token);
        assert.equal((await call('GET', '/contacts', 200, a.token)).items.length, 1);
    }));

test('direct conversations are deduplicated across peers, scoped and excluded from groups', async t => {
    const settings = testSettings(t);
    await withServer(settings, async call => {
        const a = await register(call, 1, 'An');
        const b = await register(call, 2, 'Binh');
        const c = await register(call, 3, 'Chi');

        await call('POST', '/contacts', 201, a.token, { userId: b.id });
        const openedByA = await call('POST', '/conversations/direct', 201, a.token, { peerUserId: b.id });
        assert.match(openedByA.conversation.id, /^[0-9a-f-]{36}$/);
        assert.equal(openedByA.conversation.type, 'DIRECT');
        assert.equal(openedByA.conversation.peerUserId, b.id);
        assert.equal(openedByA.conversation.peerDisplayName, 'Binh');
        assert.equal(openedByA.conversation.peerPhone, b.phone);

        // Opening the reverse direction from B returns the exact same conversationId.
        const openedByB = await call('POST', '/conversations/direct', 200, b.token, { peerUserId: a.id });
        assert.equal(openedByB.conversation.id, openedByA.conversation.id);
        assert.equal(openedByB.conversation.peerUserId, a.id);
        assert.equal(openedByB.conversation.peerDisplayName, 'An');

        // Removing contact bookmark keeps existing direct conversation intact.
        await call('DELETE', '/contacts/' + b.id, 204, a.token);
        const listA = await call('GET', '/conversations/direct', 200, a.token);
        assert.equal(listA.items.length, 1);
        assert.equal(listA.items[0].id, openedByA.conversation.id);
        assert.equal((await call('GET', '/conversations/direct', 200, c.token)).items.length, 0);

        // Direct conversations never leak into Groups list or group detail.
        assert.deepEqual(await call('GET', '/conversations?type=GROUP', 200, a.token), { items: [], nextCursor: null });
        await call('GET', '/conversations/' + openedByA.conversation.id, 404, a.token);

        // Second direct conversation supports pagination cleanly.
        const ac = await call('POST', '/conversations/direct', 201, a.token, { peerUserId: c.id });
        const p1 = await call('GET', '/conversations/direct?limit=1', 200, a.token);
        assert.equal(p1.nextCursor, p1.items[0].id);
        const p2 = await call('GET', '/conversations/direct?limit=1&cursor=' + p1.nextCursor, 200, a.token);
        assert.equal(p2.nextCursor, null);
        assert.deepEqual(
            [...p1.items, ...p2.items].map(x => x.id).sort(),
            [openedByA.conversation.id, ac.conversation.id].sort()
        );
    });

    const db = new DatabaseSync(settings.databasePath, { readOnly: true });
    try {
        assert.deepEqual(db.prepare('PRAGMA foreign_key_check').all(), []);
        assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check, 'ok');
    } finally {
        db.close();
    }
});

test('simultaneous opens from both peers create exactly one direct conversation', async t => {
    const settings = testSettings(t);
    await withServer(settings, async (call, base) => {
        const a = await register(call, 1, 'An');
        const b = await register(call, 2, 'Binh');
        const payloads = [
            { token: a.token, body: { peerUserId: b.id } },
            { token: b.token, body: { peerUserId: a.id } }
        ];
        // The first creator returns 201 and the other returns 200, regardless of arrival order.
        const responses = await Promise.all(payloads.map(({ token, body }) => fetch(base + '/conversations/direct', {
            method: 'POST',
            headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
            body: JSON.stringify(body)
        })));
        assert.deepEqual(responses.map(response => response.status).sort(), [200, 201]);
        const results = await Promise.all(responses.map(response => response.json()));
        assert.equal(results[0].conversation.id, results[1].conversation.id);
        assert.equal(results[0].conversation.peerUserId, b.id);
        assert.equal(results[1].conversation.peerUserId, a.id);
        assert.equal((await call('GET', '/conversations/direct', 200, a.token)).items.length, 1);
        assert.equal((await call('GET', '/conversations/direct', 200, b.token)).items.length, 1);
    });
});

test('lookup rate limit, invalid inputs and non-existent targets are rejected cleanly', t =>
    withServer(testSettings(t), async call => {
        const a = await register(call, 1, 'An');
        const missing = randomUUID();

        for (const body of [{ phone: '123' }, { phone: '090000000' }, { phone: '0900000001', extra: 1 }, {}]) {
            assert.equal((await call('POST', '/contacts/lookup', 400, a.token, body)).error.code, 'INVALID_INPUT');
        }
        assert.equal((await call('POST', '/contacts', 400, a.token, { userId: a.id })).error.code, 'INVALID_INPUT');
        assert.equal((await call('POST', '/contacts', 400, a.token, { userId: 'sample-1' })).error.code, 'INVALID_INPUT');
        assert.equal((await call('POST', '/contacts', 404, a.token, { userId: missing })).error.code, 'NOT_FOUND');
        assert.equal((await call('POST', '/conversations/direct', 400, a.token, { peerUserId: a.id })).error.code, 'INVALID_INPUT');
        assert.equal((await call('POST', '/conversations/direct', 404, a.token, { peerUserId: missing })).error.code, 'NOT_FOUND');
        await call('DELETE', '/contacts/' + missing, 400, a.token, { unexpected: true });
        await call('POST', '/contacts/lookup', 413, a.token, { phone: '0'.repeat(17000) });

        for (let i = 0; i < 10; i++) {
            await call('POST', '/contacts/lookup', 200, a.token, { phone: '0900000001' });
        }
        const limited = await call('POST', '/contacts/lookup', 429, a.token, { phone: '0900000001' });
        assert.equal(limited.error.code, 'LOOKUP_LIMIT');
    }));

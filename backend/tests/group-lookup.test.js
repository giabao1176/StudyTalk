const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { testSettings, testUser, withServer } = require('./http');

async function setup(call) {
    const fields = testUser(1, 'An');
    const a = await call('POST', '/account/register', 201, null, fields);
    const b = await call('POST', '/account/register', 201, null, testUser(2, 'Binh'));
    const group = await call('POST', '/conversations', 201, a.token, { type: 'GROUP', name: 'Java' });
    const url = '/conversations/' + group.id;
    return { a, b, url, lookup: url + '/member-lookup', fields };
}

test('lookup requires an active admin and exposes only eligible ID and display name', t =>
    withServer(testSettings(t), async call => {
        const { a, b, url, lookup } = await setup(call);
        const query = { phone: b.user.phone };
        await call('POST', lookup, 401, null, query);
        await call('POST', lookup, 401, 'invalid', query);
        await call('POST', lookup, 404, b.token, query);
        await call('POST', '/conversations/' + randomUUID() + '/member-lookup', 404, a.token, query);
        assert.deepEqual(await call('POST', lookup, 200, a.token, query),
            { candidate: { userId: b.user.id, displayName: 'Binh' } });
        assert.equal((await call('GET', url, 200, a.token)).memberCount, 1);
        await call('PUT', url + '/members/' + b.user.id, 204, a.token);
        await call('POST', lookup, 403, b.token, { phone: a.user.phone });
        for (const phone of [a.user.phone, b.user.phone, '0000000099']) {
            assert.deepEqual(await call('POST', lookup, 200, a.token, { phone }), { candidate: null });
        }
        await call('POST', '/account/logout', 200, a.token);
        await call('POST', lookup, 401, a.token, query);
    }));

test('lookup rejects partial, wildcard, malformed, query-string and bulk requests', t =>
    withServer(testSettings(t), async call => {
        const { a, b, lookup } = await setup(call);
        const phone = b.user.phone;
        for (const value of ['0', '', '%', '000000000_', '1000000000', ' ' + phone, 123, null, [phone]]) {
            await call('POST', lookup, 400, a.token, { phone: value });
        }
        await call('POST', lookup, 400, a.token, { phone, userId: b.user.id });
        await call('POST', lookup + '?all=1', 400, a.token, { phone });
        await call('GET', lookup, 404, a.token);
    }));

test('lookup quota covers misses, other groups and new sessions but not another admin', t =>
    withServer(testSettings(t), async call => {
        const { a, b, fields, lookup } = await setup(call);
        const query = { phone: '0000000099' };
        for (let i = 0; i < 10; i++) await call('POST', lookup, 200, a.token, query);
        const next = await call('POST', '/account/login', 200, null, fields);
        for (const token of [next.token, b.token]) {
            const group = await call('POST', '/conversations', 201, token, { type: 'GROUP', name: 'XML' });
            const url = '/conversations/' + group.id + '/member-lookup';
            if (token === next.token) {
                const data = await call('POST', url, 429, token, query);
                assert.equal(data.error.code, 'LOOKUP_LIMIT');
            } else {
                await call('POST', url, 200, token, query);
            }
        }
    }));

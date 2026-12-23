const test = require('node:test');
const assert = require('node:assert/strict');
const { DatabaseSync } = require('node:sqlite');
const fs = require('node:fs');
const sharp = require('sharp');
const { testSettings, testUser, withServer } = require('./http');

test('profile ownership, privacy, validation and uniqueness across sessions', async t => {
    const settings = testSettings(t);
    await withServer(settings, async call => {
        const a = await call('POST', '/account/register', 201, null, testUser(1, 'An'));
        const b = await call('POST', '/account/register', 201, null, testUser(2, 'Binh'));
        const mine = '/profiles/me';
        const other = '/profiles/' + a.user.id;
        await call('GET', other, 401);
        const fields = { displayName: 'An', username: 'An_123', school: 'IT', bio: 'Notes', birthDate: '2004-02-29' };
        await call('PUT', mine, 400, a.token, { ...fields, userId: b.user.id });
        for (const bad of [{ displayName: '  ' }, { bio: ' ' }, { bio: 'a'.repeat(181) }, { showBirth: 1 },
            { username: '123' }, { birthDate: '2023-02-29' }, { birthDate: '2099-05-08' }]) {
            await call('PUT', mine, 400, a.token, { ...fields, ...bad });
        }
        const profile = await call('PUT', mine, 200, a.token, fields);
        assert.equal(profile.school, 'IT');
        assert.equal(profile.contacts, 0);
        await call('PUT', mine, 409, b.token, { displayName: 'Binh', username: 'an_123' });
        const publicView = await call('GET', other, 200, b.token);
        assert.equal(publicView.bio, 'Notes');
        for (const field of ['phone', 'birthDate', 'school', 'groups', 'contacts', 'showBirth'])
            assert.equal(field in publicView, false);
        await call('PUT', mine, 200, a.token, { ...fields, showBio: false, showStudy: true, showBirth: true });
        const next = await call('GET', other, 200, b.token);
        assert.equal(next.school, 'IT');
        assert.equal(next.birthDate, fields.birthDate);
        assert.equal('bio' in next, false);
        await call('PUT', other, 404, b.token, fields);
    });
});

test('profile photos verify decoded pixels, persist, strip metadata and revoke access', async t => {
    const settings = testSettings(t);
    const user = testUser(1, 'An');
    const image = await sharp({ create: { width: 600, height: 420, channels: 3, background: '#1d6358' } })
        .jpeg().withMetadata().toBuffer();
    const saved = await withServer(settings, async (call, base) => {
        const a = await call('POST', '/account/register', 201, null, user);
        const put = (buffer, type = 'avatar') => fetch(base + '/profiles/me/' + type, {
            method: 'PUT', headers: { Authorization: 'Bearer ' + a.token, 'Content-Type': 'image/jpeg' }, body: buffer
        });
        assert.equal((await put(image)).status, 200);
        assert.equal((await put(image, 'cover')).status, 200);
        assert.equal((await put(Buffer.from('invalid'))).status, 400);
        const wide = await sharp({ create: { width: 4097, height: 1, channels: 3, background: 'white' } }).jpeg().toBuffer();
        assert.equal((await put(wide)).status, 400);
        assert.equal((await put(Buffer.alloc(2097153))).status, 413);
        const check = await call('GET', '/profiles/me', 200, a.token);
        assert.ok(check.hasAvatar && check.hasCover);
        await call('POST', '/account/logout', 200, a.token);
        assert.equal((await put(image)).status, 401);
        return a.user.id;
    });
    await withServer(settings, async (call, base) => {
        const b = await call('POST', '/account/register', 201, null, testUser(2, 'Binh'));
        for (const [part, width] of [['avatar',512], ['avatar?size=thumb',128], ['cover',1280]]) {
            const response = await fetch(base + '/profiles/' + saved + '/' + part, { headers: { Authorization: 'Bearer ' + b.token } });
            assert.equal(response.status, 200);
            const meta = await sharp(Buffer.from(await response.arrayBuffer())).metadata();
            assert.equal(meta.width, width);
            assert.equal(meta.exif, undefined);
        }
        const login = await call('POST', '/account/login', 200, null, { phone: user.phone, password: user.password });
        for (const field of ['avatar','cover']) {
            await call('DELETE', '/profiles/me/' + field, 200, login.token);
            await call('GET', '/profiles/' + saved + '/' + field, 404, b.token);
        }
    });
});

test('upgrade a pre-profile database once and retain users and a readable backup', async t => {
    const settings = testSettings(t);
    const a = await withServer(settings, call => call('POST', '/account/register', 201, null, testUser(1, 'An')));
    const db = new DatabaseSync(settings.databasePath);
    db.exec('DROP TABLE profiles; DROP INDEX feed_posts_by_author');
    db.close();
    for (let i = 0; i < 2; i++) await withServer(settings, async call => {
        assert.equal((await call('GET', '/profiles/me', 200, a.token)).id, a.user.id);
    });
    const files = fs.globSync(settings.databasePath.replaceAll('\\','/') + '.before-profiles-*.sqlite');
    assert.equal(files.length, 1);
    const backup = new DatabaseSync(files[0], { readOnly: true });
    assert.equal(backup.prepare('SELECT id FROM account_users').get().id, a.user.id);
    backup.close();
});

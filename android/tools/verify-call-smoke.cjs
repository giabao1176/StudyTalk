// Opt-in smoke test. Run only on an explicitly disposable emulator: app data is cleared.
const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const { randomBytes, randomInt } = require('node:crypto');
const path = require('node:path');
const os = require('node:os');
const fs = require('node:fs');
const { startServer } = require('../../backend/server');
const install = require('./install-debug-apks.cjs');
const run = promisify(execFile);
const [device, flag] = process.argv.slice(2);
const adb = path.join(process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk'), 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
async function verify() {
    if (!/^emulator-\d+$/.test(device || '') || flag !== '--disposable') throw Error('Use: node tools/verify-call-smoke.cjs emulator-PORT --disposable');
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-call-'));
    const db = path.join(dir, 'fixture.sqlite');
    let server;
    try {
        server = await startServer({ host: '127.0.0.1', port: 8080, databasePath: db, jwtSecret: randomBytes(32) });
        const password = randomBytes(16).toString('hex');
        const phones = new Set();
        while (phones.size < 2) phones.add('0' + randomInt(100000000, 1000000000));
        const [phoneA, phoneB] = phones;
        async function api(method, route, token, body) {
            const response = await fetch('http://127.0.0.1:8080/api' + route, { method,
                headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) },
                body: JSON.stringify(body) });
            if (!response.ok) throw Error('Fixture API failed: ' + route + ' ' + response.status);
            return response.json();
        }
        const alice = await api('POST', '/account/register', null, { phone: phoneA, password, displayName: 'Alice' });
        const bob = await api('POST', '/account/register', null, { phone: phoneB, password, displayName: 'Bob' });
        const direct = await api('POST', '/conversations/direct', alice.token, { peerUserId: bob.user.id });
        await install(device);
        await run(adb, ['-s', device, 'shell', 'pm', 'clear', 'vn.edu.course.studytalk']);
        await run(adb, ['-s', device, 'shell', 'pm', 'grant', 'vn.edu.course.studytalk', 'android.permission.RECORD_AUDIO']);
        const result = await run(adb, ['-s', device, 'shell', 'am', 'instrument', '-w', '-e', 'scenario', 'call-smoke',
            '-e', 'phoneA', phoneA, '-e', 'password', password, '-e', 'conversationId', direct.conversation.id,
            'vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner'], { timeout: 180000 });
        if (!result.stdout.includes('PASS Room + UI call-smoke')) throw Error('Android call smoke test failed: ' + result.stdout);
        console.log('PASS one Android joins and toggles microphone. Audio and multiple devices were not tested.');
    } finally {
        if (server?.listening) await new Promise(resolve => { server.close(resolve); server.closeAllConnections(); });
        const parent = path.resolve(os.tmpdir()) + path.sep;
        if (!path.resolve(dir).startsWith(parent) || !path.basename(dir).startsWith('studytalk-call-')) throw Error('Unsafe temporary path');
        fs.rmSync(dir, { recursive: true, force: true });
    }
}
verify().catch(error => { console.error(error.message); process.exitCode = 1; });

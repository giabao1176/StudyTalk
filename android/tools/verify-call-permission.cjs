// Tests Android's real microphone permission prompt. Use only a disposable emulator.
const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const { randomBytes, randomInt } = require('node:crypto');
const path = require('node:path'), os = require('node:os'), fs = require('node:fs');
const { startServer } = require('../../backend/server');
const install = require('./install-debug-apks.cjs');
const run = promisify(execFile);
const [device, mode, flag] = process.argv.slice(2);
const adb = path.join(process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk'), 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
const runner = 'vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner';

async function verify() {
    if (!/^emulator-\d+$/.test(device || '') || !['grant', 'deny'].includes(mode) || flag !== '--disposable')
        throw Error('Use: node tools/verify-call-permission.cjs emulator-PORT grant|deny --disposable');
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-call-permission-'));
    let server;
    try {
        server = await startServer({ host: '127.0.0.1', port: 8080, databasePath: path.join(dir, 'fixture.sqlite'), jwtSecret: randomBytes(32) });
        const password = randomBytes(16).toString('hex'), phones = new Set();
        while (phones.size < 2) phones.add('0' + randomInt(100000000, 1000000000));
        const [phoneA, phoneB] = phones;
        async function api(route, token, body) {
            const response = await fetch('http://127.0.0.1:8080/api' + route, { method: 'POST',
                headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) }, body: JSON.stringify(body) });
            if (!response.ok) throw Error('Fixture API failed: ' + route + ' ' + response.status);
            return response.json();
        }
        const alice = await api('/account/register', null, { phone: phoneA, password, displayName: 'Caller' });
        const bob = await api('/account/register', null, { phone: phoneB, password, displayName: 'Listener' });
        const room = (await api('/conversations/direct', alice.token, { peerUserId: bob.user.id })).conversation.id;
        await install(device);
        await run(adb, ['-s', device, 'shell', 'pm', 'clear', 'vn.edu.course.studytalk']);
        await run(adb, ['-s', device, 'shell', 'pm', 'revoke', 'vn.edu.course.studytalk', 'android.permission.RECORD_AUDIO']);
        const scenario = 'call-permission-' + mode;
        const result = await run(adb, ['-s', device, 'shell', 'am', 'instrument', '-w', '-e', 'scenario', scenario,
            '-e', 'phoneA', phoneB, '-e', 'password', password, '-e', 'conversationId', room, runner],
            { timeout: 180000, maxBuffer: 2000000, windowsHide: true });
        if (!result.stdout.includes('PASS Room + UI ' + scenario)) throw Error('Permission prompt failed: ' + result.stdout + result.stderr);
        console.log('PASS Android runtime microphone ' + mode + ' prompt and call behavior.');
    } finally {
        if (server?.listening) await new Promise(resolve => { server.close(resolve); server.closeAllConnections(); });
        const parent = path.resolve(os.tmpdir()) + path.sep;
        if (!path.resolve(dir).startsWith(parent) || !path.basename(dir).startsWith('studytalk-call-permission-')) throw Error('Unsafe temporary path');
        fs.rmSync(dir, { recursive: true, force: true });
    }
}
verify().catch(error => { console.error(error.message); process.exitCode = 1; });

// Exercises the in-app incoming invitation on two disposable Android emulators.
// This clears StudyTalk app data and grants microphone access on both selected emulators.
const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const { randomBytes, randomInt } = require('node:crypto');
const path = require('node:path'), os = require('node:os'), fs = require('node:fs');
const { startServer } = require('../../backend/server');
const install = require('./install-debug-apks.cjs');
const run = promisify(execFile);
const [caller, listener, mode, flag] = process.argv.slice(2);
const adb = path.join(process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk'), 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
const runner = 'vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner';

function startInstrumentation(device, scenario, phone, password, room) {
    const args = ['-s', device, 'shell', 'am', 'instrument', '-w', '-e', 'scenario', scenario, '-e', 'phoneA', phone,
        '-e', 'password', password, '-e', 'conversationId', room, '-e', 'expectedCount', '2', runner];
    let ready;
    const readyPromise = new Promise(resolve => { ready = resolve; });
    let text = '';
    const completion = new Promise((resolve, reject) => {
        const child = execFile(adb, args, { timeout: 210000, maxBuffer: 2000000, windowsHide: true }, (error, stdout, stderr) => {
            const output = text + stdout + stderr;
            if (error) return reject(Error('Device ' + scenario + ' failed: ' + output));
            if (!output.includes('PASS Room + UI ' + scenario)) return reject(Error('Device ' + scenario + ' failed: ' + output));
            resolve(output);
        });
        child.stdout.on('data', chunk => {
            text += chunk;
            if ((text.includes('STEP invite-listening') || text.includes('STEP call-ready')) && ready) {
                const notify = ready;
                ready = null;
                notify();
            }
        });
    });
    return { ready: readyPromise, completion };
}

async function verify() {
    if (!/^emulator-\d+$/.test(caller || '') || !/^emulator-\d+$/.test(listener || '') || caller === listener
            || !['accept', 'decline'].includes(mode) || flag !== '--disposable')
        throw Error('Use: node tools/verify-call-invites.cjs emulator-CALLER emulator-LISTENER accept|decline --disposable');
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-call-invites-'));
    let server;
    try {
        server = await startServer({ host: '127.0.0.1', port: 8080, databasePath: path.join(dir, 'fixture.sqlite'), jwtSecret: randomBytes(32) });
        const password = randomBytes(16).toString('hex');
        const phones = new Set();
        while (phones.size < 2) phones.add('0' + randomInt(100000000, 1000000000));
        const [phoneA, phoneB] = phones;
        async function register(phone, displayName) {
            const response = await fetch('http://127.0.0.1:8080/api/account/register', { method: 'POST',
                headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ phone, password, displayName }) });
            if (!response.ok) throw Error('Fixture account registration failed: ' + response.status);
            return response.json();
        }
        const alice = await register(phoneA, 'Caller');
        const bob = await register(phoneB, 'Listener');
        const response = await fetch('http://127.0.0.1:8080/api/conversations/direct', { method: 'POST',
            headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + alice.token },
            body: JSON.stringify({ peerUserId: bob.user.id }) });
        if (!response.ok) throw Error('Fixture conversation creation failed: ' + response.status);
        const room = (await response.json()).conversation.id;

        for (const device of [caller, listener]) {
            await install(device);
            await run(adb, ['-s', device, 'shell', 'pm', 'clear', 'vn.edu.course.studytalk']);
            await run(adb, ['-s', device, 'shell', 'pm', 'grant', 'vn.edu.course.studytalk', 'android.permission.RECORD_AUDIO']);
        }
        const incomingScenario = 'call-invite-listener-' + mode;
        const outgoingScenario = 'call-invite-origin-' + mode;
        const incoming = startInstrumentation(listener, incomingScenario, phoneB, password, room);
        await incoming.ready;
        const outgoing = startInstrumentation(caller, outgoingScenario, phoneA, password, room);
        const [originOutput, listenerOutput] = await Promise.all([outgoing.completion, incoming.completion]);
        if (!listenerOutput.includes('STEP invite-received')) throw Error('Android receiver never observed the realtime call invitation');
        if (mode === 'accept' && (!originOutput.includes('STEP call-ready') || !listenerOutput.includes('STEP invite-accepted')))
            throw Error('Accepted invite did not complete both Android call screens');
        if (mode === 'decline' && (!originOutput.includes('STEP decline-left-caller-alone') || !listenerOutput.includes('STEP invite-declined')))
            throw Error('Declined invite did not leave the caller alone');
        console.log('PASS two Android emulators exercised incoming call ' + mode + '; ' +
            (mode === 'accept' ? 'both devices exchanged inbound and outbound WebRTC audio RTP.' : 'caller remained in a one-person call.'));
    } finally {
        if (server?.listening) await new Promise(resolve => { server.close(resolve); server.closeAllConnections(); });
        const parent = path.resolve(os.tmpdir()) + path.sep;
        if (!path.resolve(dir).startsWith(parent) || !path.basename(dir).startsWith('studytalk-call-invites-')) throw Error('Unsafe temporary path');
        fs.rmSync(dir, { recursive: true, force: true });
    }
}
verify().catch(error => { console.error(error.message); process.exitCode = 1; });

// Only disposable emulators: this script clears StudyTalk app data on both devices.
const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const { randomBytes, randomInt } = require('node:crypto');
const path = require('node:path'), os = require('node:os'), fs = require('node:fs');
const { startServer } = require('../../backend/server');
const install = require('./install-debug-apks.cjs');
const run = promisify(execFile);
const argv = process.argv.slice(2);
const hostAudio = argv.includes('--host-audio');
const flag = argv.includes('--disposable') ? '--disposable' : null;
const devices = argv.filter(value => /^emulator-\d+$/.test(value));
const adb = path.join(process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk'), 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
const runner = 'vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner';
function instrument(device, scenario, phone, password, room, expectedCount, ready, connected) {
    const args = ['-s', device, 'shell', 'am', 'instrument', '-w', '-e', 'scenario', scenario, '-e', 'phoneA', phone,
        '-e', 'password', password, '-e', 'conversationId', room, '-e', 'expectedCount', String(expectedCount),
        '-e', 'hostAudio', hostAudio ? 'yes' : 'no', runner];
    return new Promise((resolve, reject) => {
        let text = '', started = false, mediaStarted = false, other;
        const child = execFile(adb, args, { timeout: 240000, maxBuffer: 2000000, windowsHide: true }, async (error, stdout) => {
            if (error) return reject(error);
            if (!stdout.includes('PASS Room + UI ' + scenario)) return reject(Error('Device ' + scenario + ' failed: ' + stdout));
            try { if (ready && !started) throw Error('First device did not enter call'); if (other) await other; resolve(); }
            catch (failure) { reject(failure); }
        });
        child.stdout.on('data', chunk => {
            text += chunk;
            if (ready && !started && text.includes('STEP call-ready')) { started = true; other = ready(); other.catch(() => {}); }
            if (connected && !mediaStarted && text.includes('STEP call-connected')) {
                mediaStarted = true;
                connected(device);
            }
        });
    });
}
async function verify() {
    if (![2, 4].includes(devices.length) || devices.some(d => !/^emulator-\d+$/.test(d))
            || new Set(devices).size !== devices.length || flag !== '--disposable'
            || argv.some(value => value !== '--disposable' && value !== '--host-audio' && !/^emulator-\d+$/.test(value)))
        throw Error('Use: node tools/verify-call-two.cjs <two or four emulator-PORTs> --disposable [--host-audio]');
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-call-two-'));
    let server;
    try {
        server = await startServer({ host: '127.0.0.1', port: 8080, databasePath: path.join(dir, 'fixture.sqlite'), jwtSecret: randomBytes(32) });
        const password = randomBytes(16).toString('hex'), phones = new Set();
        while (phones.size < devices.length) phones.add('0' + randomInt(100000000, 1000000000));
        const phoneList = [...phones];
        async function api(route, token, body) {
            const response = await fetch('http://127.0.0.1:8080/api' + route, { method: 'POST',
                headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) }, body: JSON.stringify(body) });
            if (!response.ok) throw Error('Fixture API failed: ' + route + ' ' + response.status);
            return response.json();
        }
        const users = [];
        for (let i = 0; i < devices.length; i++) users.push(await api('/account/register', null,
            { phone: phoneList[i], password, displayName: 'User ' + i }));
        let room;
        if (devices.length === 2) {
            room = (await api('/conversations/direct', users[0].token, { peerUserId: users[1].user.id })).conversation.id;
        } else {
            room = (await api('/conversations', users[0].token, { type: 'GROUP', name: 'Call test', memberIds: users.slice(1).map(u => u.user.id) })).id;
        }
        for (const target of devices) {
            await install(target);
            await run(adb, ['-s', target, 'shell', 'pm', 'clear', 'vn.edu.course.studytalk']);
            await run(adb, ['-s', target, 'shell', 'pm', 'grant', 'vn.edu.course.studytalk', 'android.permission.RECORD_AUDIO']);
            if (hostAudio) await run(adb, ['-s', target, 'emu', 'avd', 'hostmicon']);
        }
        let connectedCount = 0, speechPromise, previewPromise;
        const onConnected = device => {
            if (!previewPromise) {
                const preview = path.join(__dirname, '..', 'build', 'call-connected-preview.png');
                previewPromise = run(adb, ['-s', device, 'exec-out', 'screencap', '-p'], { encoding: 'buffer', windowsHide: true })
                    .then(result => fs.writeFileSync(preview, result.stdout));
            }
            if (!hostAudio || devices.length !== 2 || ++connectedCount !== devices.length) return;
            speechPromise = run(process.platform === 'win32' ? 'powershell.exe' : 'sh', process.platform === 'win32'
                ? ['-NoProfile', '-Command', '$voice = New-Object -ComObject SAPI.SpVoice; $voice.Volume = 90; [void]$voice.Speak("StudyTalk voice check one two three.")']
                : ['-c', 'printf "StudyTalk voice check one two three\\n"'], { timeout: 20000, windowsHide: true });
        };
        await instrument(devices[0], 'call-live-a', phoneList[0], password, room, devices.length,
            () => Promise.all(devices.slice(1).map((device, index) => instrument(device, 'call-live-b', phoneList[index + 1], password, room, devices.length, null, onConnected))), onConnected);
        if (speechPromise) await speechPromise;
        if (previewPromise) await previewPromise;
        console.log(hostAudio && devices.length === 2
            ? 'PASS two Android emulators exchanged audio packets and the remote side recorded non-silent audio while the host microphone received a generated test phrase.'
            : 'PASS ' + devices.length + ' Android emulators exchanged WebRTC audio packets with every peer. Audible speech was not tested in this run.');
    } finally {
        if (server?.listening) await new Promise(resolve => { server.close(resolve); server.closeAllConnections(); });
        const parent = path.resolve(os.tmpdir()) + path.sep;
        if (!path.resolve(dir).startsWith(parent) || !path.basename(dir).startsWith('studytalk-call-two-')) throw Error('Unsafe temporary path');
        fs.rmSync(dir, { recursive: true, force: true });
    }
}
verify().catch(error => { console.error(error.message); process.exitCode = 1; });

// Use only an explicitly disposable emulator: this script clears its StudyTalk app data.
const { execFile } = require('node:child_process');
const { randomBytes, randomInt } = require('node:crypto');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { promisify } = require('node:util');
const { startServer } = require('../../backend/server');

const [device, flag, chatFlag] = process.argv.slice(2);
const sdk = process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk');
const adb = path.join(sdk, 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
const run = promisify(execFile);
const runner = 'vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner';

async function verify() {
    if (!/^emulator-\d+$/.test(device || '') || flag !== '--disposable'
            || (chatFlag !== undefined && chatFlag !== '--chat')) {
        throw new Error('Usage: node tools/verify-contacts.cjs emulator-PORT --disposable [--chat] (clears app data)');
    }
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-contacts-'));
    const databasePath = path.join(dir, 'fixtures.sqlite');
    let server;
    try {
        server = await startServer({ host: '127.0.0.1', port: 8080, databasePath, jwtSecret: randomBytes(32) });
        const password = randomBytes(16).toString('hex');
        const phones = new Set();
        while (phones.size < 2) phones.add('0' + randomInt(100000000, 1000000000));
        const [phoneA, phoneB] = phones;
        for (const [phone, displayName] of [[phoneA, 'Alice'], [phoneB, 'Bob']]) {
            const result = await fetch('http://127.0.0.1:8080/api/account/register', {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ phone, password, displayName })
            });
            if (result.status !== 201) throw new Error('Could not register disposable fixture');
            await result.body.cancel();
        }
        const cleared = await run(adb, ['-s', device, 'shell', 'pm', 'clear', 'vn.edu.course.studytalk'],
            { windowsHide: true });
        if (cleared.stdout.trim() !== 'Success') throw new Error('Could not clear the disposable app');
        const { stdout } = await run(adb, ['-s', device, 'shell', 'am', 'instrument', '-w',
            '-e', 'scenario', 'contacts-direct', '-e', 'phoneA', phoneA, '-e', 'phoneB', phoneB,
            '-e', 'password', password, '-e', 'chat', chatFlag === '--chat' ? 'yes' : 'no', runner],
        { windowsHide: true, timeout: 300000, maxBuffer: 2000000 });
        if (!stdout.includes('PASS Room + UI contacts-direct')) throw new Error('Device test failed:\n' + stdout);
        console.log('PASS contacts, direct navigation, back, and account isolation'
            + (chatFlag === '--chat' ? ', and two-way text messages' : ''));
    } finally {
        if (server?.listening) await new Promise(resolve => { server.close(resolve); server.closeAllConnections(); });
        for (const suffix of ['', '-wal', '-shm', '-journal']) {
            const file = databasePath + suffix;
            if (fs.existsSync(file)) fs.unlinkSync(file);
        }
        fs.rmdirSync(dir);
    }
}

verify().catch(error => { console.error(error.message); process.exitCode = 1; });

// Use only an explicitly disposable emulator: this script clears its StudyTalk app data.
const { execFile } = require('node:child_process');
const { randomBytes, randomInt, randomUUID } = require('node:crypto');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { promisify } = require('node:util');
const { startServer } = require('../../backend/server');

const [device, flag, chatFlag, peerDevice] = process.argv.slice(2);
const sdk = process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk');
const adb = path.join(sdk, 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
const run = promisify(execFile);
const runner = 'vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner';

function instrument(args, onReady) {
    return new Promise((resolve, reject) => {
        let collected = '';
        let pending;
        let stepFailure;
        const child = execFile(adb, args, { windowsHide: true, timeout: 300000, maxBuffer: 2000000 },
            async (error, stdout) => {
                if (pending) {
                    try { await pending; } catch (failure) { stepFailure = failure; }
                }
                if (stepFailure) return reject(stepFailure);
                if (error) return reject(error);
                if (onReady && !pending) return reject(new Error('Device did not reach realtime step'));
                resolve(stdout);
            });
        child.stdout.on('data', chunk => {
            collected += chunk;
            const match = /STEP direct-ready ([0-9a-f-]{36})/.exec(collected);
            if (onReady && match && !pending) {
                pending = onReady(match[1]);
                pending.catch(failure => { stepFailure = failure; child.kill(); });
            }
        });
    });
}

async function verify() {
    if (!/^emulator-\d+$/.test(device || '') || flag !== '--disposable'
            || (chatFlag !== undefined && !['--chat', '--realtime', '--feed-live', '--two-devices'].includes(chatFlag))
            || (chatFlag === '--two-devices' && (!/^emulator-\d+$/.test(peerDevice || '') || peerDevice === device))
            || (chatFlag !== '--two-devices' && peerDevice !== undefined)) {
        throw new Error('Usage: node tools/verify-contacts.cjs emulator-PORT --disposable [--chat|--realtime|--feed-live|--two-devices emulator-PORT] (clears app data)');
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
        let bobToken;
        for (const [phone, displayName] of [[phoneA, 'Alice'], [phoneB, 'Bob']]) {
            const result = await fetch('http://127.0.0.1:8080/api/account/register', {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ phone, password, displayName })
            });
            if (result.status !== 201) throw new Error('Could not register disposable fixture');
            const account = await result.json();
            if (displayName === 'Bob') bobToken = account.token;
        }
        const feedFixture = await fetch('http://127.0.0.1:8080/api/feed/posts', {
            method: 'POST', headers: { Authorization: 'Bearer ' + bobToken, 'Content-Type': 'application/json' },
            body: JSON.stringify({ id: randomUUID(), kind: 'QUESTION', body: 'Cùng học Room nhé!' })
        });
        if (feedFixture.status !== 201) throw new Error('Could not create community fixture');
        await feedFixture.body.cancel();
        for (const target of chatFlag === '--two-devices' ? [device, peerDevice] : [device]) {
            const cleared = await run(adb, ['-s', target, 'shell', 'pm', 'clear', 'vn.edu.course.studytalk'],
                { windowsHide: true });
            if (cleared.stdout.trim() !== 'Success') throw new Error('Could not clear the disposable app on ' + target);
        }
        const argsFor = (target, scenario, id) => ['-s', target, 'shell', 'am', 'instrument', '-w',
            '-e', 'scenario', scenario, '-e', 'phoneA', phoneA, '-e', 'phoneB', phoneB,
            '-e', 'password', password, '-e', 'chat', chatFlag ? 'yes' : 'no',
            '-e', 'realtime', chatFlag === '--realtime' ? 'yes' : 'no',
            '-e', 'feedRealtime', chatFlag === '--feed-live' ? 'yes' : 'no',
            ...(id ? ['-e', 'conversationId', id] : []), runner];
        const onReady = chatFlag === '--two-devices' ? async id => {
            console.log('PASS Alice opened the direct chat; starting Bob on the second device');
            const peer = await instrument(argsFor(peerDevice, 'contacts-live-b', id));
            if (!peer.includes('PASS Room + UI contacts-live-b')) throw new Error('Peer device failed:\n' + peer);
            console.log('PASS Bob received the reply on the second device');
        } : !['--realtime', '--feed-live'].includes(chatFlag) ? null : async id => {
            const isFeed = chatFlag === '--feed-live';
            const response = await fetch('http://127.0.0.1:8080/api/' + (isFeed ? 'feed/posts/' + id + '/replies' : 'conversations/' + id + '/messages'), {
                method: 'POST', headers: { Authorization: 'Bearer ' + bobToken, 'Content-Type': 'application/json' },
                body: JSON.stringify(isFeed ? { id: randomUUID(), body: 'Lời giải realtime của Bob' }
                    : { type: 'TEXT', clientMessageId: randomUUID(), body: 'Live from Bob' })
            });
            if (response.status !== 201) throw new Error('Realtime fixture message failed: HTTP ' + response.status);
            await response.body.cancel();
        };
        const scenario = chatFlag === '--two-devices' ? 'contacts-live-a' : 'contacts-direct';
        const stdout = await instrument(argsFor(device, scenario), onReady);
        if (!stdout.includes('PASS Room + UI ' + scenario)) throw new Error('Device test failed:\n' + stdout);
        if (chatFlag === '--two-devices') {
            console.log('PASS contacts, direct navigation, and live messages on two Android devices');
        } else {
            console.log('PASS contacts, direct navigation, back, and account isolation'
                + (chatFlag ? ', and two-way text messages' : '')
                + (chatFlag === '--realtime' ? ', and live receipt from a second account' : '')
                + (chatFlag === '--feed-live' ? ', image upload/preview and live feed reply from a second account' : ''));
        }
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

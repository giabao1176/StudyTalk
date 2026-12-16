// Only use a disposable emulator with debug + androidTest APKs and a signed-out Account.
const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const { randomBytes } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { setTimeout: wait } = require('node:timers/promises');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { startServer } = require('../../backend/server');
const { MockAiProvider } = require('../../backend/services/ai-provider');

const [device, flag] = process.argv.slice(2);
const sdk = process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk');
const adb = path.join(sdk, 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
const runner = 'vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner';
const capture = flag === '--evidence';

async function verify() {
    if (!/^emulator-\d+$/.test(device)) throw new Error('Choose a disposable emulator ID');
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-assistant-'));
    const databasePath = path.join(dir, 'assistant.sqlite');
    let server;
    let db;
    let dropped = false;
    let staleSource = false;
    let afterMismatch;
    let late = false;
    const modes = new Set();
    const mock = new MockAiProvider();
    const aiProvider = {
        source: 'mock',
        async answer(input) {
            modes.add(input.mode);
            const slow = input.question === 'Question from first session';
            if (slow) late = true;
            await wait(slow ? 15000 : 1000, undefined, { signal: input.signal });
            return mock.answer(input);
        }
    };
    try {
        server = await startServer({ host: '127.0.0.1', port: 8080, databasePath, aiProvider,
            jwtSecret: randomBytes(32), heartbeatMs: 2000 });
        server.prependListener('request', req => {
            if (staleSource && !afterMismatch && req.url.startsWith('/api/ai/')) {
                afterMismatch = req.method + ' ' + req.url;
            }
            if (req.method !== 'POST' || req.url !== '/api/ai/questions') return;
            if (!dropped) {
                dropped = true;
                req.socket.destroy();
            } else if (modes.has('explain') && !staleSource && req.headers['x-ai-source'] === 'mock') {
                // Exercise the real 409 path on the next task. Only the mock provider is installed.
                staleSource = true;
                req.headers['x-ai-source'] = 'stale-mock';
            }
        });
        const { stdout } = await promisify(execFile)(adb, ['-s', device, 'shell', 'am', 'instrument', '-w',
            '-e', 'scenario', 'assistant', '-e', 'evidence', capture ? 'yes' : 'no', runner],
        { timeout: 360000, windowsHide: true });
        if (!stdout.includes('PASS Room + UI assistant')) throw new Error(stdout.slice(-1500));
        if (afterMismatch !== 'GET /api/ai/history') throw new Error('Expected history refresh after source change');
        db = new DatabaseSync(databasePath, { readOnly: true });
        if (!late || !dropped || modes.size !== 3 || db.prepare('SELECT count(*) n FROM ai_history').get().n !== 0 ||
                db.prepare('SELECT count(*) n FROM account_users').get().n !== 2) {
            throw new Error('Expected three modes, interrupted HTTP, account switch and no remaining answers');
        }
        if (capture) {
            const dest = path.resolve(__dirname, '..', 'build', 'assistant-evidence');
            fs.mkdirSync(dest, { recursive: true });
            for (const key of ['01-draft', '02-retry', '03-answer', '04-history', '05-confirm',
                '06-landscape', '07-keyboard', '08-source-changed']) {
                const { stdout: image } = await promisify(execFile)(adb, ['-s', device, 'exec-out', 'run-as',
                    'vn.edu.course.studytalk', 'cat', 'files/ai-' + key + '.png'],
                { encoding: 'buffer', maxBuffer: 12000000, windowsHide: true });
                if (image.subarray(1, 4).toString() !== 'PNG') throw new Error('Invalid image');
                fs.writeFileSync(path.join(dest, key + '.png'), image);
            }
        }
        console.log('PASS Room + assistant mock UI: rotation, retry, source confirmation, copy, three modes, history, clear and session switch');
    } finally {
        if (server) await new Promise(resolve => {
            server.close(resolve);
            server.closeAllConnections();
        });
        db?.close();
        for (const suffix of ['', '-wal', '-shm', '-journal']) {
            if (fs.existsSync(databasePath + suffix)) fs.unlinkSync(databasePath + suffix);
        }
        fs.rmdirSync(dir);
    }
}

verify().catch(error => {
    console.error(error.message);
    process.exitCode = 1;
});

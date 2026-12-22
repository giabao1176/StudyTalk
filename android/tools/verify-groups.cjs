// Use two disposable emulators, or one for --preview or --revocation. Requires both APKs.
// Uses the integration server, with its own temporary SQLite file and JWT key.
const { execFile, spawn } = require('node:child_process');
const { randomBytes, randomInt } = require('node:crypto');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');
const { promisify } = require('node:util');
const { setTimeout: wait } = require('node:timers/promises');
const { startServer } = require('../../backend/server');
const { accountApi } = require('../../backend/account/server.cjs');
const install = require('./install-debug-apks.cjs');

const [admin, member, evidence] = process.argv.slice(2);
const preview = member === '--preview';
const capture = evidence === '--evidence';
const sdk = process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk');
const adb = path.join(sdk, 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
const runner = 'vn.edu.course.studytalk.test/vn.edu.course.studytalk.data.groups.GroupRoomTestRunner';

function scenario(device, name, ...options) {
    const args = ['-s', device, 'shell', 'am', 'instrument', '-w', '-e', 'scenario', name,
        '-e', 'evidence', capture ? 'yes' : 'no', ...options, runner];
    const child = spawn(adb, args, { windowsHide: true, timeout: 600000 });
    let output = '';
    child.stdout.on('data', chunk => { output += chunk; });
    const done = new Promise((resolve, reject) => {
        child.on('error', reject);
        child.on('close', () => {
            if (!output.includes('PASS Room + UI ' + name)) {
                reject(new Error(device + ' failed ' + name + '\n' + output.slice(-1500)));
            } else resolve();
        });
    }).then(() => collect(device, name));
    // A second instrumentation runs in parallel. Surface either failure while waiting for its next step.
    let finished = false;
    done.then(() => { finished = true; }, () => { finished = true; });
    done.step = async step => {
        for (let i = 0; i < 900 && !finished && !output.includes('STEP ' + step); i++) await wait(250);
        if (!output.includes('STEP ' + step)) {
            if (finished) await done;
            throw new Error('Missing step ' + step);
        }
        console.log('PASS', device, step);
    };
    return done;
}

async function collect(device, name) {
    if (capture) {
        const names = { preview: ['ui-invalid', 'ui-long-list', 'ui-long-title', 'ui-filter', 'ui-landscape'],
            first: ['00-empty', '00-create'], rename: ['02-rename'], remove: ['07-confirm'],
            invite: ['01-lookup', '02-admin'],
            watch: ['03-invited', '04-renamed', '05-count', '06-offline-member', '07-reconnected', '08-removed'],
            catchup: ['06-online-admin'], offline: ['09-offline'], switch: ['10-isolated'] };
        const folder = path.resolve(__dirname, '..', 'build', 'groups-evidence');
        fs.mkdirSync(folder, { recursive: true });
        for (const key of names[name] || []) {
            const { stdout: png } = await promisify(execFile)(adb, ['-s', device, 'exec-out', 'run-as',
                'vn.edu.course.studytalk', 'cat', 'files/' + key + '.png'],
            { encoding: 'buffer', maxBuffer: 12000000, windowsHide: true });
            if (png.subarray(1, 4).toString() !== 'PNG') throw new Error('Invalid capture ' + key);
            fs.writeFileSync(path.join(folder, key + '.png'), png);
        }
    }
    console.log('PASS', device, name);
}

async function network(device, online) {
    const command = online ? 'disable' : 'enable';
    await promisify(execFile)(adb, ['-s', device, 'shell', 'cmd', 'connectivity', 'airplane-mode', command]);
    for (const radio of ['wifi', 'data']) {
        await promisify(execFile)(adb, ['-s', device, 'shell', 'svc', radio, online ? 'enable' : 'disable']);
    }
}

async function stop(server) {
    if (!server?.listening) return;
    await new Promise(resolve => {
        server.close(resolve);
        server.closeAllConnections();
    });
}

async function verify() {
    if (member === '--revocation' && /^emulator-\d+$/.test(admin)) {
        return require('./revocation.cjs')(name => scenario(admin, name));
    }
    if (!(preview ? [admin] : [admin, member]).every(id => /^emulator-\d+$/.test(id)) || admin === member) {
        throw new Error('Specify two different disposable emulator IDs');
    }
    for (const device of preview ? [admin] : [admin, member]) {
        await install(device);
        await promisify(execFile)(adb, ['-s', device, 'shell', 'pm', 'clear', 'vn.edu.course.studytalk']);
    }
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-groups-'));
    const options = {
        host: '127.0.0.1', port: 8080, databasePath: path.join(dir, 'android.sqlite'),
        jwtSecret: randomBytes(32), heartbeatMs: 2000
    };
    let server;
    let db;
    let disconnected = false;
    try {
        server = await startServer(options);
        db = new DatabaseSync(options.databasePath);
        const health = await fetch('http://127.0.0.1:8080/api/health');
        if (!health.ok || (await health.json()).status !== 'ok') throw new Error('Health check failed');
        if (preview) {
            await scenario(admin, 'preview');
            return;
        }
        await scenario(member, 'second');
        const b = db.prepare("SELECT phone, id FROM account_users WHERE displayName = 'Bình'").get();
        const watch = scenario(member, 'watch');
        await watch.step('waiting');
        await scenario(admin, 'first');
        const a = db.prepare("SELECT id FROM account_users WHERE displayName = 'Nam'").get();
        const count = new Map();
        const { authenticate } = accountApi(db, options.jwtSecret);
        server.on('upgrade', req => {
            const session = authenticate(req.headers.authorization);
            if (session) count.set(session.userId, (count.get(session.userId) || 0) + 1);
        });
        await scenario(admin, 'invite', '-e', 'phone', b.phone);
        if (count.get(a.id) !== 1) throw new Error('Expected one A socket across rotations');
        await watch.step('joined');
        await scenario(admin, 'rename');
        await watch.step('renamed');
        const phone = '0' + String(randomInt(100000000, 1000000000));
        const response = await fetch('http://127.0.0.1:8080/api/account/register', {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ phone, displayName: 'Duy', password: randomBytes(16).toString('hex') })
        });
        if (response.status !== 201) throw new Error('Fixture registration failed');
        await response.body.cancel();
        await scenario(admin, 'extra', '-e', 'phone', phone);
        await watch.step('three');

        disconnected = true;
        await network(member, false);
        await watch.step('offline');
        const before = count.get(b.id) || 0;
        await scenario(admin, 'catchup');
        if ((count.get(b.id) || 0) !== before) throw new Error('B reconnected prematurely');
        await network(member, true);
        disconnected = false;
        await watch.step('recovered');
        if (!(count.get(b.id) > before)) throw new Error('Expected B to reconnect');
        await scenario(admin, 'remove');
        await watch;
        if (db.prepare('SELECT 1 FROM memberships WHERE user_id=?').get(b.id)) throw new Error('B still a member');

        await stop(server);
        await scenario(admin, 'offline');
        await scenario(member, 'gone');

        server = await startServer(options);
        const change = scenario(admin, 'switch');
        await change.step('isolated');
        const result = db.prepare("UPDATE account_sessions SET exp=0 WHERE userId IN " +
            "(SELECT id FROM account_users WHERE displayName='Chi')").run();
        if (result.changes !== 1) throw new Error('Expected one active test session for C');
        await change;
        await scenario(admin, 'expired');
    } finally {
        if (disconnected) await network(member, true);
        await stop(server);
        db?.close();
        for (const suffix of ['', '-wal', '-shm', '-journal']) {
            const file = options.databasePath + suffix;
            if (fs.existsSync(file)) fs.unlinkSync(file);
        }
        fs.rmdirSync(dir);
    }
}

verify().catch(error => {
    console.error(error.message);
    process.exitCode = 1;
});

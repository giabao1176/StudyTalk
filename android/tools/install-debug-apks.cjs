const path = require('node:path');
const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const run = promisify(execFile);
const root = path.resolve(__dirname, '..');
const app = path.join(root, 'app', 'build', 'outputs', 'apk', 'debug', 'app-debug.apk');
const test = path.join(root, 'app', 'build', 'outputs', 'apk', 'androidTest', 'debug', 'app-debug-androidTest.apk');
const adb = path.join(process.env.ANDROID_HOME || path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk'),
    'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');

module.exports = async function installDebugApks(device) {
    for (const apk of [app, test]) {
        try {
            await run(adb, ['-s', device, 'install', '-r', apk], { timeout: 120000, windowsHide: true });
        } catch (error) {
            throw new Error('APK install failed on ' + device + ': ' + (error.stderr || error.stdout || error.message));
        }
    }
};

const { mkdtempSync, rmSync, rmdirSync } = require('node:fs');
const { tmpdir } = require('node:os');
const path = require('node:path');

// Each test owns one new directory and cleans up only its own SQLite file.
function tempDatabasePath(t) {
    const directory = mkdtempSync(path.join(tmpdir(), 'studytalk-test-'));
    const filename = path.join(directory, 'test.sqlite');
    t.after(() => {
        rmSync(filename, { force: true });
        rmdirSync(directory);
    });
    return filename;
}

module.exports = { tempDatabasePath };

const { mkdtempSync, readdirSync, rmSync, rmdirSync } = require('node:fs');
const { tmpdir } = require('node:os');
const path = require('node:path');

// Each test owns one new directory and cleans up only its own SQLite file and migration backups.
function tempDatabasePath(t) {
    const directory = mkdtempSync(path.join(tmpdir(), 'studytalk-test-'));
    const filename = path.join(directory, 'test.sqlite');
    t.after(() => {
        rmSync(filename, { force: true });
        for (const name of readdirSync(directory)) {
            if (/^test\.sqlite\.before-(groups|ai|contacts|feed|feed-attachments|chat-attachments|read-receipts)-[0-9a-f-]+\.sqlite$/.test(name)) {
                rmSync(path.join(directory, name));
            }
        }
        rmdirSync(directory);
    });
    return filename;
}

module.exports = { tempDatabasePath };

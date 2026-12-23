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
            if (/^test\.sqlite\.before-(groups|ai|contacts|feed|feed-attachments|chat-attachments|read-receipts|profiles)-[0-9a-f-]+\.sqlite$/.test(name)) {
                rmSync(path.join(directory, name));
            }
        }
        const media = filename + '.media';
        if (require('node:fs').existsSync(media)) {
            for (const file of readdirSync(media)) {
                if (/^[0-9a-f-]{36}(-thumb)?\.jpg$/.test(file)) rmSync(path.join(media, file));
            }
            rmdirSync(media);
        }
        rmdirSync(directory);
    });
    return filename;
}

module.exports = { tempDatabasePath };

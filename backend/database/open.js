const { mkdirSync, readFileSync } = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');
const { migrateToV2, checkV2Guards } = require('./migrate-v2');

function checkTables(db) {
    // Prepare only, so a partial database fails before the HTTP server starts.
    db.prepare('SELECT id, display_name FROM users');
    db.prepare('SELECT id, type, name FROM conversations');
    db.prepare('SELECT conversation_id, user_id, role FROM memberships');
    db.prepare('SELECT id, conversation_id, sender_id, client_message_id, type, body, created_at FROM messages');
    db.prepare('SELECT id, message_id, storage_key, mime_type, size_bytes FROM attachments');
}

function openDatabase(databasePath) {
    mkdirSync(path.dirname(databasePath), { recursive: true });
    const db = new DatabaseSync(databasePath);
    try {
        db.exec('PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000; BEGIN IMMEDIATE');
        const { user_version: version } = db.prepare('PRAGMA user_version').get();
        if (version < 0 || version > 2) {
            throw new Error('Unsupported StudyTalk database schema version: ' + version);
        }
        if (version === 0) {
            if (db.prepare("SELECT 1 FROM sqlite_schema WHERE name NOT GLOB 'sqlite_*' LIMIT 1").get()) {
                throw new Error('Refusing to initialize a non-empty unversioned database. Check DATABASE_PATH.');
            }
            db.exec(readFileSync(path.join(__dirname, 'schema.sql'), 'utf8'));
        }
        checkTables(db);
        if (version < 2) {
            migrateToV2(db);
            db.exec('PRAGMA user_version = 2');
        }
        checkV2Guards(db);
        db.exec('COMMIT');
        return db;
    } catch (error) {
        // Closing rolls back the uncommitted migration and releases the file.
        db.close();
        throw error;
    }
}

module.exports = { openDatabase };

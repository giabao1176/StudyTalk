const { mkdirSync, readFileSync } = require('node:fs');
const path = require('node:path');
const { randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { accountApi } = require('../account/server.cjs');

function checkTables(db) {
    db.prepare('SELECT id, phone, displayName, salt, digest FROM account_users');
    db.prepare('SELECT jti, userId, exp FROM account_sessions');
    db.prepare('SELECT id, type, name FROM conversations');
    db.prepare('SELECT conversation_id, user_id, role FROM memberships');
    db.prepare('SELECT creator_id, request_id, payload_hash, conversation_id FROM group_creations');
    db.prepare('SELECT id, conversation_id, sender_id, client_message_id, type, body, created_at FROM messages');
    db.prepare('SELECT id, message_id, storage_key, mime_type, size_bytes FROM attachments');
    for (const [table, column] of [['memberships', 'user_id'], ['messages', 'sender_id']]) {
        const keys = db.prepare(`PRAGMA foreign_key_list(${table})`).all();
        if (!keys.some(key => key.from === column && key.table === 'account_users' && key.to === 'id')) {
            throw new Error('Incorrect Account foreign key in ' + table);
        }
    }
}

function openDatabase(databasePath, jwtSecret) {
    mkdirSync(path.dirname(databasePath), { recursive: true });
    const db = new DatabaseSync(databasePath);
    try {
        db.exec('PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000');
        // Hai uses unversioned CREATE TABLE IF NOT EXISTS. Never adopt a 3.2 demo file.
        const tables = db.prepare("SELECT name FROM sqlite_schema WHERE type = 'table' AND name NOT GLOB 'sqlite_*'")
            .all().map(row => row.name);
        const empty = tables.length === 0;
        if (db.prepare('PRAGMA user_version').get().user_version !== 0 || tables.includes('users') ||
                (!empty && (!tables.includes('account_users') || !tables.includes('account_sessions')))) {
            throw new Error('Expected an Account database or an empty file. Check DATABASE_PATH.');
        }

        const accountOnly = tables.length === 2;
        if (accountOnly) {
            // VACUUM INTO includes committed WAL data, and never overwrites a previous backup.
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-groups-' + randomUUID() + '.sqlite');
        } else if (!empty && !tables.includes('ai_history')) {
            checkTables(db);
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-ai-' + randomUUID() + '.sqlite');
        }
        db.exec('BEGIN IMMEDIATE');
        const account = accountApi(db, jwtSecret);
        if (empty || accountOnly) {
            db.exec(readFileSync(path.join(__dirname, 'schema.sql'), 'utf8'));
            if (db.prepare('PRAGMA foreign_key_check').get()) throw new Error('Invalid existing references');
        }
        checkTables(db);
        if (!tables.includes('ai_history')) {
            db.exec(readFileSync(path.join(__dirname, 'assistant.sql'), 'utf8'));
        }
        db.prepare('SELECT id, user_id, request_id, mode, question, answer, source, created_at FROM ai_history');
        const keys = db.prepare('PRAGMA foreign_key_list(ai_history)').all();
        if (!keys.some(key => key.from === 'user_id' && key.table === 'account_users' && key.to === 'id')) {
            throw new Error('Invalid AI history reference');
        }
        db.exec('COMMIT');
        return { db, account };
    } catch (error) {
        db.close(); // Rolls back unfinished DDL without modifying existing accounts or sessions.
        throw error;
    }
}

module.exports = { openDatabase };

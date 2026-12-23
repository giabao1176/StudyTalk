const { mkdirSync, readFileSync } = require('node:fs');
const path = require('node:path');
const { randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { accountApi } = require('../account/server.cjs');

function verifyForeignKey(db, table, column, refTable, refColumn = 'id') {
    const keys = db.prepare(`PRAGMA foreign_key_list(${table})`).all();
    if (!keys.some(key => key.from === column && key.table === refTable && key.to === refColumn)) {
        throw new Error(`Incorrect foreign key ${table}.${column}`);
    }
}

function checkTables(db) {
    db.prepare('SELECT id, phone, displayName, salt, digest FROM account_users');
    db.prepare('SELECT jti, userId, exp FROM account_sessions');
    db.prepare('SELECT id, type, name FROM conversations');
    db.prepare('SELECT conversation_id, user_id, role FROM memberships');
    db.prepare('SELECT creator_id, request_id, payload_hash, conversation_id FROM group_creations');
    db.prepare('SELECT id, conversation_id, sender_id, client_message_id, type, body, created_at FROM messages');
    db.prepare('SELECT id, message_id, storage_key, mime_type, size_bytes FROM attachments');
    verifyForeignKey(db, 'memberships', 'user_id', 'account_users');
    verifyForeignKey(db, 'messages', 'sender_id', 'account_users');
}

function checkAiTable(db) {
    db.prepare('SELECT id, user_id, request_id, mode, question, answer, source, created_at FROM ai_history');
    verifyForeignKey(db, 'ai_history', 'user_id', 'account_users');
}

function checkContactsTables(db) {
    db.prepare('SELECT owner_id, contact_user_id, created_at FROM contacts');
    db.prepare('SELECT user_low_id, user_high_id, conversation_id, created_at FROM direct_conversations');
    verifyForeignKey(db, 'contacts', 'owner_id', 'account_users');
    verifyForeignKey(db, 'contacts', 'contact_user_id', 'account_users');
    verifyForeignKey(db, 'direct_conversations', 'user_low_id', 'account_users');
    verifyForeignKey(db, 'direct_conversations', 'user_high_id', 'account_users');
    verifyForeignKey(db, 'direct_conversations', 'conversation_id', 'conversations');
}

function checkFeedTables(db) {
    db.prepare('SELECT id, author_id, kind, body, created_at FROM feed_posts');
    db.prepare('SELECT id, post_id, author_id, body, created_at FROM feed_replies');
    verifyForeignKey(db, 'feed_posts', 'author_id', 'account_users');
    verifyForeignKey(db, 'feed_replies', 'author_id', 'account_users');
    verifyForeignKey(db, 'feed_replies', 'post_id', 'feed_posts');
}

function checkFeedAttachments(db) {
    db.prepare('SELECT post_id, filename, mime_type, content, size_bytes FROM feed_attachments');
    verifyForeignKey(db, 'feed_attachments', 'post_id', 'feed_posts');
}

function checkChatAttachments(db) {
    db.prepare('SELECT attachment_id, filename, content FROM chat_attachment_content');
    verifyForeignKey(db, 'chat_attachment_content', 'attachment_id', 'attachments');
}

function checkReadReceipts(db) {
    db.prepare('SELECT conversation_id, user_id, message_id FROM chat_read_receipts');
    const keys = db.prepare('PRAGMA foreign_key_list(chat_read_receipts)').all();
    const conversation = keys.find(k => k.from === 'conversation_id' && k.table === 'memberships'
        && k.to === 'conversation_id' && k.on_delete === 'CASCADE');
    const member = keys.find(k => k.from === 'user_id' && k.table === 'memberships'
        && k.to === 'user_id' && k.on_delete === 'CASCADE');
    if (!conversation || !member || conversation.id !== member.id) throw new Error('Invalid read receipt membership key');
    verifyForeignKey(db, 'chat_read_receipts', 'message_id', 'messages');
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
                (!empty && (!tables.includes('account_users') || !tables.includes('account_sessions'))) ||
                (tables.includes('feed_attachments') && !tables.includes('feed_posts'))) {
            throw new Error('Expected an Account database or an empty file. Check DATABASE_PATH.');
        }

        const accountOnly = tables.length === 2;
        const needsAi = !empty && !accountOnly && !tables.includes('ai_history');
        const needsContacts = !empty && !accountOnly &&
            !tables.includes('contacts') && !tables.includes('direct_conversations');
        const needsFeed = !empty && !accountOnly &&
            !tables.includes('feed_posts') && !tables.includes('feed_replies');
        const needsFeedAttachments = !empty && !accountOnly && !tables.includes('feed_attachments');
        const needsChatAttachments = !empty && !accountOnly && !tables.includes('chat_attachment_content');
        const needsReadReceipts = !empty && !accountOnly && !tables.includes('chat_read_receipts');

        if (accountOnly) {
            // VACUUM INTO includes committed WAL data, and never overwrites a previous backup.
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-groups-' + randomUUID() + '.sqlite');
        } else if (needsAi) {
            checkTables(db);
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-ai-' + randomUUID() + '.sqlite');
        } else if (needsContacts) {
            checkTables(db);
            checkAiTable(db);
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-contacts-' + randomUUID() + '.sqlite');
        } else if (needsFeed) {
            checkTables(db);
            checkAiTable(db);
            checkContactsTables(db);
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-feed-' + randomUUID() + '.sqlite');
        } else if (needsFeedAttachments) {
            checkTables(db);
            checkAiTable(db);
            checkContactsTables(db);
            checkFeedTables(db);
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-feed-attachments-' + randomUUID() + '.sqlite');
        } else if (needsChatAttachments) {
            checkTables(db);
            checkAiTable(db);
            checkContactsTables(db);
            checkFeedTables(db);
            checkFeedAttachments(db);
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-chat-attachments-' + randomUUID() + '.sqlite');
        } else if (needsReadReceipts) {
            checkTables(db);
            checkAiTable(db);
            checkContactsTables(db);
            checkFeedTables(db);
            checkFeedAttachments(db);
            checkChatAttachments(db);
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-read-receipts-' + randomUUID() + '.sqlite');
        }

        const needProfiles = !tables.includes('profiles');
        if (needProfiles && !empty && !accountOnly && !needsAi && !needsContacts && !needsFeed
                && !needsFeedAttachments && !needsChatAttachments && !needsReadReceipts) {
            checkChatAttachments(db);
            db.prepare('VACUUM INTO ?').run(databasePath + '.before-profiles-' + randomUUID() + '.sqlite');
        }
        db.exec('BEGIN IMMEDIATE');
        const account = accountApi(db, jwtSecret);
        if (empty || accountOnly) {
            db.exec(readFileSync(path.join(__dirname, 'schema.sql'), 'utf8'));
            if (db.prepare('PRAGMA foreign_key_check').get()) throw new Error('Invalid existing references');
        }
        checkTables(db);
        if (empty || accountOnly || needsAi) {
            db.exec(readFileSync(path.join(__dirname, 'assistant.sql'), 'utf8'));
        }
        checkAiTable(db);
        if (empty || accountOnly || needsContacts) {
            db.exec(readFileSync(path.join(__dirname, 'contacts.sql'), 'utf8'));
        }
        checkContactsTables(db);
        if (empty || accountOnly || needsFeed) {
            db.exec(readFileSync(path.join(__dirname, 'feed.sql'), 'utf8'));
        }
        checkFeedTables(db);
        if (empty || accountOnly || needsFeedAttachments) {
            db.exec(readFileSync(path.join(__dirname, 'feed-attachments.sql'), 'utf8'));
        }
        checkFeedAttachments(db);
        if (empty || accountOnly || needsChatAttachments) {
            db.exec(readFileSync(path.join(__dirname, 'chat-attachments.sql'), 'utf8'));
        }
        checkChatAttachments(db);
        if (empty || accountOnly || needsReadReceipts) {
            db.exec(readFileSync(path.join(__dirname, 'read-receipts.sql'), 'utf8'));
        }
        checkReadReceipts(db);
        if (needProfiles) db.exec(readFileSync(path.join(__dirname, 'profiles.sql'), 'utf8'));
        db.prepare('SELECT user_id, username, bio, status_text, school, major, class_name, birth_date, show_bio, show_study, show_birth, avatar, cover, updated_at FROM profiles');
        verifyForeignKey(db, 'profiles', 'user_id', 'account_users');
        db.exec('COMMIT');
        return { db, account };
    } catch (error) {
        db.close(); // Rolls back unfinished DDL without modifying existing accounts or sessions.
        throw error;
    }
}

module.exports = { openDatabase };

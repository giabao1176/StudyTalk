const { randomUUID } = require('node:crypto');

class ChatError extends Error {
    constructor(status, code) {
        super(code);
        this.status = status;
        this.code = code;
    }
}

function page(items, limit) {
    const more = items.length > limit;
    if (more) items.pop();
    return { items, nextCursor: more ? items.at(-1).id : null };
}

function messageService(db, publish) {
    const rooms = `SELECT c.id, c.type,
        CASE WHEN c.type='DIRECT' THEN (SELECT peer.user_id FROM memberships peer
            WHERE peer.conversation_id=c.id AND peer.user_id<>me.user_id LIMIT 1) END AS peerUserId,
        CASE WHEN c.type = 'GROUP' THEN c.name ELSE
        (SELECT u.displayName FROM memberships peer JOIN account_users u ON u.id = peer.user_id
         WHERE peer.conversation_id = c.id AND peer.user_id <> me.user_id LIMIT 1) END AS name
        FROM memberships me JOIN conversations c ON me.conversation_id = c.id WHERE me.user_id = ?`;
    // Keep the UUID cursor stable while exposing the latest visible message to old and new clients.
    const list = db.prepare(rooms.replace(' FROM memberships me JOIN conversations c', `,
        (SELECT CASE WHEN m.type = 'TEXT' THEN m.body ELSE '📎 ' || m.body END
         FROM messages m WHERE m.conversation_id = c.id AND (m.type = 'TEXT' OR
          (m.type IN ('IMAGE','FILE') AND EXISTS (SELECT 1 FROM attachments a JOIN chat_attachment_content f
           ON f.attachment_id = a.id WHERE a.message_id = m.id)))
         ORDER BY m.created_at DESC, m.id DESC LIMIT 1) AS lastMessage,
        (SELECT m.created_at FROM messages m WHERE m.conversation_id = c.id AND (m.type = 'TEXT' OR
          (m.type IN ('IMAGE','FILE') AND EXISTS (SELECT 1 FROM attachments a JOIN chat_attachment_content f
           ON f.attachment_id = a.id WHERE a.message_id = m.id)))
         ORDER BY m.created_at DESC, m.id DESC LIMIT 1) AS lastMessageAt,
        (SELECT count(*) FROM messages m
         LEFT JOIN chat_read_receipts receipt ON receipt.conversation_id = c.id AND receipt.user_id = me.user_id
         LEFT JOIN messages seen ON seen.id = receipt.message_id
         WHERE m.conversation_id = c.id AND m.sender_id <> me.user_id
          AND (m.type = 'TEXT' OR (m.type IN ('IMAGE','FILE') AND EXISTS
            (SELECT 1 FROM attachments a JOIN chat_attachment_content f ON f.attachment_id = a.id WHERE a.message_id = m.id)))
          AND (seen.id IS NULL OR (m.created_at,m.id) > (seen.created_at,seen.id))) AS unreadCount
        FROM memberships me JOIN conversations c`) + ' AND c.id > ? ORDER BY c.id LIMIT ?');
    const find = db.prepare(rooms + ' AND c.id = ?');
    const select = `SELECT m.id, m.sender_id AS senderId, u.displayName AS senderName,
        m.client_message_id AS clientMessageId, m.body, m.created_at AS createdAt, m.type
        FROM messages m JOIN account_users u ON u.id = m.sender_id WHERE m.conversation_id = ?`;
    const history = db.prepare(select + ` AND (m.created_at, m.id) < (?, ?)
        AND m.type = 'TEXT' ORDER BY m.created_at DESC, m.id DESC LIMIT ?`);
    const historyFiles = db.prepare(select + ` AND (m.created_at, m.id) < (?, ?)
        AND (m.type = 'TEXT' OR EXISTS (SELECT 1 FROM attachments a JOIN chat_attachment_content f
            ON f.attachment_id = a.id WHERE a.message_id = m.id))
        ORDER BY m.created_at DESC, m.id DESC LIMIT ?`);
    const attachment = db.prepare(`SELECT a.id, a.mime_type AS mime, a.size_bytes AS size, f.filename
        FROM attachments a JOIN chat_attachment_content f ON f.attachment_id = a.id WHERE a.message_id = ?`);
    const attachmentContent = db.prepare(`SELECT a.mime_type AS mime, f.filename, f.content
        FROM attachments a JOIN chat_attachment_content f ON f.attachment_id = a.id WHERE a.message_id = ?`);
    const cursor = db.prepare('SELECT created_at FROM messages WHERE conversation_id = ? AND id = ?');
    const latest = db.prepare('SELECT max(created_at) AS time FROM messages WHERE conversation_id = ?');
    const previous = db.prepare(select + ' AND m.sender_id = ? AND m.client_message_id = ?');
    const insert = db.prepare(`INSERT INTO messages
        (id, conversation_id, sender_id, client_message_id, type, body, created_at)
        VALUES (?, ?, ?, ?, 'TEXT', ?, ?)`);

    function room(actor, id) {
        const result = find.get(actor, id);
        if (!result) throw new ChatError(404, 'NOT_FOUND');
        return result;
    }

    function transaction(begin, work) {
        db.exec(begin);
        try {
            const result = work();
            db.exec('COMMIT');
            return result;
        } catch (error) {
            if (db.isTransaction !== false) db.exec('ROLLBACK');
            throw error;
        }
    }

    function read(actor, id, before, limit, includeFiles = false) {
        return transaction('BEGIN', () => {
            const conversation = room(actor, id);
            const time = before ? cursor.get(id, before)?.created_at : '9999-12-31T23:59:59.999Z';
            if (!time) throw new ChatError(400, 'INVALID_CURSOR');
            const rows = (includeFiles ? historyFiles : history).all(id, time, before || '', limit + 1);
            if (includeFiles) for (const row of rows) if (row.type !== 'TEXT') row.attachment = attachment.get(row.id);
            return { conversation, userId: actor, ...page(rows, limit) };
        });
    }

    function sendFile(actor, id, key, file) {
        const result = transaction('BEGIN IMMEDIATE', () => {
            room(actor, id);
            const old = previous.get(id, actor, key);
            if (old) {
                const content = attachmentContent.get(old.id);
                if (!content || content.filename !== file.filename || content.mime !== file.mime ||
                    !Buffer.from(content.content).equals(file.bytes)) throw new ChatError(409, 'MESSAGE_CONFLICT');
                old.attachment = attachment.get(old.id);
                return { created: false, message: old };
            }
            const last = latest.get(id).time;
            const time = new Date(Math.max(Date.now(), last ? Date.parse(last) + 1 : 0)).toISOString();
            const messageId = randomUUID(), attachmentId = randomUUID();
            const type = file.mime.startsWith('image/') ? 'IMAGE' : 'FILE';
            db.prepare('INSERT INTO messages (id, conversation_id, sender_id, client_message_id, type, body, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)')
                .run(messageId, id, actor, key, type, file.filename, time);
            db.prepare('INSERT INTO attachments (id, message_id, storage_key, mime_type, size_bytes) VALUES (?, ?, ?, ?, ?)')
                .run(attachmentId, messageId, randomUUID(), file.mime, file.bytes.length);
            db.prepare('INSERT INTO chat_attachment_content VALUES (?, ?, ?)').run(attachmentId, file.filename, file.bytes);
            const message = previous.get(id, actor, key);
            message.attachment = attachment.get(messageId);
            return { created: true, message };
        });
        if (result.created) publish('chat.message', id);
        return result;
    }

    function download(actor, id, messageId) {
        room(actor, id);
        if (!db.prepare('SELECT id FROM messages WHERE id = ? AND conversation_id = ?').get(messageId, id))
            throw new ChatError(404, 'NOT_FOUND');
        const file = attachmentContent.get(messageId);
        if (!file) throw new ChatError(404, 'NOT_FOUND');
        return file;
    }

    function markRead(actor, id, messageId) {
        const result = transaction('BEGIN IMMEDIATE', () => {
            room(actor, id);
            const target = db.prepare(`SELECT m.id,m.created_at FROM messages m WHERE m.conversation_id=? AND m.id=?
                AND (m.type='TEXT' OR (m.type IN ('IMAGE','FILE') AND EXISTS
                    (SELECT 1 FROM attachments a JOIN chat_attachment_content f ON f.attachment_id=a.id WHERE a.message_id=m.id)))`).get(id, messageId);
            if (!target) throw new ChatError(400, 'INVALID_MESSAGE');
            const existing = db.prepare(`SELECT m.id,m.created_at FROM chat_read_receipts r
                JOIN messages m ON m.id=r.message_id WHERE r.conversation_id=? AND r.user_id=?`).get(id, actor);
            if (existing && (existing.created_at > target.created_at ||
                    (existing.created_at === target.created_at && existing.id >= target.id))) {
                return { messageId: existing.id, changed: false };
            }
            db.prepare(`INSERT INTO chat_read_receipts(conversation_id,user_id,message_id) VALUES(?,?,?)
                ON CONFLICT(conversation_id,user_id) DO UPDATE SET message_id=excluded.message_id`).run(id, actor, messageId);
            return { messageId, changed: true };
        });
        if (result.changed) publish('chat.read', id);
        return { messageId: result.messageId };
    }

    function send(actor, id, key, body) {
        const result = transaction('BEGIN IMMEDIATE', () => {
            room(actor, id);
            const old = previous.get(id, actor, key);
            if (old) {
                if (old.type !== 'TEXT' || old.body !== body) throw new ChatError(409, 'MESSAGE_CONFLICT');
                return { created: false, message: old };
            }
            // Keep the indexed order stable even for simultaneous sends or a clock adjustment.
            const last = latest.get(id).time;
            const time = new Date(Math.max(Date.now(), last ? Date.parse(last) + 1 : 0));
            insert.run(randomUUID(), id, actor, key, body, time.toISOString());
            return { created: true, message: previous.get(id, actor, key) };
        });
        if (result.created) publish('chat.message', id);
        return result;
    }

    return { read, send, sendFile, download, markRead, list: (actor, after, limit) => page(list.all(actor, after, limit + 1), limit) };
}

module.exports = { messageService, ChatError };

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
    const rooms = `SELECT c.id, c.type, CASE WHEN c.type = 'GROUP' THEN c.name ELSE
        (SELECT u.displayName FROM memberships peer JOIN account_users u ON u.id = peer.user_id
         WHERE peer.conversation_id = c.id AND peer.user_id <> me.user_id LIMIT 1) END AS name
        FROM memberships me JOIN conversations c ON me.conversation_id = c.id WHERE me.user_id = ?`;
    // Keep the UUID cursor stable while exposing the latest text for the client's home list.
    const list = db.prepare(rooms.replace(' FROM memberships me JOIN conversations c', `,
        (SELECT m.body FROM messages m WHERE m.conversation_id = c.id AND m.type = 'TEXT'
         ORDER BY m.created_at DESC, m.id DESC LIMIT 1) AS lastMessage,
        (SELECT m.created_at FROM messages m WHERE m.conversation_id = c.id AND m.type = 'TEXT'
         ORDER BY m.created_at DESC, m.id DESC LIMIT 1) AS lastMessageAt
        FROM memberships me JOIN conversations c`) + ' AND c.id > ? ORDER BY c.id LIMIT ?');
    const find = db.prepare(rooms + ' AND c.id = ?');
    const select = `SELECT m.id, m.sender_id AS senderId, u.displayName AS senderName,
        m.client_message_id AS clientMessageId, m.body, m.created_at AS createdAt, m.type
        FROM messages m JOIN account_users u ON u.id = m.sender_id WHERE m.conversation_id = ?`;
    const history = db.prepare(select + ` AND (m.created_at, m.id) < (?, ?)
        AND m.type = 'TEXT' ORDER BY m.created_at DESC, m.id DESC LIMIT ?`);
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

    function read(actor, id, before, limit) {
        return transaction('BEGIN', () => {
            const conversation = room(actor, id);
            const time = before ? cursor.get(id, before)?.created_at : '9999-12-31T23:59:59.999Z';
            if (!time) throw new ChatError(400, 'INVALID_CURSOR');
            const rows = history.all(id, time, before || '', limit + 1);
            return { conversation, userId: actor, ...page(rows, limit) };
        });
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

    return { read, send, list: (actor, after, limit) => page(list.all(actor, after, limit + 1), limit) };
}

module.exports = { messageService, ChatError };

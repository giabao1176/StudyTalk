const { randomUUID } = require('node:crypto');

const LOOKUP_LIMIT = 10;
const LOOKUP_WINDOW_MS = 60000;

class ContactsError extends Error {
    constructor(status, code) {
        super(code);
        this.status = status;
        this.code = code;
    }
}

function page(rows, limit, key) {
    const more = rows.length > limit;
    if (more) rows.pop();
    return { items: rows, nextCursor: more ? rows.at(-1)[key] : null };
}

function createContactsService(db) {
    const findUser = db.prepare('SELECT id FROM account_users WHERE id = ?');
    const lookupByPhone = db.prepare(`SELECT u.id AS userId, u.displayName, u.phone,
        EXISTS (SELECT 1 FROM contacts c WHERE c.owner_id = ? AND c.contact_user_id = u.id) AS isContact
        FROM account_users u WHERE u.phone = ? AND u.id <> ?`);
    const findContact = db.prepare(`SELECT c.contact_user_id AS userId, u.displayName, u.phone, c.created_at AS createdAt
        FROM contacts c JOIN account_users u ON u.id = c.contact_user_id
        WHERE c.owner_id = ? AND c.contact_user_id = ?`);
    const listContactsStmt = db.prepare(`SELECT c.contact_user_id AS userId, u.displayName, u.phone, c.created_at AS createdAt
        FROM contacts c JOIN account_users u ON u.id = c.contact_user_id
        WHERE c.owner_id = ? AND c.contact_user_id > ?
        ORDER BY c.contact_user_id LIMIT ?`);
    const insertContact = db.prepare('INSERT INTO contacts (owner_id, contact_user_id, created_at) VALUES (?, ?, ?)');
    const deleteContact = db.prepare('DELETE FROM contacts WHERE owner_id = ? AND contact_user_id = ?');

    const findExistingDirect = db.prepare(`SELECT conversation_id AS id FROM direct_conversations
        WHERE user_low_id = ? AND user_high_id = ?`);
    const findDirectById = db.prepare(`SELECT d.conversation_id AS id, 'DIRECT' AS type,
        u.id AS peerUserId, u.displayName AS peerDisplayName, u.phone AS peerPhone, d.created_at AS createdAt
        FROM direct_conversations d
        JOIN conversations c ON c.id = d.conversation_id
        JOIN memberships m ON m.conversation_id = d.conversation_id AND m.user_id = ?
        JOIN account_users u ON u.id = CASE WHEN d.user_low_id = ? THEN d.user_high_id ELSE d.user_low_id END
        WHERE d.conversation_id = ? AND c.type = 'DIRECT'`);
    const listDirectStmt = db.prepare(`SELECT id, type, peerUserId, peerDisplayName, peerPhone, createdAt FROM (
        SELECT d.conversation_id AS id, 'DIRECT' AS type,
            u.id AS peerUserId, u.displayName AS peerDisplayName, u.phone AS peerPhone, d.created_at AS createdAt
        FROM direct_conversations d
        JOIN conversations c ON c.id = d.conversation_id
        JOIN memberships m ON m.conversation_id = d.conversation_id AND m.user_id = ?
        JOIN account_users u ON u.id = d.user_high_id
        WHERE d.user_low_id = ? AND c.type = 'DIRECT' AND d.conversation_id > ?
        UNION ALL
        SELECT d.conversation_id AS id, 'DIRECT' AS type,
            u.id AS peerUserId, u.displayName AS peerDisplayName, u.phone AS peerPhone, d.created_at AS createdAt
        FROM direct_conversations d
        JOIN conversations c ON c.id = d.conversation_id
        JOIN memberships m ON m.conversation_id = d.conversation_id AND m.user_id = ?
        JOIN account_users u ON u.id = d.user_low_id
        WHERE d.user_high_id = ? AND c.type = 'DIRECT' AND d.conversation_id > ?
    ) ORDER BY id LIMIT ?`);
    const insertConversation = db.prepare("INSERT INTO conversations (id, type, name) VALUES (?, 'DIRECT', NULL)");
    const insertMembership = db.prepare("INSERT INTO memberships (conversation_id, user_id, role) VALUES (?, ?, 'MEMBER')");
    const insertDirect = db.prepare(`INSERT INTO direct_conversations
        (user_low_id, user_high_id, conversation_id, created_at) VALUES (?, ?, ?, ?)`);

    const lookupTimes = new Map();

    function transaction(work, begin = 'BEGIN IMMEDIATE') {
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

    function lookup(actor, phone) {
        return transaction(() => {
            const now = Date.now();
            const cutoff = now - LOOKUP_WINDOW_MS;
            for (const [key, times] of lookupTimes) {
                if (times.at(-1) <= cutoff) lookupTimes.delete(key);
            }
            const recent = (lookupTimes.get(actor) || []).filter(time => time > cutoff);
            if (recent.length >= LOOKUP_LIMIT) {
                const error = new ContactsError(429, 'LOOKUP_LIMIT');
                error.retryAfter = Math.ceil((recent[0] - cutoff) / 1000);
                throw error;
            }
            recent.push(now);
            lookupTimes.set(actor, recent);
            const match = lookupByPhone.get(actor, phone, actor);
            return {
                candidate: match ? {
                    userId: match.userId,
                    displayName: match.displayName,
                    phone: match.phone,
                    isContact: Boolean(match.isContact)
                } : null
            };
        }, 'BEGIN');
    }

    function listContacts(actor, { cursor, limit }) {
        return page(listContactsStmt.all(actor, cursor, limit + 1), limit, 'userId');
    }

    function addContact(actor, targetUserId) {
        if (targetUserId === actor) throw new ContactsError(400, 'INVALID_INPUT');
        return transaction(() => {
            if (!findUser.get(targetUserId)) throw new ContactsError(404, 'NOT_FOUND');
            const existing = findContact.get(actor, targetUserId);
            if (existing) return { created: false, contact: existing };
            insertContact.run(actor, targetUserId, Date.now());
            return { created: true, contact: findContact.get(actor, targetUserId) };
        });
    }

    function removeContact(actor, targetUserId) {
        transaction(() => {
            deleteContact.run(actor, targetUserId);
        });
    }

    function listDirect(actor, { cursor, limit }) {
        return page(listDirectStmt.all(actor, actor, cursor, actor, actor, cursor, limit + 1), limit, 'id');
    }

    function openDirect(actor, peerUserId) {
        if (peerUserId === actor) throw new ContactsError(400, 'INVALID_INPUT');
        return transaction(() => {
            if (!findUser.get(peerUserId)) throw new ContactsError(404, 'NOT_FOUND');
            const [low, high] = actor < peerUserId ? [actor, peerUserId] : [peerUserId, actor];
            const existing = findExistingDirect.get(low, high);
            if (existing) {
                return { created: false, conversation: findDirectById.get(actor, actor, existing.id) };
            }
            const id = randomUUID();
            insertConversation.run(id);
            insertMembership.run(id, actor);
            insertMembership.run(id, peerUserId);
            insertDirect.run(low, high, id, Date.now());
            return { created: true, conversation: findDirectById.get(actor, actor, id) };
        });
    }

    return { lookup, listContacts, addContact, removeContact, listDirect, openDirect };
}

module.exports = { createContactsService, ContactsError };

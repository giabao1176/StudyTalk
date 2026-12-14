const { randomUUID, createHash } = require('node:crypto');

const MAX_MEMBERS = 100;
const LOOKUP_LIMIT = 10;
const LOOKUP_WINDOW_MS = 60000;

class GroupError extends Error {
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

function createGroupService(db, publish = () => {}) {
    // Restrict the initial lookup to the caller's own group memberships.
    const summary = `SELECT c.id, c.type, c.name, mine.role AS myRole,
        (SELECT count(*) FROM memberships m WHERE m.conversation_id = c.id) AS memberCount
        FROM memberships mine JOIN conversations c ON c.id = mine.conversation_id
        WHERE mine.user_id = ? AND c.type = 'GROUP'`;
    const findGroup = db.prepare(summary + ' AND c.id = ?');
    const findGroups = db.prepare(summary + ' AND c.id > ? ORDER BY c.id LIMIT ?');
    const findMembers = db.prepare(`SELECT m.user_id AS userId, u.displayName, m.role
        FROM memberships m JOIN account_users u ON u.id = m.user_id
        WHERE m.conversation_id = ? AND m.user_id > ? ORDER BY m.user_id LIMIT ?`);
    const findUser = db.prepare('SELECT 1 FROM account_users WHERE id = ?');
    const findCandidate = db.prepare(`SELECT u.id AS userId, u.displayName
        FROM account_users u WHERE u.phone = ?
        AND NOT EXISTS (SELECT 1 FROM memberships m
            WHERE m.conversation_id = ? AND m.user_id = u.id)`);
    const lookupTimes = new Map();
    const findMember = db.prepare('SELECT role FROM memberships WHERE conversation_id = ? AND user_id = ?');
    const insertGroup = db.prepare("INSERT INTO conversations (id, type, name) VALUES (?, 'GROUP', ?)");
    const insertMember = db.prepare('INSERT INTO memberships (conversation_id, user_id, role) VALUES (?, ?, ?)');
    const renameGroup = db.prepare("UPDATE conversations SET name = ? WHERE id = ? AND type = 'GROUP'");
    const deleteMember = db.prepare(`DELETE FROM memberships
        WHERE conversation_id = ? AND user_id = ? AND role = 'MEMBER'`);
    const findRequest = db.prepare(`SELECT payload_hash, conversation_id FROM group_creations
        WHERE creator_id = ? AND request_id = ?`);
    const saveRequest = db.prepare(`INSERT INTO group_creations
        (creator_id, request_id, payload_hash, conversation_id) VALUES (?, ?, ?, ?)`);

    // All operations run synchronously on the same DatabaseSync connection.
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

    function get(actor, id, requireAdmin = false) {
        const group = findGroup.get(actor, id);
        if (!group) throw new GroupError(404, 'NOT_FOUND');
        if (requireAdmin && group.myRole !== 'ADMIN') throw new GroupError(403, 'FORBIDDEN');
        return group;
    }

    function addNewMember(id, userId) {
        if (!findUser.get(userId)) throw new GroupError(409, 'MEMBER_UNAVAILABLE');
        insertMember.run(id, userId, 'MEMBER');
    }

    function create(actor, { name, memberIds, requestId }) {
        const hash = requestId && createHash('sha256').update(JSON.stringify([name, memberIds])).digest('hex');
        const result = transaction(() => {
            const existing = requestId && findRequest.get(actor, requestId);
            if (existing) {
                if (existing.payload_hash !== hash) throw new GroupError(409, 'IDEMPOTENCY_CONFLICT');
                return { created: false, group: get(actor, existing.conversation_id) };
            }
            const id = randomUUID();
            insertGroup.run(id, name);
            insertMember.run(id, actor, 'ADMIN');
            for (const member of memberIds) addNewMember(id, member);
            if (requestId) saveRequest.run(actor, requestId, hash, id);
            return { created: true, group: get(actor, id) };
        });
        if (result.created) publish('group.created', result.group.id);
        return result;
    }

    function list(actor, { cursor, limit }) {
        return page(findGroups.all(actor, cursor, limit + 1), limit, 'id');
    }

    function members(actor, id, { cursor, limit }) {
        return transaction(() => {
            get(actor, id);
            return page(findMembers.all(id, cursor, limit + 1), limit, 'userId');
        }, 'BEGIN');
    }

    function rename(actor, id, name) {
        const changed = transaction(() => {
            if (get(actor, id, true).name === name) return null;
            renameGroup.run(name, id);
            return get(actor, id);
        });
        if (changed) publish('group.renamed', id);
        return changed || get(actor, id);
    }

    function lookup(actor, id, phone) {
        return transaction(() => {
            get(actor, id, true);
            // A single quota across groups and sessions. Store only timestamps keyed by admin UUID.
            const now = Date.now();
            const cutoff = now - LOOKUP_WINDOW_MS;
            for (const [key, times] of lookupTimes) {
                if (times.at(-1) <= cutoff) lookupTimes.delete(key);
            }
            const recent = (lookupTimes.get(actor) || []).filter(time => time > cutoff);
            if (recent.length >= LOOKUP_LIMIT) {
                const error = new GroupError(429, 'LOOKUP_LIMIT');
                error.retryAfter = Math.ceil((recent[0] - cutoff) / 1000);
                throw error;
            }
            recent.push(now);
            lookupTimes.set(actor, recent);
            // Existing members (including self) and unknown numbers have the same result.
            return { candidate: findCandidate.get(phone, id) ?? null };
        }, 'BEGIN');
    }

    function add(actor, id, target) {
        const added = transaction(() => {
            const group = get(actor, id, true);
            if (findMember.get(id, target)) return;
            if (group.memberCount >= MAX_MEMBERS) throw new GroupError(409, 'GROUP_FULL');
            addNewMember(id, target);
            return true;
        });
        if (added) publish('group.member_added', id);
    }

    function remove(actor, id, target) {
        const removed = transaction(() => {
            get(actor, id, true);
            const member = findMember.get(id, target);
            // Until ownership transfer is supported, protect every ADMIN, including the creator.
            if (member?.role === 'ADMIN') throw new GroupError(409, 'ADMIN_PROTECTED');
            return member && deleteMember.run(id, target).changes;
        });
        if (removed) publish('group.member_removed', id, target);
    }

    return { create, list, get, members, lookup, rename, add, remove };
}

module.exports = { createGroupService, GroupError, MAX_MEMBERS };

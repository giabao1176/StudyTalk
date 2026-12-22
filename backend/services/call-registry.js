const { randomUUID } = require('node:crypto');

// In-memory call membership only. This does not transfer media or signal WebRTC.
class CallError extends Error {
    constructor(code) { super(code); this.code = code; }
}

function createCallRegistry({ isMember, limit = 4, now = Date.now, idleMs = 90000 }) {
    if (typeof isMember !== 'function' || !Number.isInteger(limit) || limit < 2 || idleMs <= 0) {
        throw new TypeError('Invalid call registry configuration');
    }
    const calls = new Map();
    function prune() {
        const cutoff = now() - idleMs;
        for (const [conversationId, call] of calls) {
            for (const [userId, seen] of call.participants) {
                if (seen <= cutoff || !isMember(conversationId, userId)) call.participants.delete(userId);
            }
            if (!call.participants.size) calls.delete(conversationId);
        }
    }
    function authorized(conversationId, userId) {
        if (!isMember(conversationId, userId)) throw new CallError('NOT_FOUND');
    }
    function snapshot(call) {
        return { id: call.id, conversationId: call.conversationId, participantIds: [...call.participants.keys()] };
    }
    return {
        join(conversationId, userId, expectedCallId) {
            prune();
            authorized(conversationId, userId);
            let call = calls.get(conversationId);
            if (expectedCallId && (!call || call.id !== expectedCallId)) throw new CallError('NOT_FOUND');
            for (const other of calls.values()) {
                if (other !== call && other.participants.has(userId)) throw new CallError('USER_BUSY');
            }
            if (!call) {
                call = { id: randomUUID(), conversationId, participants: new Map() };
                calls.set(conversationId, call);
            }
            if (!call.participants.has(userId) && call.participants.size >= limit) throw new CallError('CALL_FULL');
            call.participants.set(userId, now());
            return snapshot(call);
        },
        touch(conversationId, callId, userId) {
            prune();
            authorized(conversationId, userId);
            const call = calls.get(conversationId);
            if (!call || call.id !== callId || !call.participants.has(userId)) throw new CallError('NOT_FOUND');
            call.participants.set(userId, now());
            return snapshot(call);
        },
        leave(conversationId, callId, userId) {
            prune();
            authorized(conversationId, userId);
            const call = calls.get(conversationId);
            if (!call || call.id !== callId || !call.participants.has(userId)) throw new CallError('NOT_FOUND');
            call.participants.delete(userId);
            if (!call.participants.size) calls.delete(conversationId);
            return snapshot(call);
        },
        // Server-side disconnect cleanup also works after membership has been revoked.
        disconnect(conversationId, callId, userId) {
            const call = calls.get(conversationId);
            if (!call || call.id !== callId || !call.participants.has(userId)) return;
            call.participants.delete(userId);
            if (!call.participants.size) calls.delete(conversationId);
        }
    };
}
module.exports = { createCallRegistry, CallError };

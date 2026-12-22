const { WebSocket, WebSocketServer } = require('ws');
const { createCallRegistry, CallError } = require('./call-registry');

const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const limit = 32768;

// Independent from the receive-only /realtime socket. This transports signalling only.
function attachCallSignal(server, db, authenticate, heartbeatMs = 20000, invite = () => {}) {
    const member = db.prepare('SELECT 1 FROM memberships WHERE conversation_id = ? AND user_id = ?');
    const registry = createCallRegistry({ isMember: (conversation, user) => !!member.get(conversation, user) });
    const sockets = new Map();
    const ws = new WebSocketServer({ noServer: true, maxPayload: limit, perMessageDeflate: false });
    let stopping = false;
    const reject = (socket, status) => socket.end(`HTTP/1.1 ${status}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n`);
    const active = d => {
        try {
            const session = authenticate(d.bearer);
            if (session?.userId === d.userId && session.jti === d.jti) return true;
            d.client.close(4401, 'Session ended');
        } catch { d.client.terminate(); }
        return false;
    };
    const send = (d, body) => {
        if (d.client.readyState !== WebSocket.OPEN || !active(d)) return;
        if (d.client.bufferedAmount > limit * 2) return d.client.terminate();
        d.client.send(JSON.stringify(body), error => { if (error) d.client.terminate(); });
    };
    function broadcast(call, body, except) {
        for (const userId of call.participantIds) {
            if (userId === except) continue;
            const peer = sockets.get(userId);
            if (peer && peer.call?.id === call.id && member.get(call.conversationId, userId)) send(peer, body);
        }
    }
    function leave(d) {
        const call = d.call;
        d.call = null;
        if (!call) return;
        registry.disconnect(call.conversationId, call.id, d.userId);
        for (const peer of sockets.values()) {
            if (peer !== d && peer.call?.id === call.id && member.get(call.conversationId, peer.userId))
                send(peer, { type: 'peer.left', userId: d.userId, callId: call.id });
        }
    }
    server.on('upgrade', (req, socket, head) => {
        if (req.url !== '/api/call-signal') return;
        socket.on('error', () => socket.destroy());
        if (stopping) return reject(socket, '503 Service Unavailable');
        let session;
        try { session = authenticate(req.headers.authorization); }
        catch { return reject(socket, '503 Service Unavailable'); }
        if (!session) return reject(socket, '401 Unauthorized');
        if (sockets.has(session.userId)) return reject(socket, '409 Conflict');
        ws.handleUpgrade(req, socket, head, client => {
            const d = { client, userId: session.userId, jti: session.jti, bearer: req.headers.authorization,
                alive: true, call: null, count: 0, rateStart: Date.now() };
            sockets.set(d.userId, d);
            client.on('pong', () => { d.alive = true; });
            client.on('error', () => client.terminate());
            client.on('close', () => {
                try { if (!stopping) leave(d); }
                finally { if (sockets.get(d.userId) === d) sockets.delete(d.userId); }
            });
            client.on('message', (raw, binary) => {
                if (stopping || !active(d)) return;
                if (Date.now() - d.rateStart > 10000) { d.rateStart = Date.now(); d.count = 0; }
                if (++d.count > 100 || binary) return client.close(1008, 'Invalid message');
                let data;
                try { data = JSON.parse(raw.toString()); } catch { return client.close(1008, 'Invalid message'); }
                if (!data || typeof data !== 'object' || Array.isArray(data)) return client.close(1008, 'Invalid message');
                try {
                    if (data.type === 'join' && (Object.keys(data).length === 2 || Object.keys(data).length === 3)
                        && Object.keys(data).every(key => ['type', 'conversationId', 'callId'].includes(key))
                        && uuid.test(data.conversationId || '') && (data.callId === undefined || uuid.test(data.callId))) {
                        if (d.call) throw new CallError('USER_BUSY');
                        const call = registry.join(data.conversationId, d.userId, data.callId);
                        d.call = call;
                        send(d, { type: 'joined', ...call, selfId: d.userId });
                        broadcast(call, { type: 'peer.joined', userId: d.userId, callId: call.id }, d.userId);
                        if (call.participantIds.length === 1) invite(call.conversationId, d.userId, call.id);
                    } else if (data.type === 'leave' && Object.keys(data).length === 1 && d.call) {
                        leave(d); send(d, { type: 'left' });
                    } else if (data.type === 'signal' && Object.keys(data).length === 4 && d.call
                        && uuid.test(data.to || '') && ['offer', 'answer', 'candidate'].includes(data.kind)
                        && typeof data.payload === 'string' && data.payload.length > 0 && data.payload.length <= 24000) {
                        const call = registry.touch(d.call.conversationId, d.call.id, d.userId);
                        const target = sockets.get(data.to);
                        if (!call.participantIds.includes(data.to) || data.to === d.userId || !target || target.call?.id !== call.id
                            || !member.get(call.conversationId, data.to)) throw new CallError('PEER_UNAVAILABLE');
                        send(target, { type: 'signal', from: d.userId, callId: call.id, kind: data.kind, payload: data.payload });
                    } else throw new CallError('INVALID_INPUT');
                } catch (e) {
                    if (e instanceof CallError) send(d, { type: 'error', code: e.code });
                    else client.terminate();
                }
            });
        });
    });
    let timer;
    server.once('listening', () => {
        timer = setInterval(() => {
            for (const d of sockets.values()) {
                if (!d.alive) { d.client.terminate(); continue; }
                if (!active(d)) continue;
                if (d.call) {
                    try { registry.touch(d.call.conversationId, d.call.id, d.userId); }
                    catch { d.client.close(1008, 'Membership ended'); continue; }
                }
                d.alive = false; d.client.ping();
            }
        }, heartbeatMs).unref();
    });
    const close = server.close.bind(server);
    server.close = callback => {
        stopping = true; clearInterval(timer);
        for (const client of ws.clients) client.terminate();
        ws.close();
        return close(callback);
    };
}
module.exports = { attachCallSignal };

const { WebSocket, WebSocketServer } = require('ws');

const HEARTBEAT_MS = 20000;
const MAX_BUFFERED = 64 * 1024;

function attachRealtime(server, db, authenticate, heartbeatMs = HEARTBEAT_MS) {
    const ws = new WebSocketServer({ noServer: true, maxPayload: 1024, perMessageDeflate: false });
    const accounts = new Map();
    const members = db.prepare('SELECT user_id FROM memberships WHERE conversation_id = ?');
    let stopping = false;

    function reject(socket, status) {
        socket.end('HTTP/1.1 ' + status + '\r\nConnection: close\r\nContent-Length: 0\r\n\r\n');
    }

    server.on('upgrade', (req, socket, head) => {
        if (req.url === '/api/call-signal') return;
        socket.on('error', () => socket.destroy());
        if (stopping || req.url !== '/api/realtime') return reject(socket, '404 Not Found');
        const bearer = req.headers.authorization;
        let session;
        try {
            session = authenticate(bearer);
        } catch {
            return reject(socket, '503 Service Unavailable');
        }
        if (!session) return reject(socket, '401 Unauthorized');
        ws.handleUpgrade(req, socket, head, client => {
            const { userId, jti } = session;
            const devices = accounts.get(userId) || new Set();
            const device = { client, bearer, userId, jti, alive: true };
            devices.add(device);
            accounts.set(userId, devices);
            client.on('pong', () => { device.alive = true; });
            client.on('message', () => client.close(1008, 'Receive only'));
            client.on('error', () => client.terminate());
            client.once('close', () => {
                devices.delete(device);
                if (!devices.size) accounts.delete(userId);
            });
        });
    });

    function active({ client, bearer, userId, jti }) {
        if (client.readyState !== WebSocket.OPEN) return false;
        try {
            const current = authenticate(bearer);
            if (current?.userId === userId && current.jti === jti) return true;
            client.close(4401, 'Session ended');
        } catch {
            client.terminate();
        }
        return false;
    }

    function heartbeat() {
        for (const devices of accounts.values()) {
            for (const device of devices) {
                if (!device.alive) device.client.terminate();
                else if (active(device)) {
                    device.alive = false;
                    device.client.ping();
                }
            }
        }
    }

    let timer;
    server.once('listening', () => { timer = setInterval(heartbeat, heartbeatMs).unref(); });
    // HTTP close alone waits indefinitely for upgraded sockets.
    const closeHttp = server.close.bind(server);
    server.close = callback => {
        stopping = true;
        clearInterval(timer);
        for (const client of ws.clients) client.terminate();
        ws.close();
        return closeHttp(callback);
    };

    function notify(userId, type, conversationId, callId) {
        const message = JSON.stringify({ version: 1, type, conversationId, ...(callId ? { callId } : {}) });
        for (const device of accounts.get(userId) || []) {
            if (!active(device)) continue;
            const { client } = device;
            if (client.bufferedAmount > MAX_BUFFERED) client.terminate();
            else client.send(message, error => { if (error) client.terminate(); });
        }
    }

    // Synchronous post-COMMIT read. Never report an already committed write as failed.
    function publish(type, id, removedUser) {
        try {
            const authorized = new Set(members.all(id).map(row => row.user_id));
            for (const userId of authorized) notify(userId, type, id);
            if (removedUser && !authorized.has(removedUser)) {
                notify(removedUser, 'group.invalidated', id);
            }
        } catch {
            // Reconnect forces a REST snapshot even if fan-out was interrupted.
            for (const client of ws.clients) client.terminate();
        }
    }
    // Feed posts are visible to all authenticated accounts; events never contain post content.
    publish.feed = postId => broadcast({ version: 1, type: 'feed.changed', postId });
    publish.profile = (userId, updatedAt) => broadcast({ version: 1, type: 'profile.changed', userId, updatedAt });
    function broadcast(event) {
        try {
            const message = JSON.stringify(event);
            for (const devices of accounts.values()) for (const device of devices) {
                if (!active(device)) continue;
                if (device.client.bufferedAmount > MAX_BUFFERED) device.client.terminate();
                else device.client.send(message, error => { if (error) device.client.terminate(); });
            }
        } catch {
            for (const client of ws.clients) client.terminate();
        }
    };
    // An invitation reveals only a conversation ID to its current members.
    publish.call = function (conversationId, callerId, callId) {
        try {
            for (const row of members.all(conversationId)) {
                if (row.user_id !== callerId) notify(row.user_id, 'call.invite', conversationId, callId);
            }
        } catch {
            for (const client of ws.clients) client.terminate();
        }
    };
    return publish;
}

module.exports = { attachRealtime };

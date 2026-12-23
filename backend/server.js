const express = require('express');
const http = require('node:http');
const { once } = require('node:events');
const { readSettings } = require('./config/settings');
const { openDatabase } = require('./database/open');
const { createHealthCheck } = require('./services/health');
const { healthRouter } = require('./routes/health');
const { randomBytes } = require('node:crypto');
const { messageRouter } = require('./routes/messages');
const { feedRouter } = require('./routes/feed');
const { contactsRouter, directRouter } = require('./routes/contacts');
const { requireUser } = require('./middleware/require-user');
const { groupRouter } = require('./routes/groups');
const { attachRealtime } = require('./services/realtime');
const { attachCallSignal } = require('./services/call-signal');
const { profileRouter } = require('./routes/profiles');
const { assistantRouter } = require('./routes/assistant');

async function startServer({ host, port, databasePath, jwtSecret = randomBytes(32), heartbeatMs,
    aiProvider = null, aiTimeoutMs = 20000, callTurn = null }) {
    const { db, account } = openDatabase(databasePath, jwtSecret);
    try {
        const app = express();
        app.disable('x-powered-by');
        // Account expects the full /api/account/... path and parses its own request body.
        app.use(account.handler);
        app.use('/api', healthRouter(createHealthCheck(db)));
        app.get('/api/calls/ice', requireUser(account.authenticate), (req, res) => {
            res.set('Cache-Control', 'no-store');
            const servers = [{ urls: ['stun:stun.l.google.com:19302'] }];
            if (callTurn) servers.push(callTurn);
            res.json({ iceServers: servers });
        });
        const server = http.createServer(app);
        const publish = attachRealtime(server, db, account.authenticate, heartbeatMs);
        attachCallSignal(server, db, account.authenticate, heartbeatMs, publish.call);
        app.use('/api/profiles', profileRouter(db, account.authenticate, publish.profile, databasePath));
        app.use('/api/contacts', requireUser(account.authenticate), contactsRouter(db, account.authenticate));
        app.use('/api/feed', feedRouter(db, account.authenticate, publish.feed));
        app.use('/api/conversations/direct', requireUser(account.authenticate), directRouter(db, account.authenticate));
        app.use(['/api/chat', '/api/conversations'], requireUser(account.authenticate));
        app.use('/api', messageRouter(db, publish, account.authenticate));
        app.use('/api/conversations', groupRouter(db, account.authenticate, publish));
        app.use('/api/ai', assistantRouter(db, account.authenticate, aiProvider, aiTimeoutMs));
        app.use((req, res) => res.status(404).json({ error: { code: 'NOT_FOUND' } }));
        server.listen(port, host);
        await once(server, 'listening');
        server.once('close', () => db.close());
        return server;
    } catch (error) {
        db.close();
        throw error;
    }
}

if (require.main === module) {
    async function main() {
        const settings = readSettings();
        if (!settings.jwtSecret) {
            if (process.env.NODE_ENV === 'production') throw new Error('JWT_SECRET is required in production');
            console.warn('No JWT_SECRET. Development sessions will expire on restart.');
        }
        const server = await startServer(settings);
        console.log('StudyTalk listening on http://' + settings.host + ':' + settings.port);
        const stop = () => server.close();
        process.once('SIGINT', stop);
        process.once('SIGTERM', stop);
    }
    main().catch(error => {
        console.error('Cannot start StudyTalk:', error.message);
        process.exitCode = 1;
    });
}

module.exports = { startServer };

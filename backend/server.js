const express = require('express');
const http = require('node:http');
const { once } = require('node:events');
const { readSettings } = require('./config/settings');
const { openDatabase } = require('./database/open');
const { createHealthCheck } = require('./services/health');
const { healthRouter } = require('./routes/health');

async function startServer({ host, port, databasePath }) {
    const db = openDatabase(databasePath);
    try {
        const app = express();
        app.disable('x-powered-by');
        app.use('/api', healthRouter(createHealthCheck(db)));
        app.use((req, res) => res.status(404).json({ error: { code: 'NOT_FOUND' } }));
        const server = http.createServer(app);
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

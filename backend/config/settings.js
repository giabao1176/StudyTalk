const path = require('node:path');

const backendRoot = path.resolve(__dirname, '..');

function readSettings(env = process.env) {
    const port = Number(env.PORT ?? 8080);
    if (!Number.isInteger(port) || port < 1 || port > 65535) {
        throw new Error('PORT must be an integer between 1 and 65535');
    }
    return {
        host: env.HOST || '127.0.0.1',
        port,
        databasePath: path.resolve(backendRoot, env.DATABASE_PATH || 'data/studytalk.sqlite')
    };
}

module.exports = { readSettings };

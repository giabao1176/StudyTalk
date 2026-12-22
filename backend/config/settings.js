const path = require('node:path');
const { createAiProvider } = require('../services/ai-provider');

const backendRoot = path.resolve(__dirname, '..');

function readSettings(env = process.env) {
    const port = Number(env.PORT ?? 8080);
    if (!Number.isInteger(port) || port < 1 || port > 65535) {
        throw new Error('PORT must be an integer between 1 and 65535');
    }
    const turnUrl = env.CALL_TURN_URL || '';
    const turnUser = env.CALL_TURN_USERNAME || '';
    const turnPassword = env.CALL_TURN_PASSWORD || '';
    if ((turnUrl || turnUser || turnPassword) && (!/^turns?:[^\s]{1,500}$/i.test(turnUrl)
        || !turnUser || turnUser.length > 256 || !turnPassword || turnPassword.length > 256)) {
        throw new Error('CALL_TURN_URL, CALL_TURN_USERNAME and CALL_TURN_PASSWORD must be configured together');
    }
    return {
        host: env.HOST || '127.0.0.1',
        aiProvider: createAiProvider(env),
        port,
        databasePath: path.resolve(backendRoot, env.DATABASE_PATH || 'account/dev.sqlite'),
        jwtSecret: env.JWT_SECRET,
        callTurn: turnUrl ? { urls: [turnUrl], username: turnUser, credential: turnPassword } : null
    };
}

module.exports = { readSettings };

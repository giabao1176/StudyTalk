// Account supplies an async verifier returning a verified user ID or null for an invalid token.
const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function requireUser(verifyAccessToken) {
    if (typeof verifyAccessToken !== 'function') {
        throw new TypeError('A token verifier is required');
    }
    return async function authenticate(req, res, next) {
        const match = /^Bearer ([^\s]+)$/i.exec(req.get('Authorization') || '');
        let userId;
        try {
            userId = match ? await verifyAccessToken(match[1]) : null;
        } catch {
            // Account returns null for invalid credentials. A verifier failure is not a logout.
            return res.status(503).json({ error: { code: 'AUTH_UNAVAILABLE' } });
        }
        if (typeof userId !== 'string' || !uuidPattern.test(userId)) {
            res.set('WWW-Authenticate', 'Bearer');
            return res.status(401).json({ error: { code: 'UNAUTHENTICATED' } });
        }
        req.auth = { userId: userId.toLowerCase() };
        next();
    };
}

module.exports = { requireUser };

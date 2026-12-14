// The Account module verifies the complete Bearer header, signature, expiry and SQLite session.
function requireUser(authenticate) {
    if (typeof authenticate !== 'function') throw new TypeError('An Account verifier is required');
    return function authenticateRequest(req, res, next) {
        let session;
        try {
            session = authenticate(req.get('Authorization'));
        } catch {
            return res.status(503).json({ error: { code: 'AUTH_UNAVAILABLE' } });
        }
        if (!session || typeof session.userId !== 'string' || !session.userId) {
            res.set('WWW-Authenticate', 'Bearer');
            return res.status(401).json({ error: { code: 'UNAUTHENTICATED' } });
        }
        req.auth = { userId: session.userId };
        next();
    };
}

module.exports = { requireUser };

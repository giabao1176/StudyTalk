const express = require('express');

function healthRouter(checkHealth) {
    const router = express.Router();
    router.get('/health', (req, res) => {
        res.set('Cache-Control', 'no-store');
        try {
            checkHealth();
        } catch {
            return res.status(503).json({ error: { code: 'DATABASE_UNAVAILABLE' } });
        }
        res.json({ status: 'ok' });
    });
    return router;
}

module.exports = { healthRouter };

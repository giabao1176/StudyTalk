function createHealthCheck(db) {
    const readUsers = db.prepare('SELECT id FROM users LIMIT 1');
    return function checkHealth() {
        // An empty table is healthy too. A read failure makes the service unavailable.
        readUsers.get();
    };
}

module.exports = { createHealthCheck };

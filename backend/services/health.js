function createHealthCheck(db) {
    const readUsers = db.prepare('SELECT id FROM account_users LIMIT 1');
    return function checkHealth() {
        // An empty table is healthy too. A read failure makes the service unavailable.
        readUsers.get();
    };
}

module.exports = { createHealthCheck };

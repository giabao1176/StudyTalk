const path = require('node:path');
const { openDatabase } = require('./open');

const demoConversation = '00000000-0000-4000-8000-000000000010';
const demoUsers = [
    ['00000000-0000-4000-8000-000000000001', 'Học viên mẫu A', 'ADMIN'],
    ['00000000-0000-4000-8000-000000000002', 'Học viên mẫu B', 'MEMBER']
];

function seedDemo(db) {
    db.exec('BEGIN IMMEDIATE');
    try {
        db.prepare(`INSERT INTO conversations (id, type, name) VALUES (?, 'GROUP', ?)
                    ON CONFLICT (id) DO NOTHING`).run(demoConversation, 'Nhóm minh họa');
        const addUser = db.prepare(`INSERT INTO users (id, display_name) VALUES (?, ?)
                                    ON CONFLICT (id) DO NOTHING`);
        const addMember = db.prepare(`INSERT INTO memberships (conversation_id, user_id, role)
                                      VALUES (?, ?, ?) ON CONFLICT (conversation_id, user_id) DO NOTHING`);
        for (const [userId, displayName, role] of demoUsers) {
            addUser.run(userId, displayName);
            addMember.run(demoConversation, userId, role);
        }
        db.exec('COMMIT');
    } catch (error) {
        db.exec('ROLLBACK');
        throw error;
    }
}

if (require.main === module) {
    if (process.env.NODE_ENV !== 'development') {
        throw new Error('seed:demo requires NODE_ENV=development');
    }
    // Keep demo data separate even if DATABASE_PATH points to another database.
    const db = openDatabase(path.join(__dirname, '..', 'data', 'demo.sqlite'));
    try {
        seedDemo(db);
        console.log('Demo ready in data/demo.sqlite');
    } finally {
        db.close();
    }
}

module.exports = { seedDemo };

// Creates a new, isolated demo database via the same APIs used by Android.
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { randomBytes, randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { startServer } = require('../server');
const { MockAiProvider } = require('../services/ai-provider');
const { startFetchCompatible } = require('../config/fetch-port');

const users = [
    ['0000000001', 'An Demo'], ['0000000002', 'Binh Demo'],
    ['0000000003', 'Chi Demo'], ['0000000004', 'Dung Demo']
];

async function createDemoDatabase(output, password) {
    if (process.env.NODE_ENV === 'production') throw new Error('Demo data cannot be created in production');
    if (!output || !path.isAbsolute(output)) throw new Error('Use an absolute output path');
    if (typeof password !== 'string' || password.length < 8 || password.length > 128) {
        throw new Error('Set STUDYTALK_DEMO_PASSWORD to a demo-only password (8–128 characters)');
    }
    if (fs.existsSync(output)) throw new Error('Output already exists; choose a new path');
    const tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'studytalk-demo-'));
    const databasePath = path.join(tempDir, 'demo.sqlite');
    let server;
    try {
        server = await startFetchCompatible(() => startServer({ host: '127.0.0.1', port: 0, databasePath,
            jwtSecret: randomBytes(32), aiProvider: new MockAiProvider() }));
        const base = `http://127.0.0.1:${server.address().port}/api`;
        async function call(method, route, expected, token, body) {
            const headers = {};
            if (token) headers.Authorization = `Bearer ${token}`;
            if (body !== undefined) headers['Content-Type'] = 'application/json';
            const response = await fetch(base + route, { method, headers, body: JSON.stringify(body) });
            if (response.status !== expected) throw new Error(`${method} ${route}: HTTP ${response.status}`);
            return expected === 204 ? null : response.json();
        }
        const accounts = [];
        for (const [phone, displayName] of users) {
            accounts.push(await call('POST', '/account/register', 201, null, { phone, displayName, password }));
        }
        const [a, b, c, d] = accounts;
        for (const other of [b, c, d]) {
            await call('POST', '/contacts', 201, a.token, { userId: other.user.id });
            await call('POST', '/contacts', 201, other.token, { userId: a.user.id });
        }
        const direct = await call('POST', '/conversations/direct', 201, a.token, { peerUserId: b.user.id });
        const group = await call('POST', '/conversations', 201, a.token, {
            type: 'GROUP', name: 'Nhóm học StudyTalk (demo)', memberIds: [b.user.id, c.user.id, d.user.id]
        });
        for (const [conversation, sender, body] of [
            [direct.conversation.id, a, 'Chào bạn, cùng ôn bài nhé!'],
            [direct.conversation.id, b, 'Đồng ý, mình bắt đầu thôi.'],
            [group.id, a, 'Chào mọi người đến với nhóm học!'],
            [group.id, c, 'Mình sẽ chuẩn bị nội dung buổi học.']
        ]) {
            await call('POST', `/conversations/${conversation}/messages`, 201, sender.token,
                { type: 'TEXT', body, clientMessageId: randomUUID() });
        }
        for (const account of accounts) {
            await call('POST', '/ai/questions', 201, account.token,
                { mode: 'explain', question: 'Room trong Android dùng để làm gì?', requestId: randomUUID() });
        }
        const questionId = randomUUID();
        await call('POST', '/feed/posts', 201, a.token,
            { id: questionId, kind: 'QUESTION', body: 'Mọi người ôn Room trong Android như thế nào?',
                attachment: { filename: 'goi-y-room.txt', mime: 'text/plain',
                    data: Buffer.from('Dữ liệu demo: ôn Entity, DAO và Database.', 'utf8').toString('base64') } });
        await call('POST', `/feed/posts/${questionId}/replies`, 201, b.token,
            { id: randomUUID(), body: 'Mình bắt đầu từ Entity, DAO và Database.' });
        await call('POST', '/feed/posts', 201, c.token,
            { id: randomUUID(), kind: 'AI_SHARE', body: 'Ví dụ AI mô phỏng: Room hỗ trợ làm việc với SQLite.' });
        await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()));
        server = null;
        const db = new DatabaseSync(databasePath);
        try {
            db.exec('DELETE FROM account_sessions');
            if (db.prepare('PRAGMA integrity_check').get().integrity_check !== 'ok' ||
                    db.prepare('PRAGMA foreign_key_check').all().length) throw new Error('Invalid demo database');
        } finally { db.close(); }
        // Exclusive copy preserves an existing file even if another process creates it meanwhile.
        fs.copyFileSync(databasePath, output, fs.constants.COPYFILE_EXCL);
    } finally {
        if (server) await new Promise(resolve => server.close(resolve));
        fs.rmSync(tempDir, { recursive: true, force: true });
    }
}

if (require.main === module) {
    const args = process.argv.slice(2);
    if (args.length !== 2 || args[0] !== '--output') {
        console.error('Usage: node tools/create-demo-db.js --output <absolute-new-file>');
        process.exitCode = 1;
    } else {
        createDemoDatabase(args[1], process.env.STUDYTALK_DEMO_PASSWORD).then(() => {
            console.log('Created isolated demo database:', args[1]);
        }).catch(error => { console.error('Demo database not created:', error.message); process.exitCode = 1; });
    }
}

module.exports = { createDemoDatabase, users };

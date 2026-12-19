const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');
const { readdirSync } = require('node:fs');
const path = require('node:path');
const { once } = require('node:events');
const { WebSocket } = require('ws');
const { createAiProvider, MockAiProvider, OpenAiProvider } = require('../services/ai-provider');
const { testSettings, testUser, withServer } = require('./http');

const ask = '/ai/questions';
const history = '/ai/history';
const mock = () => new MockAiProvider();
const settings = (t, aiProvider = mock()) => ({ ...testSettings(t), aiProvider });
const register = (call, n = 1) => call('POST', '/account/register', 201, null, testUser(n, 'Student ' + n));
const question = (mode = 'explain') => ({ mode, question: 'Vì sao có ngày và đêm?', requestId: randomUUID() });

test('disabled by default and mock is explicitly test-only', () => {
    assert.equal(createAiProvider({}), null);
    assert.equal(createAiProvider({ AI_PROVIDER: 'mock', NODE_ENV: 'production' }), null);
    assert.equal(createAiProvider({ AI_PROVIDER: 'mock', NODE_ENV: 'test' }).source, 'mock');
    assert.equal(createAiProvider({ AI_PROVIDER: 'openai', OPENAI_MODEL: 'test' }), null);
    assert.equal(createAiProvider({ AI_PROVIDER: 'openai', NODE_ENV: 'test',
        OPENAI_API_KEY: randomUUID(), OPENAI_MODEL: 'test' }), null);
});

test('Responses request sends only the question and fixed instructions, parses message blocks offline', async () => {
    const key = randomUUID();
    const provider = new OpenAiProvider(key, 'fixture', async (url, request) => {
        assert.equal(url, 'https://api.openai.com/v1/responses');
        assert.equal(request.headers.Authorization, 'Bearer ' + key);
        const body = JSON.parse(request.body);
        assert.deepEqual(Object.keys(body).sort(), ['input', 'instructions', 'max_output_tokens', 'model', 'store']);
        assert.equal(body.input, 'My notes');
        assert.match(body.instructions, /Summarize/);
        assert.equal(body.model, 'fixture');
        assert.equal(body.store, false);
        return Response.json({ status: 'completed', output: [{ type: 'reasoning' }, {
            type: 'message', role: 'assistant', content: [{ type: 'output_text', text: 'Summary' }]
        }] });
    });
    assert.equal(await provider.answer({ ...question('summarize'), question: 'My notes' }), 'Summary');
    const partial = new OpenAiProvider(key, 'fixture', async () => Response.json({ status: 'incomplete' }));
    await assert.rejects(partial.answer(question()));
});

test('every AI route requires Account and missing provider keeps history accessible', t =>
    withServer(testSettings(t), async call => {
        for (const [method, url] of [['POST', ask], ['GET', history], ['DELETE', history]]) {
            for (const token of [null, 'invalid']) await call(method, url, 401, token);
        }
        const { token } = await register(call);
        await call('POST', ask, 503, token, question());
        assert.equal((await call('GET', history, 200, token)).source, 'disabled');
    }));

test('OpenAI adapter rejects incomplete, refused and failed replies without storing or switching source', async t => {
    let reply;
    const provider = new OpenAiProvider(randomUUID(), 'fixture', async () => reply);
    await withServer(settings(t, provider), async call => {
        const { token } = await register(call);
        const headers = { 'X-AI-Source': 'openai' };
        for (reply of [
            Response.json({ status: 'incomplete', output: [] }),
            Response.json({ status: 'completed', output: [
                { type: 'message', role: 'assistant', content: [{ type: 'refusal' }] }
            ] }),
            Response.json({ error: 'private provider detail' }, { status: 429 })
        ]) {
            const result = await call('POST', ask, 502, token, question(), headers);
            assert.ok(['AI_UNAVAILABLE', 'AI_INVALID_RESPONSE'].includes(result.error.code));
        }
        const page = await call('GET', history, 200, token);
        assert.equal(page.source, 'openai');
        assert.deepEqual(page.items, []);
    });
});

test('three tasks, scoped history, replay, restart and deletion only by current owner', async t => {
    const config = settings(t);
    const { a, b } = await withServer(config, async call => {
        const a = await register(call);
        const b = await register(call, 2);
        for (const mode of ['explain', 'summarize', 'quiz']) {
            const body = question(mode);
            const row = await call('POST', ask, 201, a.token, body);
            assert.equal(row.source, 'mock');
            assert.match(row.answer, /^\[MOCK\]/);
            assert.equal(row.mode, mode);
            assert.deepEqual(await call('POST', ask, 200, a.token, body), row);
            await call('POST', ask, 409, a.token, { ...body, question: 'Different' });
        }
        assert.equal((await call('GET', history, 200, b.token)).items.length, 0);
        await call('POST', ask, 201, b.token, question());
        return { a, b };
    });
    await withServer(config, async call => {
        const rows = (await call('GET', history, 200, a.token)).items;
        assert.deepEqual(rows.map(row => row.mode), ['quiz', 'summarize', 'explain']);
        assert.equal((await call('GET', history + '?before=' + rows[1].id, 200, a.token)).items.length, 1);
        await call('DELETE', history + '?userId=' + b.user.id, 400, a.token);
        await call('DELETE', history, 204, a.token);
        assert.equal((await call('GET', history, 200, a.token)).items.length, 0);
        assert.equal((await call('GET', history, 200, b.token)).items.length, 1);
    });
});

test('rejects bad modes, unknown fields, empty, oversized or invalid text before provider', t =>
    withServer(settings(t), async call => {
        const { token } = await register(call);
        for (const extra of [{ mode: 'constructor' }, { mode: 'other' }, { requestId: 'bad' },
            { question: null }, { question: '   ' }, { question: 'a'.repeat(4001) },
            { question: 'a\u0000' }, { userId: randomUUID() }, { chat: 'private' }]) {
            await call('POST', ask, 400, token, { ...question(), ...extra });
        }
        await call('GET', history + '?before=-1', 400, token);
        await call('POST', ask, 409, token, question(), { 'X-AI-Source': 'openai' });
        await call('POST', ask, 413, token, { ...question(), question: 'a'.repeat(33000) });
        await call('POST', ask, 201, token, { ...question(), question: '🌙'.repeat(4000) });
    }));

test('paid source needs explicit confirmation before a new call, even on retry', async t => {
    let calls = 0;
    const fake = { source: 'openai', answer: async () => { calls++; return 'Offline fixture'; } };
    await withServer({ ...settings(t, fake), databasePath: ':memory:' }, async call => {
        const { token } = await register(call);
        const body = question();
        for (const headers of [{}, { 'X-AI-Source': '' }, { 'X-AI-Source': 'mock' }]) {
            const error = await call('POST', ask, 409, token, body, headers);
            assert.equal(error.error.code, 'AI_SOURCE_CHANGED');
        }
        assert.equal(calls, 0);
        const headers = { 'X-AI-Source': (await call('GET', history, 200, token)).source };
        const saved = await call('POST', ask, 201, token, body, headers);
        await call('POST', ask, 409, token, body);
        assert.deepEqual(await call('POST', ask, 200, token, body, headers), saved);
        assert.equal(calls, 1);
        for (let i = 0; i < 4; i++) await call('POST', ask, 201, token, question(), headers);
        await call('POST', ask, 429, token, question(), headers);
        assert.equal(calls, 5);
    });
});

test('limits are shared across sessions of one account and independent across accounts', t =>
    withServer(settings(t), async call => {
        const fields = testUser(1, 'Study');
        const { token } = await call('POST', '/account/register', 201, null, fields);
        const login = await call('POST', '/account/login', 200, null, fields);
        const other = await register(call, 2);
        for (let i = 0; i < 5; i++) await call('POST', ask, 201, token, question());
        await call('POST', ask, 429, login.token, question());
        await call('POST', ask, 201, other.token, question());
    }));

test('timeout aborts the provider even if it ignores the signal, errors are sanitized', async t => {
    let signal;
    const provider = { source: 'mock', answer: input => {
        signal = input.signal;
        return new Promise(() => {});
    } };
    await withServer({ ...settings(t, provider), aiTimeoutMs: 40 }, async call => {
        const { token } = await register(call);
        await call('POST', ask, 504, token, question());
        assert.ok(signal.aborted);
        provider.answer = () => { throw new Error('must not leak ' + token); };
        assert.deepEqual(await call('POST', ask, 502, token, question()), { error: { code: 'AI_UNAVAILABLE' } });
        provider.answer = () => 'x'.repeat(8001);
        await call('POST', ask, 502, token, question());
        assert.deepEqual((await call('GET', history, 200, token)).items, []);
    });
});

test('session rejection takes precedence over provider errors after logout', async t => {
    const started = Promise.withResolvers();
    const delayed = Promise.withResolvers();
    const provider = { source: 'mock', answer() { started.resolve(); return delayed.promise; } };
    await withServer(settings(t, provider), async call => {
        const { token } = await register(call);
        const answer = call('POST', ask, 401, token, question());
        await started.promise;
        await call('POST', '/account/logout', 200, token);
        delayed.reject(new Error('Provider offline'));
        assert.equal((await answer).error.code, 'UNAUTHENTICATED');
    });
});

for (const action of ['delete', 'logout']) {
    test(action + ' during generation leaves no late answer and Groups WebSocket remains responsive', async t => {
        const started = Promise.withResolvers();
        const delayed = Promise.withResolvers();
        const provider = { source: 'mock', answer: input => {
            started.resolve(input);
            return delayed.promise;
        } };
        const config = settings(t, provider);
        await withServer(config, async (call, base) => {
            const { token } = await register(call);
            const socket = new WebSocket(base.replace('http:', 'ws:') + '/realtime',
                { headers: { Authorization: 'Bearer ' + token } });
            try {
                await once(socket, 'open');
                const result = call('POST', ask, action === 'delete' ? 409 : 401, token, question());
                const input = await started.promise;
                assert.deepEqual(Object.keys(input).sort(), ['mode', 'question', 'signal']);
                await call('POST', ask, 409, token, question());
                const event = once(socket, 'message', { signal: AbortSignal.timeout(5000) });
                await call('POST', '/conversations', 201, token, { type: 'GROUP', name: 'Java' });
                assert.equal(JSON.parse((await event)[0]).type, 'group.created');
                if (action === 'delete') await call('DELETE', history, 204, token);
                else await call('POST', '/account/logout', 200, token);
                delayed.resolve('Late response');
                await result;
                const db = new DatabaseSync(config.databasePath, { readOnly: true });
                try {
                    assert.equal(db.prepare('SELECT count(*) n FROM ai_history').get().n, 0);
                } finally {
                    db.close();
                }
            } finally {
                socket.terminate();
            }
        });
    });
}

test('upgrades an existing 4.2 database once while retaining group membership and Account session', async t => {
    const config = settings(t);
    const { token, id } = await withServer(config, async call => {
        const { token } = await register(call);
        const group = await call('POST', '/conversations', 201, token, { type: 'GROUP', name: 'Demo' });
        return { token, id: group.id };
    });
    // Only this newly created disposable fixture is rolled back to the previous schema.
    const db = new DatabaseSync(config.databasePath);
    db.exec('DROP TABLE ai_history');
    db.close();
    for (let i = 0; i < 2; i++) await withServer(config, async call => {
        assert.equal((await call('GET', '/conversations/' + id, 200, token)).myRole, 'ADMIN');
        assert.equal((await call('GET', history, 200, token)).items.length, 0);
    });
    assert.equal(readdirSync(path.dirname(config.databasePath)).filter(n => n.includes('.before-ai-')).length, 1);
});

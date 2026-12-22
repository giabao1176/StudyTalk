const test = require('node:test');
const assert = require('node:assert/strict');
const { createCallRegistry } = require('../services/call-registry');

test('call membership requires authorization, caps a group and releases a finished call', () => {
    const members = new Set(['a', 'b', 'c', 'd', 'e']);
    const calls = createCallRegistry({ isMember: (_, user) => members.has(user) });
    assert.throws(() => calls.join('room', 'stranger'), { code: 'NOT_FOUND' });
    const first = calls.join('room', 'a');
    assert.equal(calls.join('room', 'a').id, first.id);
    for (const user of ['b', 'c', 'd']) calls.join('room', user);
    assert.throws(() => calls.join('room', 'e'), { code: 'CALL_FULL' });
    assert.throws(() => calls.join('elsewhere', 'a'), { code: 'USER_BUSY' });
    calls.leave('room', first.id, 'b');
    assert.deepEqual(calls.join('room', 'e').participantIds, ['a', 'c', 'd', 'e']);
    for (const user of ['a', 'c', 'd', 'e']) calls.leave('room', first.id, user);
    assert.notEqual(calls.join('room', 'a').id, first.id);
});

test('expired or removed members are cleared and cannot renew a call', () => {
    let time = 0;
    const members = new Set(['a', 'b']);
    const calls = createCallRegistry({ isMember: (_, user) => members.has(user), now: () => time, idleMs: 100 });
    const call = calls.join('room', 'a');
    calls.join('room', 'b');
    members.delete('b');
    time = 50;
    assert.deepEqual(calls.touch('room', call.id, 'a').participantIds, ['a']);
    assert.throws(() => calls.touch('room', call.id, 'b'), { code: 'NOT_FOUND' });
    time = 150;
    assert.throws(() => calls.touch('room', call.id, 'a'), { code: 'NOT_FOUND' });
    assert.notEqual(calls.join('room', 'a').id, call.id);
});

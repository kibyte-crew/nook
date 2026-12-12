const test = require('node:test')
const assert = require('node:assert/strict')
const S = require('../docs/restore-app/session.js')

function memory() {
  const kept = new Map()
  return { kept, getItem: k => kept.get(k) ?? null, setItem: (k, v) => kept.set(k, v), removeItem: k => kept.delete(k) }
}

test('a saved sign-in is given back until it runs out, then deleted', () => {
  const storage = memory()
  let now = 0
  const session = S.create(() => storage, () => now)
  session.save('abc', '3600')
  now = 3_500_000
  assert.equal(session.restore(), 'abc')
  now = 3_560_000 // Within a minute of the end.
  assert.equal(session.restore(), '')
  assert.equal(storage.kept.size, 0)
})

test('signing out forgets it', () => {
  const storage = memory()
  const session = S.create(() => storage, () => 0)
  session.save('abc', 3600)
  session.clear()
  assert.equal(session.restore(), '')
})

test('blocked or damaged storage means signed out, not an error', () => {
  const blocked = S.create(() => { throw new Error('SecurityError') })
  blocked.save('abc', 3600)
  blocked.clear()
  assert.equal(blocked.restore(), '')
  const storage = memory()
  storage.setItem('nook-signin', 'nonsense')
  assert.equal(S.create(() => storage).restore(), '')
})

test('says how much of the sign-in is left, even if it could not be stored', () => {
  let now = 0
  const session = S.create(() => { throw new Error('SecurityError') }, () => now)
  assert.equal(session.left(), 0)
  session.save('abc', 3600)
  now = 600_000
  assert.equal(session.left(), 3_000_000)
  now = 4_000_000
  assert.equal(session.left(), 0)
  session.save('abc', 3600)
  session.clear()
  assert.equal(session.left(), 0)
})

test('a restored sign-in keeps its end time', () => {
  const storage = memory()
  S.create(() => storage, () => 0).save('abc', 3600)
  const later = S.create(() => storage, () => 1_000_000)
  later.restore()
  assert.equal(later.left(), 2_600_000)
})

const test = require('node:test')
const assert = require('node:assert/strict')
const G = require('../docs/restore-app/progress.js')

test('speed and time left wait for a few seconds of data', () => {
  const meter = G.meter()
  meter.add(0, 0)
  meter.add(1000, 100)
  assert.deepEqual(meter.read(1000, 1000), {})
  meter.add(4000, 400)
  assert.deepEqual(meter.read(4000, 1000), { speed: 100, left: 6 })
})

test('speed follows the last few seconds, falls when stalled, and starts over after a restart', () => {
  const meter = G.meter()
  for (let s = 0; s <= 20; s++) meter.add(s * 1000, s < 10 ? s * 10 : 100 + (s - 10) * 50)
  assert.equal(meter.read(20000, 1000).speed, 50)
  assert.deepEqual(meter.read(40000, 1000), {})
  meter.add(41000, 0)
  assert.deepEqual(meter.read(41000, 1000), {})
})

test('space needed names a file only when a smaller ZIP size cannot help', () => {
  const part = [{ id: 'a', size: 10 }, { id: 'b', size: 30 }]
  assert.deepEqual(G.spaceNeeded(part, 70), { need: 80, blocker: null })
  assert.deepEqual(G.spaceNeeded(part, 50), { need: 80, blocker: part[1] })
})

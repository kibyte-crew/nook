const test = require('node:test')
const assert = require('node:assert/strict')
const D = require('../docs/restore-app/drive.js')

const json = body => new Response(JSON.stringify(body))
const bytes = (...chunks) => new Response(new ReadableStream({
  start(c) { chunks.forEach(x => c.enqueue(Uint8Array.from(x))); c.close() }
}))
/** A body that hands over one chunk and then loses the connection. */
const broken = () => {
  let sent = false
  return new Response(new ReadableStream({
    pull(c) {
      if (sent) return c.error(new TypeError('lost'))
      sent = true
      c.enqueue(Uint8Array.from([1]))
    }
  }))
}

function drive(answers, extra = {}) {
  const calls = []
  let token = 'old'
  const api = D.create({
    getToken: () => token,
    renewToken: async () => (token = 'new'),
    delay: async () => {},
    fetch: async (url, init) => {
      calls.push({ url: String(url), method: init.method ?? 'GET', auth: init.headers.Authorization })
      const next = answers.shift()
      if (next instanceof Error) throw next
      return next
    },
    ...extra
  })
  return { api, calls }
}

async function collect(api, signal) {
  let got = []
  await api.download('id', chunk => got.push(...chunk), () => { got = [] }, signal)
  return got
}

test('follows nextPageToken, only with GET', async () => {
  const { api, calls } = drive([json({ files: [{ id: 'a' }], nextPageToken: 'p2' }), json({ files: [{ id: 'b' }] })])
  assert.deepEqual((await api.listAll()).map(f => f.id), ['a', 'b'])
  assert.match(calls[1].url, /pageToken=p2/)
  assert.ok(calls.every(c => c.method === 'GET' && c.url.includes('spaces=appDataFolder')))
})

test('401 renews the token once and retries', async () => {
  const { api, calls } = drive([new Response('', { status: 401 }), bytes([1, 2])])
  assert.deepEqual(await collect(api), [1, 2])
  assert.deepEqual(calls.map(c => c.auth), ['Bearer old', 'Bearer new'])
})

test('a second 401 gives up', async () => {
  const { api } = drive([new Response('', { status: 401 }), new Response('', { status: 401 })])
  await assert.rejects(collect(api), { kind: 'auth' })
})

test('keeps trying through at least a minute of outage, then gives up', async () => {
  let waited = 0
  const { api, calls } = drive(Array.from({ length: 20 }, () => new TypeError('offline')),
    { delay: async ms => { waited += ms } })
  await assert.rejects(collect(api), { kind: 'network' })
  assert.ok(waited >= 60000, `only waited ${waited} ms`)
  assert.ok(calls.length < 20)
})

test('waits for the connection to come back before trying again', async () => {
  const order = []
  const { api } = drive([new TypeError('offline'), bytes([1])], { waitOnline: async () => order.push('online') })
  assert.deepEqual(await collect(api), [1])
  assert.deepEqual(order, ['online'])
})

test('a download that goes quiet is abandoned and tried again', { timeout: 3000 }, async () => {
  const quiet = new Response(new ReadableStream({ start(c) { c.enqueue(Uint8Array.from([9])) } }))
  const { api } = drive([quiet, bytes([1, 2])], { stallMs: 50 })
  assert.deepEqual(await collect(api), [1, 2])
})

test('a busy server is retried', async () => {
  const { api } = drive([new Response('', { status: 503 }), bytes([7])])
  assert.deepEqual(await collect(api), [7])
})

test('a download cut off half way starts over without counting bytes twice', async () => {
  const { api } = drive([broken(), bytes([1, 2])])
  assert.deepEqual(await collect(api), [1, 2])
})

test('a missing file is not retried', async () => {
  const { api, calls } = drive([new Response('', { status: 404 })])
  await assert.rejects(collect(api), { kind: 'refused' })
  assert.equal(calls.length, 1)
})

test('an error from the caller while saving is passed on, not retried', async () => {
  const { api, calls } = drive([bytes([1])])
  const full = new DOMException('full', 'QuotaExceededError')
  await assert.rejects(api.download('id', () => { throw full }, () => {}), { name: 'QuotaExceededError' })
  assert.equal(calls.length, 1)
})

test('cancelling is not retried', async () => {
  const stop = new AbortController()
  stop.abort()
  const { api, calls } = drive([new DOMException('stopped', 'AbortError')])
  await assert.rejects(collect(api, stop.signal), { name: 'AbortError' })
  assert.equal(calls.length, 0)
})

test('says when the connection is lost, before waiting to retry', async () => {
  const events = []
  const { api } = drive([broken(), bytes([2])], { delay: async () => events.push('wait') })
  await api.download('id', () => {}, () => events.push('restart'), undefined, () => events.push('lost'))
  assert.deepEqual(events, ['lost', 'wait', 'restart'])
})

/** Answers by the token sent, so that several requests can be in flight together. */
function expiring(slow = []) {
  let token = 'old'
  let renewals = 0
  const api = D.create({
    getToken: () => token,
    renewToken: async () => {
      renewals++
      await new Promise(done => setTimeout(done, 5))
      token = 'new'
    },
    delay: async () => {},
    fetch: async (url, init) => {
      const sent = init.headers.Authorization
      if (slow.some(id => url.includes(`/${id}?`))) await new Promise(done => setTimeout(done, 20))
      return sent === 'Bearer old' ? new Response('', { status: 401 }) : bytes([1])
    }
  })
  return { api, renewals: () => renewals }
}

test('requests refused together ask to sign in once, and all carry on', async () => {
  const { api, renewals } = expiring(['late'])
  await Promise.all(['a', 'b', 'late'].map(id => api.download(id, () => {}, () => {})))
  assert.equal(renewals(), 1)
})

test('stopping a download ends its wait to retry, and it asks no more', async () => {
  const stop = new AbortController()
  const { api, calls } = drive([new TypeError('lost'), bytes([2])],
    { delay: () => new Promise(() => stop.abort()) })
  await assert.rejects(api.download('id', () => {}, () => {}, stop.signal), { name: 'AbortError' })
  assert.equal(calls.length, 1)
})

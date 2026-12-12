const test = require('node:test')
const assert = require('node:assert/strict')
const { createHash } = require('node:crypto')
const { readFileSync } = require('node:fs')
globalThis.zip = require('../docs/vendor/zip.min.js')
const SparkMD5 = require('../docs/vendor/spark-md5.min.js')
require('../docs/restore-app/plan.js')
require('../docs/restore-app/zip-part.js')
const B = require('../docs/restore-app/build-part.js')

const wasmURI = 'data:application/wasm;base64,' +
  readFileSync(`${__dirname}/../docs/vendor/zip-module.wasm`).toString('base64')
const md5 = s => createHash('md5').update(s).digest('hex')
const item = (id, text) => ({ id, driveId: 'D' + id, ext: 'txt', size: text.length, md5: md5(text),
  taken: new Date(2026, 0, 1).getTime() })

/** Files held in memory, standing in for browser storage. */
function memory(limit = Infinity) {
  const files = new Map()
  return {
    files,
    async create(name) {
      let chunks = []
      files.set(name, () => new Blob(chunks))
      return {
        write(chunk) {
          if (chunks.reduce((n, c) => n + c.length, chunk.length) > limit) {
            throw new DOMException('full', 'QuotaExceededError')
          }
          chunks.push(chunk.slice())
        },
        truncate() { chunks = [] },
        async finish() { return new Blob(chunks) },
        async remove() { files.delete(name) }
      }
    }
  }
}

function drive(contents) {
  return {
    async download(id, onChunk) {
      const next = contents[id].length > 1 ? contents[id].shift() : contents[id][0]
      if (next instanceof Error) throw next
      onChunk(new TextEncoder().encode(next))
    }
  }
}

const build = (store, source, items, onProgress = () => {}) => B.buildPart({
  items, albums: '{"app":"Nook"}', name: 'part.zip', password: 'password1', drive: source, store,
  Md5: SparkMD5.ArrayBuffer, wasmURI, onProgress
})

async function read(store) {
  const bytes = new Uint8Array(await store.files.get('part.zip')().arrayBuffer())
  const reader = new globalThis.zip.ZipReader(new globalThis.zip.Uint8ArrayReader(bytes), { password: 'password1' })
  const out = {}
  for (const e of await reader.getEntries()) out[e.filename] = await e.getData(new globalThis.zip.TextWriter())
  return out
}

test('writes albums.json and every file, and leaves no temporary file', async () => {
  const store = memory()
  const items = [item('aaaaaaaa', 'one'), item('bbbbbbbb', 'two')]
  const seen = []
  await build(store, drive({ Daaaaaaaa: ['one'], Dbbbbbbbb: ['two'] }), items, (done, total) => seen.push([done, total]))
  assert.deepEqual(await read(store), {
    'albums.json': '{"app":"Nook"}',
    '2026/01/20260101_000000_aaaaaaaa.txt': 'one',
    '2026/01/20260101_000000_bbbbbbbb.txt': 'two'
  })
  assert.deepEqual([...store.files.keys()], ['part.zip'])
  assert.deepEqual(seen.at(-1), [6, 6])
})

test('a damaged download is fetched again and appears once', async () => {
  const store = memory()
  await build(store, drive({ Daaaaaaaa: ['bad', 'one'] }), [item('aaaaaaaa', 'one')])
  assert.equal((await read(store))['2026/01/20260101_000000_aaaaaaaa.txt'], 'one')
})

test('a file that stays damaged fails the part and leaves nothing behind', async () => {
  const store = memory()
  await assert.rejects(build(store, drive({ Daaaaaaaa: ['bad'] }), [item('aaaaaaaa', 'one')]), { reason: 'checksum' })
  assert.equal(store.files.size, 0)
})

test('running out of space is reported and cleaned up', async () => {
  const store = memory(10)
  await assert.rejects(build(store, drive({ Daaaaaaaa: ['one'] }), [item('aaaaaaaa', 'one')]), { reason: 'space' })
  assert.equal(store.files.size, 0)
})

test('a lost connection is reported', async () => {
  const lost = Object.assign(new Error('x'), { kind: 'network' })
  await assert.rejects(build(memory(), drive({ Daaaaaaaa: [lost] }), [item('aaaaaaaa', 'one')]), { reason: 'network' })
})

/** A Drive whose downloads finish only when the test says so. */
function held(texts) {
  const open = new Map()
  const seen = { most: 0, aborted: [] }
  return {
    open, seen,
    download(id, onChunk, onRestart, signal) {
      return new Promise((resolve, reject) => {
        open.set(id, {
          finish() { open.delete(id); onChunk(new TextEncoder().encode(texts[id])); resolve() },
          fail(error) { open.delete(id); reject(error) }
        })
        signal.addEventListener('abort', () => {
          if (!open.delete(id)) return // Already over.
          seen.aborted.push(id)
          reject(signal.reason)
        })
        seen.most = Math.max(seen.most, open.size)
      })
    }
  }
}
const tick = () => new Promise(done => setTimeout(done, 5))
const many = n => Array.from({ length: n }, (_, i) => item(`${i}`.padStart(8, '0'), `file ${i}`))
const textsOf = items => Object.fromEntries(items.map((it, i) => [it.driveId, `file ${i}`]))

test('downloads six at a time and still adds them to the ZIP in order', async () => {
  const items = many(10)
  const source = held(textsOf(items))
  const store = memory()
  let finished = false
  const done = build(store, source, items).finally(() => { finished = true })
  for (let i = 0; i < 100 && !finished; i++) {
    await tick()
    ;[...source.open.values()].reverse().forEach(d => d.finish())
  }
  await done
  assert.equal(source.seen.most, 6)
  assert.deepEqual(Object.values(await read(store)).slice(1), items.map((_, i) => `file ${i}`))
  assert.deepEqual([...store.files.keys()], ['part.zip'])
})

test('large files are downloaded one at a time', async () => {
  const items = many(3).map(i => ({ ...i, size: 150 * 1024 * 1024 }))
  const source = held(textsOf(items))
  const done = build(memory(), source, items)
  for (let i = 0; i < 3; i++) {
    for (let j = 0; j < 100 && !source.open.size; j++) await tick()
    await tick()
    assert.equal(source.open.size, 1)
    ;[...source.open.values()][0].finish()
  }
  await done
})

test('one failed download stops the others and leaves nothing behind', async () => {
  const items = many(8)
  const source = held(textsOf(items))
  const store = memory()
  const done = build(store, source, items)
  const failed = assert.rejects(done, { reason: 'network' })
  for (let i = 0; i < 100 && source.open.size < 6; i++) await tick()
  source.open.get(items[3].driveId).fail(Object.assign(new Error('x'), { kind: 'network' }))
  await failed
  assert.equal(source.seen.aborted.length, 5)
  assert.equal(store.files.size, 0)
})

test('progress counts every download and says what is being done', async () => {
  const seen = []
  const source = { async download(id, onChunk, onRestart, signal, onLost) {
    onLost()
    onRestart()
    onChunk(new TextEncoder().encode('one'))
  } }
  await build(memory(), source, [item('aaaaaaaa', 'one')],
    (done, total, { phase, file, files }) => seen.push(`${phase} ${file}/${files} ${done}`))
  assert.deepEqual(seen, ['retry 1/1 0', 'download 1/1 3', 'zip 1/1 3', 'finish 1/1 3'])
})

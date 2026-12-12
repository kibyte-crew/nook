const test = require('node:test')
const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const zipLib = require('../docs/vendor/zip.min.js')
const Z = require('../docs/restore-app/zip-part.js')

let asked = 0
const wasm = () => {
  asked++
  return 'data:application/wasm;base64,' + readFileSync(`${__dirname}/../docs/vendor/zip-module.wasm`).toString('base64')
}

async function build(password) {
  const chunks = []
  const sink = new WritableStream({ write(c) { chunks.push(c.slice()) } })
  const zip = Z.open(zipLib, sink, password, wasm)
  await zip.add('2026/01/a.txt', new Blob(['hello']), new Date(2026, 0, 1))
  await zip.close()
  return new Uint8Array(await new Blob(chunks).arrayBuffer())
}

async function entries(bytes, password) {
  const reader = new zipLib.ZipReader(new zipLib.Uint8ArrayReader(bytes), { password })
  return reader.getEntries()
}

test('round trip is AES encrypted and stored, using the WebAssembly module', async () => {
  const [entry] = await entries(await build('password1'), 'password1')
  assert.equal(entry.filename, '2026/01/a.txt')
  assert.equal(entry.encrypted, true)
  assert.equal(entry.zipCrypto, false)
  assert.equal(entry.compressionMethod, 0)
  assert.equal(await entry.getData(new zipLib.TextWriter()), 'hello')
  assert.ok(asked > 0, 'wasm module was never asked for')
})

test('wrong password fails', async () => {
  const [entry] = await entries(await build('password1'), 'password2')
  await assert.rejects(entry.getData(new zipLib.TextWriter()))
})

// zip.js throws if `zip64: false` is passed and the archive then grows past 4 GB.
test('small files leave zip64 to zip.js, huge files force it', async () => {
  const seen = []
  const fake = { configure() {}, ZipWriter: class { add(path, data, options) { seen.push(options.zip64) } } }
  const zip = Z.open(fake, null, 'password1', 'x')
  zip.add('a', { size: 5, stream: () => null }, new Date())
  zip.add('b', { size: 5 * 1024 ** 3, stream: () => null }, new Date())
  assert.deepEqual(seen, [undefined, true])
})

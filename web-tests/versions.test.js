const test = require('node:test')
const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')

const read = path => readFileSync(`${__dirname}/../docs/${path}`, 'utf8')

// A browser may keep an old script; one that doesn't match the others stalls the page.
test('the page, its worker and their scripts are all asked for with the same version', () => {
  const page = read('restore.html')
  const version = page.match(/restore-app\/app\.js\?v=(\d+)/)?.[1]
  assert.ok(version, 'app.js has no version')
  const wanted = [...page.matchAll(/(?:src|href)="((?:restore-app|vendor)\/[^"]+)"/g)].map(m => m[1])
  wanted.push(...read('restore-app/app.js').matchAll(/'(restore-app\/zip-worker\.js[^']*)'/g).map(m => m[1]))
  const worker = read('restore-app/zip-worker.js')
  wanted.push(...worker.match(/importScripts\(([\s\S]*?)\)\n/)[1].matchAll(/'([^']+)'/g).map(m => m[1]))
  assert.ok(wanted.length > 12)
  assert.deepEqual(wanted.filter(url => !url.endsWith(`?v=${version}`)), [])
})

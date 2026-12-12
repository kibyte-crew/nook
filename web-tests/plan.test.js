const test = require('node:test')
const assert = require('node:assert/strict')
const P = require('../docs/restore-app/plan.js')

const t = new Date(2026, 0, 5, 9, 8, 7).getTime()
const row = (id, o = {}) => ({ id, capturedAt: t, importedAt: t, mediaExt: 'webp', mediaSizeBytes: 10,
  mediaMd5: 'aa', driveMediaFileId: 'D' + id, ...o })
const file = (id, name, size = '10', md5Checksum = 'aa') => ({ id, name, size, md5Checksum })

test('stats count photos, videos, size and the date range', () => {
  const rows = [row('a', { kind: 'PHOTO' }), row('b', { kind: 'VIDEO', mediaSizeBytes: 30, capturedAt: t + 1000 })]
  const { items } = P.matchItems(rows, [file('Da', 'm_a.webp'), file('Db', 'm_b.webp', '30')])
  assert.deepEqual(P.stats(items), { photos: 1, videos: 1, bytes: 40, first: t, last: t + 1000 })
  assert.deepEqual(P.stats([]), { photos: 0, videos: 0, bytes: 0, first: undefined, last: undefined })
})

test('a database copy is dated by its name', () =>
  assert.equal(P.savedAt('db_1765303500000.sqlite.gz'), 1765303500000))

test('path uses local time and short id', () =>
  assert.equal(P.entryPath({ id: 'abcdefgh-1', taken: t, ext: 'webp' }), '2026/01/20260105_090807_abcdefgh.webp'))

test('no capture date falls back to import date', () =>
  assert.equal(P.matchItems([row('a', { capturedAt: null })], [file('Da', 'm_a.webp')]).items[0].taken, t))

test('drive wins when it differs', () => {
  const [i] = P.matchItems([row('a')], [file('Da', 'm_a.jpg', '30', 'bb')]).items
  assert.deepEqual([i.ext, i.size, i.md5], ['jpg', 30, 'bb'])
})

test('matched by name when the id is stale, else counted missing', () => {
  const r = P.matchItems([row('a', { driveMediaFileId: null }), row('b')], [file('x', 'm_a.webp')])
  assert.deepEqual([r.items.map(i => i.driveId), r.missing], [['x'], 1])
})

test('split keeps order and gives an oversized item its own part', () =>
  assert.deepEqual(P.splitParts([4, 4, 20, 1].map(size => ({ size })), 10).map(p => p.map(i => i.size)),
    [[4, 4], [20], [1]]))

test('part name', () => assert.equal(P.partName(new Date(2026, 11, 12), 0), 'Nook-Export-20261212-01.zip'))

test('albums.json names the zip holding each file', () => {
  const item = { id: 'abcdefgh', taken: t, ext: 'webp', size: 1 }
  const j = JSON.parse(P.albumsJson([[item]], [{ albumName: 'Trip', itemId: 'abcdefgh' },
    { albumName: 'Empty', itemId: 'gone' }], new Date(2026, 11, 12)))
  assert.equal(j.app, 'Nook')
  assert.deepEqual(j.albums, [{ name: 'Trip',
    files: [{ path: P.entryPath(item), zip: 'Nook-Export-20261212-01.zip' }] }])
})

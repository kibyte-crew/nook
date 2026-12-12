const test = require('node:test')
const assert = require('node:assert/strict')
const initSqlJs = require('../docs/vendor/sql-wasm.js')
const L = require('../docs/restore-app/library.js')

test('database copies are found by their tag, newest first', () => {
  const files = [
    { name: 'db_1.sqlite.gz', appProperties: { role: 'library' } },
    { name: 'db_2.sqlite.gz', appProperties: { role: 'library' } },
    { name: 'm_db_9.webp' }, { name: 'device.json' }
  ]
  assert.deepEqual(L.snapshots(files).map(f => f.name), ['db_2.sqlite.gz', 'db_1.sqlite.gz'])
})

test('reads active, non-decoy items by date and albums in their order', async () => {
  const SQL = await initSqlJs({ locateFile: f => `${__dirname}/../docs/vendor/${f}` })
  const db = new SQL.Database()
  db.run(`CREATE TABLE items (id, kind, mediaExt, mediaSizeBytes, mediaMd5, driveMediaFileId, capturedAt, importedAt,
      lifecycle, decoy);
    CREATE TABLE albums (id, name, sortOrder, decoy);
    CREATE TABLE album_items (albumId, itemId, addedAt);
    INSERT INTO items VALUES ('late','VIDEO','webp',1,'a','d',NULL,20,'ACTIVE',0), ('early','PHOTO','webp',1,'a','d',10,99,'ACTIVE',0),
      ('trash','PHOTO','webp',1,'a','d',1,1,'TRASHED',0), ('hidden','PHOTO','webp',1,'a','d',1,1,'ACTIVE',1);
    INSERT INTO albums VALUES ('b','Second',2,0), ('a','First',1,0), ('x','Secret',0,1);
    INSERT INTO album_items VALUES ('b','early',1), ('a','late',2), ('a','early',1), ('x','hidden',1);`)
  const library = L.read(db)
  assert.deepEqual(library.rows.map(r => r.id), ['early', 'late'])
  assert.deepEqual(library.rows.map(r => r.kind), ['PHOTO', 'VIDEO'])
  assert.deepEqual(library.albums, [{ id: 'a', name: 'First' }, { id: 'b', name: 'Second' }])
  assert.deepEqual(library.links.map(l => [l.albumName, l.itemId]),
    [['First', 'early'], ['First', 'late'], ['Second', 'early']])
})

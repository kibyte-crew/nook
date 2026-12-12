/* The copy of the app's database kept in Drive. The queries match the app's export. */
(function (root) {
  const snapshots = files => files
    .filter(f => f.appProperties?.role === 'library' && f.name.startsWith('db_'))
    .sort((a, b) => b.name.localeCompare(a.name))

  function read(db) {
    const all = sql => {
      const statement = db.prepare(sql)
      const rows = []
      while (statement.step()) rows.push(statement.getAsObject())
      statement.free()
      return rows
    }
    return {
      rows: all(`SELECT id, kind, mediaExt, mediaSizeBytes, mediaMd5, driveMediaFileId, capturedAt, importedAt FROM items
        WHERE decoy = 0 AND lifecycle = 'ACTIVE' ORDER BY COALESCE(capturedAt, importedAt)`),
      albums: all('SELECT id, name FROM albums WHERE decoy = 0 ORDER BY sortOrder'),
      links: all(`SELECT a.id AS albumId, a.name AS albumName, l.itemId AS itemId FROM albums a
        JOIN album_items l ON l.albumId = a.id WHERE a.decoy = 0 ORDER BY a.sortOrder, l.addedAt`)
    }
  }

  const api = { snapshots, read }
  root.NookLibrary = api
  if (typeof module !== 'undefined') module.exports = api
})(globalThis)

/* What goes into which ZIP. Mirrors ExportRunner and RestoreRepository in the app. */
(function (root) {
  const two = n => String(n).padStart(2, '0')
  const day = d => `${d.getFullYear()}${two(d.getMonth() + 1)}${two(d.getDate())}`

  /** Pairs database rows with the files Drive holds. Where they differ, Drive is right. */
  function matchItems(rows, driveFiles) {
    const byId = new Map(driveFiles.map(f => [f.id, f]))
    const byName = new Map(driveFiles.map(f => [f.name, f]))
    const items = []
    let missing = 0
    for (const row of rows) {
      const file = byId.get(row.driveMediaFileId) || byName.get(`m_${row.id}.${row.mediaExt}`)
      if (!file) {
        missing++
        continue
      }
      const differs = file.md5Checksum && file.md5Checksum.toLowerCase() !== String(row.mediaMd5).toLowerCase()
      items.push({
        id: row.id,
        kind: row.kind,
        driveId: file.id,
        ext: differs ? file.name.slice(file.name.lastIndexOf('.') + 1) : row.mediaExt,
        size: differs && file.size != null ? Number(file.size) : row.mediaSizeBytes,
        md5: differs ? file.md5Checksum : row.mediaMd5,
        taken: row.capturedAt ?? row.importedAt
      })
    }
    return { items, missing }
  }

  function stats(items) {
    const videos = items.filter(i => i.kind === 'VIDEO').length
    const taken = items.map(i => i.taken)
    return {
      photos: items.length - videos,
      videos,
      bytes: items.reduce((sum, i) => sum + i.size, 0),
      first: items.length ? taken.reduce((a, b) => Math.min(a, b)) : undefined,
      last: items.length ? taken.reduce((a, b) => Math.max(a, b)) : undefined
    }
  }

  /** Copies are named db_<millis>.sqlite.gz. */
  const savedAt = name => Number(name.slice(3, name.indexOf('.')))

  function entryPath(item) {
    const d = new Date(item.taken)
    const time = two(d.getHours()) + two(d.getMinutes()) + two(d.getSeconds())
    return `${d.getFullYear()}/${two(d.getMonth() + 1)}/${day(d)}_${time}_${item.id.slice(0, 8)}.${item.ext}`
  }

  /** In order, a new part whenever the next item would not fit. An item is never split. */
  function splitParts(items, limitBytes) {
    const parts = []
    let size = 0
    for (const item of items) {
      if (!parts.length || size + item.size > limitBytes) {
        parts.push([])
        size = 0
      }
      parts[parts.length - 1].push(item)
      size += item.size
    }
    return parts
  }

  const partName = (date, index) => `Nook-Export-${day(date)}-${two(index + 1)}.zip`

  function albumsJson(parts, links, date) {
    const where = new Map()
    parts.forEach((part, n) => part.forEach(i => where.set(i.id, { path: entryPath(i), zip: partName(date, n) })))
    const albums = new Map()
    for (const link of links) {
      const found = where.get(link.itemId)
      if (!found) continue
      if (!albums.has(link.albumName)) albums.set(link.albumName, [])
      albums.get(link.albumName).push(found)
    }
    const list = [...albums].map(([name, files]) => ({ name, files }))
    return JSON.stringify({ app: 'Nook', exportedAt: date.toString(), albums: list }, null, 4)
  }

  const api = { matchItems, stats, savedAt, entryPath, splitParts, partName, albumsJson }
  root.NookPlan = api
  if (typeof module !== 'undefined') module.exports = api
})(globalThis)

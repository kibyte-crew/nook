/* Downloads each file, checks it, and adds it to one ZIP. Storage is passed in. */
(function (root) {
  const ATTEMPTS = 3
  const AT_ONCE = 6
  /** Downloads running or waiting to be zipped stay under this, so large files go one at a time. */
  const HELD = 200 * 1024 * 1024

  class PartError extends Error {
    constructor(reason) {
      super(reason)
      this.reason = reason // 'network' | 'checksum' | 'space' | 'storage' | 'other'
    }
  }

  function reasonFor(error) {
    if (error instanceof PartError) return error
    if (error?.name === 'QuotaExceededError') return new PartError('space')
    return new PartError(error?.kind === 'network' ? 'network' : 'other')
  }

  /** Saves one file to temporary storage, again from the start if it arrives damaged. */
  async function fetchChecked(item, name, { drive, store, Md5, signal }, onBytes, onLost) {
    for (let attempt = 0; attempt < ATTEMPTS; attempt++) {
      const temp = await store.create(name)
      let hash = new Md5()
      let received = 0
      const restart = () => {
        temp.truncate()
        hash = new Md5()
        onBytes(received = 0)
      }
      try {
        signal.throwIfAborted()
        await drive.download(item.driveId, chunk => {
          temp.write(chunk)
          hash.append(chunk.slice().buffer)
          onBytes(received += chunk.length)
        }, restart, signal, () => onLost(received))
        signal.throwIfAborted()
        if (hash.end().toLowerCase() === String(item.md5).toLowerCase()) return temp
      } catch (error) {
        await temp.remove()
        throw error
      }
      await temp.remove()
    }
    throw new PartError('checksum')
  }

  /**
   * Downloads several files at once and adds them to the ZIP in the order given. The first failure
   * stops the rest.
   */
  async function buildPart({ items, albums, name, password, drive, store, Md5, wasmURI, onProgress }) {
    const total = items.reduce((sum, i) => sum + i.size, 0)
    const stop = new AbortController()
    const queue = [] // Downloading or downloaded, in ZIP order.
    let failure
    let out
    try {
      out = await store.create(name)
      const sink = new WritableStream({ write: chunk => out.write(chunk) })
      const zip = root.NookZip.open(root.zip, sink, password, wasmURI)
      await zip.add('albums.json', new Blob([albums]), new Date())
      const context = { drive, store, Md5, signal: stop.signal }
      let bytes = 0
      let added = 0
      let next = 0
      let held = 0
      let running = 0
      const report = phase =>
        onProgress(bytes, total, { phase, file: Math.min(added + 1, items.length), files: items.length })

      const fill = () => {
        while (next < items.length && queue.length < AT_ONCE && (!queue.length || held + items[next].size <= HELD)) {
          const item = items[next]
          let got = 0
          const count = (n, phase) => {
            bytes += n - got
            got = n
            if (phase) report(phase)
          }
          held += item.size
          running++
          const temp = fetchChecked(item, `file-${next++}.tmp`, context,
            n => count(n, n ? 'download' : undefined), n => count(n, 'retry'))
            .finally(() => running--)
          temp.catch(error => {
            failure ??= error
            stop.abort()
          })
          queue.push({ item, temp })
        }
      }

      while (added < items.length) {
        fill()
        const { item, temp } = queue[0]
        const file = await temp
        queue.shift()
        held -= item.size
        try {
          fill()
          if (!running) report('zip') // Only then is adding to the ZIP what is being waited for.
          await zip.add(root.NookPlan.entryPath(item), await file.finish(), new Date(item.taken))
        } finally {
          await file.remove()
        }
        added++
      }
      report('finish')
      await zip.close()
      return await out.finish()
    } catch (error) {
      stop.abort()
      await Promise.allSettled(queue.map(q => q.temp.then(file => file.remove())))
      await out?.remove()
      throw reasonFor(failure ?? error)
    }
  }

  const api = { buildPart }
  root.NookBuild = api
  if (typeof module !== 'undefined') module.exports = api
})(globalThis)

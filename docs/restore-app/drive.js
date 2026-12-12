/* Reading Nook's folder in Drive. Only ever GET. */
(function (root) {
  const FILES = 'https://www.googleapis.com/drive/v3/files'
  /** Seconds between tries: about a minute in all, enough for a change of network. */
  const WAITS = [1, 2, 4, 8, 16, 30]

  class DriveError extends Error {
    constructor(kind) {
      super(kind)
      this.kind = kind // 'network' | 'auth' | 'refused'
    }
  }

  /** An error thrown by the caller's own code, kept apart from a lost connection. */
  class CallerError {
    constructor(cause) { this.cause = cause }
  }

  /** The promise, given up on as soon as `signal` aborts. */
  function unless(signal, promise) {
    if (!signal) return promise
    return new Promise((resolve, reject) => {
      const stop = () => reject(signal.reason)
      if (signal.aborted) return stop()
      signal.addEventListener('abort', stop, { once: true })
      Promise.resolve(promise).then(resolve, reject).finally(() => signal.removeEventListener('abort', stop))
    })
  }

  function create({ getToken, renewToken, fetch = root.fetch.bind(root),
    delay = ms => new Promise(done => setTimeout(done, ms)), stallMs = 60000,
    waitOnline = () => new Promise(done => root.navigator?.onLine === false
      ? root.addEventListener('online', done, { once: true }) : done()) }) {
    /**
     * Fetches and reads once, giving up if nothing arrives for `stallMs`. A 401 and other refusals are
     * returned for the caller to judge.
     */
    async function attempt(url, read, signal) {
      const stop = new AbortController()
      const forward = () => stop.abort()
      signal?.addEventListener('abort', forward)
      let timer
      let giveUp
      const quiet = new Promise((_, reject) => { giveUp = reject })
      const alive = () => {
        clearTimeout(timer)
        timer = setTimeout(() => {
          stop.abort()
          giveUp(new Error('stalled'))
        }, stallMs)
      }
      const run = async () => {
        const response = await fetch(url, { headers: { Authorization: `Bearer ${getToken()}` }, signal: stop.signal })
        alive()
        if (response.ok) return { value: await read(response, alive, stop.signal) }
        const limited = response.status === 403 && (await response.text()).includes('ateLimitExceeded')
        return { status: response.status, limited }
      }
      try {
        alive()
        return await Promise.race([run(), quiet])
      } finally {
        clearTimeout(timer)
        signal?.removeEventListener('abort', forward)
      }
    }

    let renewing
    /** Requests refused at the same moment share one sign-in. */
    const renew = () => renewing ??= Promise.resolve(renewToken()).finally(() => { renewing = undefined })

    /** Runs `read` on a good answer, retrying what may pass. `restart` undoes a half-read attempt. */
    async function request(url, read, restart = () => {}, signal, lost = () => {}) {
      let failures = 0
      let renewed = false
      for (;;) {
        signal?.throwIfAborted()
        const sent = getToken()
        try {
          const answer = await attempt(url, read, signal)
          if (!answer.status) return answer.value
          if (answer.status === 401) {
            if (getToken() !== sent) continue // Another request has signed in since.
            if (renewed) throw new DriveError('auth')
            renewed = true
            await unless(signal, renew())
            continue
          }
          if (!(answer.status === 429 || answer.status >= 500 || answer.limited)) throw new DriveError('refused')
        } catch (error) {
          if (error instanceof CallerError) throw error.cause
          if (error instanceof DriveError || signal?.aborted) throw error
        }
        if (failures === WAITS.length) throw new DriveError('network')
        lost()
        await unless(signal, delay(WAITS[failures++] * 1000))
        await unless(signal, waitOnline())
        restart()
      }
    }

    async function listAll() {
      const all = []
      let pageToken = ''
      do {
        const query = new URLSearchParams({
          spaces: 'appDataFolder', q: 'trashed = false', pageSize: '1000',
          fields: 'nextPageToken,files(id,name,size,md5Checksum,appProperties)',
          ...(pageToken && { pageToken })
        })
        const found = await request(`${FILES}?${query}`, r => r.json())
        all.push(...found.files)
        pageToken = found.nextPageToken
      } while (pageToken)
      return all
    }

    function download(id, onChunk, onRestart, signal, onLost) {
      return request(`${FILES}/${encodeURIComponent(id)}?alt=media`, async (response, alive, stopped) => {
        const reader = response.body.getReader()
        for (;;) {
          const { done, value } = await reader.read()
          if (done || stopped.aborted) return
          alive()
          try {
            onChunk(value)
          } catch (error) {
            throw new CallerError(error)
          }
        }
      }, onRestart, signal, onLost)
    }

    return { listAll, download }
  }

  const api = { create }
  root.NookDrive = api
  if (typeof module !== 'undefined') module.exports = api
})(globalThis)

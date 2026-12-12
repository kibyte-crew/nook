/* Keeps the sign-in for this tab only, so a refresh doesn't ask again. */
(function (root) {
  const KEY = 'nook-signin'
  const MARGIN = 60_000

  /** `storage` is a function, as merely reaching for storage can throw. */
  function create(storage, now = Date.now) {
    let until = 0
    const clear = () => {
      until = 0
      try { storage().removeItem(KEY) } catch { /* Nothing to forget. */ }
    }
    return {
      clear,
      left: () => Math.max(0, until - now()),
      save(token, seconds) {
        until = now() + Number(seconds) * 1000
        try {
          storage().setItem(KEY, JSON.stringify({ token, until }))
        } catch { /* Signed in until the page is closed or refreshed. */ }
      },
      restore() {
        try {
          const kept = JSON.parse(storage().getItem(KEY))
          if (kept && kept.until - MARGIN > now()) {
            until = kept.until
            return kept.token
          }
        } catch { /* Unreadable counts as signed out. */ }
        clear()
        return ''
      }
    }
  }

  const api = { create }
  root.NookSession = api
  if (typeof module !== 'undefined') module.exports = api
})(globalThis)

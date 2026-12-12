/* What the page tells you while a part is being made. */
(function (root) {
  const WINDOW = 8000
  const ENOUGH = 3000

  /** Speed over the last few seconds, so it follows the connection without jumping about. */
  function meter() {
    let samples = []
    return {
      add(time, bytes) {
        if (samples.length && bytes < samples[samples.length - 1].bytes) samples = [] // Started again.
        samples.push({ time, bytes })
        while (samples.length > 1 && samples[1].time <= time - WINDOW) samples.shift()
      },
      read(now, total) {
        const last = samples[samples.length - 1]
        if (!last) return {}
        // The newest sample that is a whole window old, or the oldest there is.
        const from = samples.findLast(s => s.time <= now - WINDOW) ?? samples[0]
        const elapsed = now - from.time
        if (elapsed < ENOUGH || last.bytes <= from.bytes) return {}
        const speed = (last.bytes - from.bytes) / elapsed * 1000
        return { speed, left: (total - last.bytes) / speed }
      }
    }
  }

  /** A file and its ZIP are both held at once. `blocker` is the file a smaller ZIP size can't help with. */
  function spaceNeeded(part, free) {
    const biggest = part.reduce((a, b) => b.size > a.size ? b : a)
    return {
      need: 2 * part.reduce((sum, i) => sum + i.size, 0),
      blocker: 2 * biggest.size > free ? biggest : null
    }
  }

  const api = { meter, spaceNeeded }
  root.NookProgress = api
  if (typeof module !== 'undefined') module.exports = api
})(globalThis)

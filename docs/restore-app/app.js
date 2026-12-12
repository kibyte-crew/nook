/* The Download backup page. Nothing here sends anything anywhere except reads from Google Drive. */
(function () {
  const CLIENT_ID = '1087532352524-nvhgg7hqs44pqjq5vftjo8qoqc1q0sqt.apps.googleusercontent.com'
  const SCOPE = 'https://www.googleapis.com/auth/drive.appdata'
  const FOLDER = 'nook-restore'
  const GB = 1024 ** 3
  const MIN_PASSWORD = 8
  const RENEW_UNDER = 30 * 60_000 // A part started with less than this left renews first.
  const $ = id => document.getElementById(id)

  const REASONS = {
    network: 'The connection dropped. Check it and try again.',
    checksum: 'A file arrived damaged several times. Try again.',
    space: 'Not enough free space in this browser. Choose a smaller ZIP size.',
    storage: "This browser can't store files here. Open the page in an up-to-date browser, not a private window.",
    other: 'Something went wrong. Try again.'
  }

  const session = NookSession.create(() => sessionStorage)
  let token = ''
  let waiting = [] // Those waiting for a new token.
  let tokenClient
  let library // { items, albums, links, missing }
  let plan // { parts, albums, password, date }
  let job // { index, worker, lock }
  let saved // { index, url, name }

  function say(text, bad) {
    $('message').textContent = text || ''
    $('message').classList.toggle('is-bad', !!bad)
    $('message').hidden = !text && !waiting.length
    // While something waits for a new token, the way to get one stays on screen.
    if (waiting.length) {
      const button = element('button', 'Sign in again')
      button.className = 'btn btn--sm btn--primary'
      button.type = 'button'
      button.onclick = askForToken
      $('message').append(' ', button)
    }
  }

  function show(id) {
    for (const each of ['signin', 'form', 'parts']) $(each).hidden = each !== id
  }

  const element = (tag, text) => Object.assign(document.createElement(tag), { textContent: text ?? '' })

  const size = bytes => bytes >= GB ? `${(bytes / GB).toFixed(1)} GB` : `${Math.max(1, Math.round(bytes / 1024 ** 2))} MB`

  const count = n => `${n} ${n === 1 ? 'item' : 'items'}`

  /* ---- sign-in ---- */

  /** Must be called from a tap, or the browser blocks Google's window. */
  function askForToken() {
    if (!window.google?.accounts) return say("Google sign-in didn't load. Check your connection and reload.", true)
    tokenClient ??= google.accounts.oauth2.initTokenClient({
      client_id: CLIENT_ID,
      scope: SCOPE,
      error_callback: () => {
        // Closing an early renewal is fine: the part carries on with the sign-in it has.
        if (job && !waiting.length) return
        say("Sign-in didn't finish. Try again, in a normal browser window.", true)
      },
      callback: answer => {
        if (!answer.access_token || !google.accounts.oauth2.hasGrantedAllScopes(answer, SCOPE)) {
          return say('Nook needs access to its own Drive folder to read your backup.', true)
        }
        token = answer.access_token
        session.save(token, answer.expires_in)
        $('signout').hidden = false
        job?.worker?.postMessage({ type: 'token', token })
        const resume = waiting
        waiting = []
        say('')
        if (resume.length) resume.forEach(done => done())
        else if (!library) load()
      }
    })
    // A first sign-in offers the choice of account; renewing carries on with the same one.
    tokenClient.requestAccessToken({ prompt: library ? '' : 'select_account' })
  }

  /** The hour is up: ask for a tap, then carry on where we were. */
  function needToken(resume) {
    session.clear()
    waiting.push(resume)
    say('Your sign-in ran out.')
  }

  /**
   * Forgets the sign-in here. It is deliberately not revoked: that would also end the access Nook on the
   * phone uses to back up.
   */
  async function signOut() {
    session.clear()
    job?.worker?.terminate()
    await clearStorage()
    location.reload()
  }

  /* ---- what's in the backup ---- */

  function showStats(items, albums, copy) {
    const { photos, videos, bytes, first, last } = NookPlan.stats(items)
    const saved = new Date(NookPlan.savedAt(copy.name))
    const month = time => new Date(time).toLocaleDateString(undefined, { month: 'short', year: 'numeric' })
    $('stat-photos').textContent = photos
    $('stat-videos').textContent = videos
    $('stat-size').textContent = bytes ? size(bytes) : '0 MB'
    $('stat-saved').replaceChildren(
      saved.toLocaleDateString(undefined, { day: 'numeric', month: 'short' }),
      element('small', saved.toLocaleTimeString(undefined, { hour: '2-digit', minute: '2-digit' })))
    const range = !items.length ? ''
      : month(first) === month(last) ? `taken ${month(first)}` : `taken ${month(first)} – ${month(last)}`
    $('stat-more').textContent = [`${albums.length} ${albums.length === 1 ? 'album' : 'albums'}`, range]
      .filter(Boolean).join(' · ')
    $('stats').hidden = false
  }

  /* ---- reading the backup ---- */

  async function openDatabase(drive, copy) {
    let chunks = []
    await drive.download(copy.id, c => chunks.push(c), () => { chunks = [] })
    const unpacked = new Blob(chunks).stream().pipeThrough(new DecompressionStream('gzip'))
    const bytes = new Uint8Array(await new Response(unpacked).arrayBuffer())
    const SQL = await initSqlJs({ locateFile: file => `vendor/${file}` })
    const db = new SQL.Database(bytes)
    try {
      return NookLibrary.read(db)
    } finally {
      db.close()
    }
  }

  async function load() {
    $('signin-button').disabled = true
    say('Reading your backup…')
    try {
      const drive = NookDrive.create({
        getToken: () => token,
        renewToken: () => new Promise(needToken)
      })
      const files = await drive.listAll()
      const copies = NookLibrary.snapshots(files)
      if (!copies.length) return say('No Nook backup was found in this account.', true)
      let found, used
      for (const copy of copies) {
        try {
          found = await openDatabase(drive, copy)
          used = copy
          break
        } catch (error) {
          if (error.kind) throw error // Not the copy's fault.
        }
      }
      if (!found) return say("The backup's database couldn't be read.", true)
      const { items, missing } = NookPlan.matchItems(found.rows, files)
      showStats(items, found.albums, used)
      library = { items, missing, albums: found.albums, links: found.links }
      if (!items.length) {
        library = undefined
        return say('Your backup has no photos or videos yet. Let Nook finish backing up, then try again.', true)
      }
      showForm()
    } catch (error) {
      say(error.kind === 'network' ? REASONS.network : "Google Drive couldn't be read. Try again.", true)
    } finally {
      $('signin-button').disabled = false
    }
  }

  function showForm() {
    say(library.missing
      ? `${count(library.missing)} in your library ${library.missing === 1 ? "isn't" : "aren't"} in the backup and can't be downloaded.`
      : '')
    show('form')
    check()
  }

  /* ---- the form ---- */

  function check() {
    const password = $('password').value
    const confirm = $('confirm').value
    const problem = password && password.length < MIN_PASSWORD ? `Use at least ${MIN_PASSWORD} characters`
      : confirm && confirm !== password ? "The two passwords don't match" : ''
    $('password-hint').textContent = problem ||
      "Never saved. If you forget it, the ZIP files can't be opened."
    $('password-hint').classList.toggle('is-bad', !!problem)
    $('start').disabled = !(password.length >= MIN_PASSWORD && confirm === password)
  }

  function makeParts(event) {
    event.preventDefault()
    if ($('start').disabled) return
    const date = new Date()
    const parts = NookPlan.splitParts(library.items, Number($('split').value) * GB)
    plan = { parts, date, password: $('password').value, albums: NookPlan.albumsJson(parts, library.links, date) }
    const total = parts.flat().reduce((sum, i) => sum + i.size, 0)
    $('summary').textContent = `${parts.length} ${parts.length === 1 ? 'part' : 'parts'} · ${size(total)}`
    $('list').replaceChildren(...parts.map(partRow))
    say('')
    show('parts')
  }

  /* ---- parts ---- */

  const partSize = index => plan.parts[index].reduce((sum, i) => sum + i.size, 0)

  function partRow(part, index) {
    const row = element('li')
    row.className = 'part'
    const text = element('div', `Part ${index + 1} · ${size(partSize(index))}`)
    text.append(element('small', count(part.length)))
    const button = element('button', 'Download')
    button.type = 'button'
    button.className = 'btn btn--sm btn--primary'
    button.onclick = () => press(index)
    const bar = Object.assign(document.createElement('progress'), { max: 1, hidden: true })
    const detail = element('small')
    detail.className = 'detail'
    row.append(text, button, bar, detail)
    return row
  }

  /** One row's button, note, bar and the line under it. */
  function mark(index, label, note, progress, detail) {
    const row = $('list').children[index]
    row.querySelector('button').textContent = label
    row.querySelector('small').textContent = note ?? count(plan.parts[index].length)
    const bar = row.querySelector('progress')
    bar.hidden = progress === undefined
    if (progress !== undefined) bar.value = progress
    row.querySelector('.detail').textContent = detail ?? ''
  }

  const DOING = {
    download: p => `Downloading file ${p.file} of ${p.files}`,
    retry: () => 'Connection lost, retrying… Unfinished files start again.',
    zip: p => `Adding file ${p.file} of ${p.files} to the ZIP`,
    finish: () => 'Finishing the ZIP…'
  }

  const rate = speed => speed >= 1024 ** 2 ? `${(speed / 1024 ** 2).toFixed(1)} MB/s`
    : `${Math.max(1, Math.round(speed / 1024))} KB/s`

  function timeLeft(seconds) {
    if (seconds < 60) return 'less than a minute left'
    const minutes = Math.round(seconds / 60)
    return minutes < 60 ? `${minutes} min left` : `${Math.floor(minutes / 60)} h ${minutes % 60} min left`
  }

  /** Called for each message and every second, so the speed falls when nothing arrives. */
  function drawProgress() {
    const p = job?.progress
    if (!p) return
    const done = p.total ? p.bytes / p.total : 0
    const { speed, left } = p.phase === 'download' ? job.meter.read(Date.now(), p.total) : {}
    const detail = [
      `${p.bytes ? size(p.bytes) : '0 MB'} of ${size(p.total)}`,
      speed && rate(speed),
      speed && timeLeft(left),
      `${Math.floor(done * 100)}%`
    ].filter(Boolean).join(' · ')
    mark(job.index, 'Cancel', DOING[p.phase](p), done, detail)
  }

  async function spaceMessage(index) {
    const { quota, usage } = await navigator.storage?.estimate?.() ?? {}
    if (!quota) return REASONS.space
    const free = Math.max(0, quota - usage)
    const { need, blocker } = NookProgress.spaceNeeded(plan.parts[index], free)
    const start = need > free
      ? `Part ${index + 1} needs about ${size(need)} free and this browser has ${size(free)}.`
      : `The browser ran out of space. Part ${index + 1} needs about ${size(need)} free.`
    if (!blocker) return `${start} Free up space, or press Change options and choose a smaller ZIP size.`
    const taken = new Date(blocker.taken).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' })
    const name = NookPlan.entryPath(blocker).split('/').pop()
    return `${start} The ${size(blocker.size)} ${blocker.kind === 'VIDEO' ? 'video' : 'photo'} from ${taken} ` +
      `(${name}) is too big for it, so a smaller ZIP size won't help. Free up space on this device, or use a computer.`
  }

  /** While one part is being made, only its own Cancel works. */
  function lockOthers(index) {
    ;[...$('list').children].forEach((row, i) => {
      row.querySelector('button').disabled = index !== undefined && i !== index
    })
    $('back').disabled = index !== undefined
  }

  /** Removes temporary files. `keep` is a finished ZIP the browser may still be copying to Downloads. */
  async function clearStorage(keep) {
    if (!keep) forget()
    try {
      const root = await navigator.storage.getDirectory()
      const folder = await root.getDirectoryHandle(FOLDER)
      for await (const name of folder.keys()) {
        if (name !== keep) await folder.removeEntry(name).catch(() => {}) // Another tab may be using it.
      }
    } catch {
      // Nothing there, or no storage.
    }
  }

  function forget() {
    if (saved) URL.revokeObjectURL(saved.url)
    saved = undefined
  }

  function press(index) {
    if (job) return finish(index, 'Download', undefined)
    if (saved?.index === index) return offer()
    start(index)
    // Now, while this is still a tap, or the browser would block Google's window.
    if (session.left() < RENEW_UNDER) askForToken()
  }

  async function start(index) {
    say('')
    job = { index, meter: NookProgress.meter() }
    lockOthers(index)
    mark(index, 'Cancel', 'Starting…', 0)
    if (saved?.release) {
      mark(saved.index, 'Download again', 'Saved')
      forget()
    }
    await clearStorage(saved?.name)
    const { quota, usage } = await navigator.storage?.estimate?.() ?? {}
    if (job?.index !== index) return // Cancelled meanwhile.
    if (quota && quota - usage < partSize(index) * 2) {
      if (!saved) {
        const why = await spaceMessage(index)
        return job?.index === index && finish(index, 'Try again', why)
      }
      saved.release = true // The next try may remove it.
      return finish(index, 'Try again',
        `Not enough space. Wait until Part ${saved.index + 1} has finished saving, then try again.`)
    }

    const worker = job.worker = new Worker('restore-app/zip-worker.js?v=4')
    worker.onerror = () => finish(index, 'Try again', REASONS.other)
    job.timer = setInterval(drawProgress, 1000)
    worker.onmessage = async ({ data }) => {
      if (job?.worker !== worker) return // Cancelled meanwhile.
      if (data.type === 'progress') {
        job.progress = data
        job.meter.add(Date.now(), data.bytes)
        drawProgress()
      } else if (data.type === 'need-token') {
        needToken(() => worker.postMessage({ type: 'token', token }))
      } else if (data.type === 'done') {
        ready(index, data.name)
      } else if (data.type === 'failed') {
        const why = data.reason === 'space' ? await spaceMessage(index) : REASONS[data.reason] ?? REASONS.other
        if (job?.worker === worker) finish(index, 'Try again', why)
      }
    }
    worker.postMessage({
      type: 'build', part: plan.parts[index], albums: plan.albums, password: plan.password,
      name: NookPlan.partName(plan.date, index), token
    })
    const lock = await navigator.wakeLock?.request('screen').catch(() => undefined)
    if (job?.worker === worker) job.lock = lock
    else lock?.release()
  }

  function finish(index, label, note) {
    clearInterval(job?.timer)
    job?.worker?.terminate()
    job?.lock?.release()
    job = undefined
    waiting = []
    say('')
    lockOthers()
    mark(index, label, note)
    if (!saved) clearStorage()
  }

  async function ready(index, name) {
    try {
      const root = await navigator.storage.getDirectory()
      const folder = await root.getDirectoryHandle(FOLDER)
      const file = await (await folder.getFileHandle(name)).getFile()
      if (saved) {
        mark(saved.index, 'Download again', 'Saved')
        forget()
      }
      saved = { index, name, url: URL.createObjectURL(file) }
      await clearStorage(name)
    } catch {
      return finish(index, 'Try again', REASONS.storage)
    }
    finish(index, 'Save again', 'Sent to your downloads')
    offer()
  }

  function offer() {
    const link = Object.assign(document.createElement('a'), { href: saved.url, download: saved.name })
    document.body.append(link)
    link.click()
    link.remove()
  }

  async function back() {
    await clearStorage()
    plan = undefined
    showForm()
  }

  $('split').value = matchMedia('(pointer: coarse)').matches ? '1' : '2'
  $('signin-button').onclick = askForToken
  $('signout').onclick = signOut
  $('form').oninput = check
  $('form').onchange = check
  $('form').onsubmit = makeParts
  $('back').onclick = back
  if (!window.DecompressionStream || !navigator.storage?.getDirectory) {
    say(REASONS.storage, true)
    $('signin-button').disabled = true
  }
  const cleared = clearStorage()
  token = session.restore()
  if (token && !$('signin-button').disabled) {
    $('signout').hidden = false
    cleared.then(load)
  }
})()

/* Builds one part off the main thread, into the browser's private storage. */
// After changing any script or style of this page, raise every ?v= (web-tests/versions.test.js checks they match).
importScripts('../vendor/zip.min.js?v=4', '../vendor/spark-md5.min.js?v=4', 'plan.js?v=4', 'zip-part.js?v=4', 'drive.js?v=4',
  'build-part.js?v=4')

const FOLDER = 'nook-restore'
let token = ''
let tokenArrived = null

function renewToken() {
  postMessage({ type: 'need-token' })
  return new Promise(done => { tokenArrived = done })
}

async function openStore() {
  const root = await navigator.storage.getDirectory()
  const folder = await root.getDirectoryHandle(FOLDER, { create: true })
  return {
    async create(name) {
      const handle = await folder.getFileHandle(name, { create: true })
      let access = await handle.createSyncAccessHandle()
      let at = 0
      access.truncate(0)
      const close = () => {
        if (!access) return
        access.flush()
        access.close()
        access = null
      }
      return {
        write(chunk) {
          const written = access.write(chunk, { at })
          if (written !== chunk.byteLength) throw new DOMException('full', 'QuotaExceededError')
          at += written
        },
        truncate() {
          access.truncate(0)
          at = 0
        },
        async finish() {
          close()
          return handle.getFile()
        },
        async remove() {
          try { close() } catch { access = null }
          await folder.removeEntry(name).catch(() => {})
        }
      }
    }
  }
}

async function build({ part, name, password, albums }) {
  let store
  try {
    if (!self.FileSystemFileHandle?.prototype.createSyncAccessHandle) throw new Error('no storage')
    store = await openStore()
  } catch {
    postMessage({ type: 'failed', reason: 'storage' })
    return
  }
  const drive = NookDrive.create({ getToken: () => token, renewToken })
  let shown = 0
  let last = ''
  try {
    await NookBuild.buildPart({
      items: part, albums, name, password, drive, store, Md5: SparkMD5.ArrayBuffer,
      wasmURI: new URL('../vendor/zip-module.wasm', location.href).href,
      onProgress: (bytes, total, state) => {
        const now = `${state.phase} ${state.file}`
        if (now === last && Date.now() - shown < 200) return
        last = now
        shown = Date.now()
        postMessage({ type: 'progress', bytes, total, ...state })
      }
    })
    postMessage({ type: 'done', name })
  } catch (error) {
    postMessage({ type: 'failed', reason: error.reason ?? 'other' })
  }
}

onmessage = ({ data }) => {
  token = data.token
  if (data.type === 'build') build(data)
  else tokenArrived?.()
}

/* One part: an AES-256 ZIP with nothing compressed, as the app writes them. */
(function (root) {
  function open(zipLib, sink, password, wasmURI) {
    zipLib.configure({ useWebWorkers: false, wasmURI })
    const writer = new zipLib.ZipWriter(sink, { password, encryptionStrength: 3, level: 0 })
    return {
      add: (path, blob, date) => writer.add(path, blob.stream(), { lastModDate: date, zip64: blob.size >= 0xFFFF0000 || undefined }),
      close: () => writer.close()
    }
  }

  const api = { open }
  root.NookZip = api
  if (typeof module !== 'undefined') module.exports = api
})(globalThis)

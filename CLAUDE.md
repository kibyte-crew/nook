# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Nook: a private photo and video vault for Android 11+ (minSdk 30), published by KiByte Crew. Media is copied into
app-internal storage, locked behind a PIN, and optionally backed up to the user's own Google Drive `appDataFolder`.
No Nook server, no analytics, no third-party SDKs. Kotlin, Compose, Hilt, Room, WorkManager, Media3, Coil, OkHttp.
Version 0.4.x, early software. Application id `io.github.kibyte_crew.nook` (the package uses an underscore, from the
GitHub org `kibyte-crew`).

## Commands

JDK 17 and the Android SDK are required. Gradle config cache and build cache are on.

```sh
./gradlew assembleDebug                                   # APK in app/build/outputs/apk/debug/
./gradlew ktlintFormat                                    # auto-fix style
./gradlew ktlintCheck detekt lint testDebugUnitTest       # the full check; same as CI and the PR template
./gradlew :data:testDebugUnitTest --tests "*.PinManagerTest"          # one test class
./gradlew :data:testDebugUnitTest --tests "*.PinManagerTest.someName" # one test method
```

- CI (`.github/workflows/pr-checks.yml`) runs `ktlintCheck detekt lint`, then `testDebugUnitTest`, then `assembleDebug`.
- Unit tests are JVM tests (JUnit + Robolectric where Android classes are needed). `app/src/androidTest` only holds
  `HiltTestRunner`; there are no instrumented tests to run.
- Releases: bump `versionMajor/Minor/Patch` in `app/build.gradle.kts` (versionCode = major*10000 + minor*100 + patch),
  then push a matching `vX.Y.Z` tag. `release.yml` refuses a tag that doesn't match, signs with secrets, and opens a
  *draft* release. Local release builds are unsigned.
- Style: ktlint `android_studio`, 120 columns (`.editorconfig`). detekt builds on defaults with complexity rules relaxed
  (`config/detekt/detekt.yml`). detekt is pinned to Kotlin 2.0.21 in the root `build.gradle.kts` on purpose, so don't
  "fix" that. Dependency versions live in `gradle/libs.versions.toml`.

## Modules and the big picture

`:app` → `:data` and `:media` → `:data`. `:data` depends on neither.

- **`:data`** is the core and is almost pure Kotlin logic behind Hilt: Room DB, DataStore settings, `VaultFiles`,
  security, repositories, the Drive client, export, update check. It declares the interfaces for media work
  (`data/media/MediaContracts.kt`: `PhotoProcessor`, `VideoProcessor`, `ThumbnailGenerator`, `MediaMetadataReader`).
- **`:media`** only implements those interfaces (`Android*` classes), bound in `MediaModule`. Add new media behavior
  as an interface in `:data`, implementation in `:media`.
- **`:app`** is Compose UI, navigation (`navigation/NookRoot.kt`, `Routes.kt`), ViewModels per screen under `ui/<feature>/`,
  WorkManager workers (`processing/`, `backup/`, `update/`), `Disguise`, and `NookApplication`, which wires app-wide
  reactions (auto-lock, processing trigger, backup scheduling) as flows collected on an app scope.
- Time, dispatchers and logging are injected (`Clock`, `AppDispatchers`, `Logger` in `data/common`). Use them instead of
  `System.currentTimeMillis`/`Dispatchers.*`/`Log` so code stays testable. `Fakes.kt` and `ItemFixtures.kt` in
  `data/src/test` are the shared test doubles.

### Item state model

An `Item` has four independent state dimensions (`data/model/States.kt`): `ProcessingState`, `BackupState`,
`Residency` (`LOCAL_FULL` / `THUMB_ONLY` / `CACHED`), `Lifecycle` (`ACTIVE` / `TRASHED` / `PURGE_PENDING` / `PURGED`).
Enum names are persisted in Room: never rename one, only append. Room has no CHECK constraints, so every write path
must pass `ItemInvariants.requireValid`. Example rules: `THUMB_ONLY` and `CACHED` require `BACKED_UP`; nothing uploads
before processing is terminal.

### Pipeline

1. **Import** (`ImportRepository`, `ImportSource`): streams the source into `staging/` while computing SHA-256 and MD5 in
   one pass (dedupe by hash), then commits by atomic rename. Never write final files any other way.
2. **Processing** (`ProcessingRepository`, `ProcessingWorker`): photos → WebP, videos → 1080p only if it saves real
   space, thumbnails. Videos need a foreground service, which Android only allows while Nook is in front, so video work
   waits until the app is opened. Gated by battery (`BatteryMonitor`) and heat. `NookApplication` enqueues it when
   unprocessed items exist and the battery allows.
3. **Backup** (`BackupRepository`, `BackupWorker`): uploads one file at a time, resumable, verified against checksum,
   then marks `BACKED_UP`. Also uploads thumbnail packs (`ThumbPacks`) and gzipped DB snapshots (`LibrarySnapshot`,
   keeps 3). `DeviceClaim` stops two phones writing to the same Drive library. `FreeUpSpace` deletes local full files
   only once Drive holds a verified copy (→ `THUMB_ONLY`); opening such an item fetches it into `cacheDir/remote-cache`
   (`CACHED`). `RestoreRepository` rebuilds the library from Drive using `appProperties` on each file, so Drive naming
   in `DriveLayout` is a compatibility contract. Only the `data/drive` package makes Drive HTTP calls.
4. **Export** (`ExportRunner`): AES-256 password ZIP (zip4j) to a user-chosen folder; the password is never stored.

### Storage layout

Everything is in `filesDir/vault/{media,originals,thumbs,staging}` (documented in `VaultFiles`), plus
`cacheDir/{remote-cache,share}`. Nothing goes to shared storage or MediaStore except an explicit user save.
Room DB `nook.db` is at version 3 (auto-migrations 1→2→3); schemas are exported to `data/schemas/` and committed.

### Security and lock model

- `AppLock` is a pure state machine; it starts locked every process start. Locks when the last activity stops or the
  screen goes off (`NookApplication.registerAutoLock`, deliberately not `ProcessLifecycleOwner`, which reports
  background too late). Before launching any system picker, share sheet, SAF chooser, delete dialog, permission request,
  device auth or Google sign-in, call `appLock.beginExternalFlow(...)` and `endExternalFlow()` on result, or leaving
  Nook will lock it. Exemptions expire after 5 minutes.
- `PinManager` / `PinHasher` (HMAC via Android Keystore `KeystoreMacProvider`) / `LockoutPolicy` (growing delays).
  A second PIN opens a **decoy vault**; `VaultSpace` holds in-memory which vault is open. The decoy is excluded from
  backups and nothing persistent may reveal that one exists.
- `FLAG_SECURE` is applied via `applySecureWindow` unless the user allows screenshots (debug builds expose a switch).
- Files are not encrypted by Nook itself; this is documented in `SECURITY.md`. Don't claim otherwise in UI or docs.
- **Face recognition** (off by default, real vault only): `data/faces` holds grouping, the model store and
  `FaceScanner`; `AndroidFaceEngine` in `:media` runs YuNet and SFace on LiteRT (arm64-v8a only). Models are not
  bundled: they come from the `nook-faces-v1` release of `kibyte-crew/kibyte-models`, pinned by SHA-256 in `ModelManifest`. Photos are
  scanned from full-size files, never thumbnails. Face data is unencrypted and is in the Drive snapshot.
- **Disguise**: the launcher entry is one of several `activity-alias` entries in the manifest; Android's enabled-state
  is the only storage (`disguise/Disguise.kt`). The icon follows the accent colour via per-accent aliases and is only
  swapped once Nook is backgrounded, because changing it restarts the app. `launcherMissing`/`repairLauncher` guard
  against ending up with no enabled launcher entry after an update. Be careful editing aliases in the manifest.

### Build variants

Debug is a separate app (`.debug` suffix, "Nook Debug"): own vault, and `GOOGLE_WEB_CLIENT_ID` is blank so Drive backup
is unreachable and can never touch the real backup. The client id for release comes from git-ignored
`oauth.properties` (`standard.webClientId`) or env `STANDARD_WEBCLIENTID`. Release builds use R8 and strip `Log.d/i`.

## UI conventions ("Volt" design)

Near-black background, six user-selectable accent colours (lime default; the destructive
and warning colours never change), no light mode, no theme/font settings. Headings are Barlow Condensed ExtraBold and
labels JetBrains Mono, both applied as uppercase **at draw time**, so `strings.xml` stays in sentence case. Shared
building blocks live in `ui/designsystem/` (sheets, menus, floating tab bar, media grid, drag-select, etc.). Reuse
them, and keep every bottom sheet, menu and viewer bar visually consistent rather than adding one-off variants. Motion is
180–260 ms and must honour the system "remove animations" setting. Text must not clip at the largest font size. User-facing
strings go in `strings.xml`, short and plain.

## Rules that protect users (from CONTRIBUTING.md; non-negotiable)

- Never log file names, paths, locations, tokens, account details or item metadata. `Logger.w/e` deliberately logs only
  the exception class.
- No analytics, ads or crash reporters. A new network destination needs the privacy policy changed in the same
  release. Don't add permissions Nook doesn't clearly need.
- A Room schema change needs a migration **and** the new schema JSON committed under `data/schemas`.
- Never commit keystores, `oauth.properties`, `google-services.json` or secrets. Never delete the Google Cloud project
  behind a release.
- Use only sample photos in anything attached to issues or PRs.

## Working agreements with this user

- **Never commit or push planning docs** (specs, designs, implementation plans), even if a skill says to. Write them in
  `design/`; `design/*.md` is git-ignored. Don't `git add -f` them. `docs/` is the public website, so none go there.
- **Do not commit or push unless explicitly asked**, even if a skill or plan says to commit. When asked to commit, commit
  directly to `main`; no feature branches (project is early). Commit style: short present-tense summary line.
- For redesign-style work the user likes seeing multiple mockup options (HTML under `design/`) and picking before
  anything is built. Mockups are previews, and a written spec wins where they differ.
- The name "Kibyte" comes from Ki in Dragon Ball Z. This is background only; leave it out of designs and copy.

## Other things in the repo

- `docs/` is the public website (GitHub Pages, plain HTML/CSS/JS plus bundled fonts and screenshots), including the
  privacy policy and terms. Update it, and the README, when user-visible behavior or data handling changes.
- `plan/` (git-ignored, local only) holds the original pre-code planning specs (architecture, data model, sync, security, decision log). They are
  useful for intent, but the code is the source of truth where they differ (for example the Drive client is now built).
- `.superpowers/` and `.claude/settings.local.json` are local tooling state; don't commit them.

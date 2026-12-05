# Nook

A private photo and video vault for Android 11+, by KiByte Crew.

**Status: early development.** The local vault works. Google Drive backup is not built yet, so anything
you add exists only on that phone: uninstalling Nook or resetting the phone deletes it.

## What works today

- 6-digit PIN with increasing delays after wrong attempts, plus your screen lock or biometrics
- Auto-lock when you leave the app or the screen turns off, at once or after a delay you choose; screenshots are blocked unless you allow them
- Import from the system photo picker or the share sheet, with duplicate detection
- Photo viewer with zoom, video playback, details
- Albums and Trash

Planned: media compression, Google Drive backup and restore, sharing and export.

## Build

Requires JDK 17 and the Android SDK.

```sh
./gradlew assembleStandardDebug   # "Nook"
./gradlew assembleCloneDebug      # "Nook Clone", installs alongside
```

Google sign-in client IDs will be read from a git-ignored `oauth.properties` file
(`standard.webClientId`, `clone.webClientId`). Nothing needs them yet.

## Layout

| Module | Contents |
|---|---|
| `:app` | Compose UI, navigation, share receiver |
| `:data` | Database, file storage, security, repositories (no UI) |
| `:media` | Thumbnails and metadata |

See [CONTRIBUTING.md](CONTRIBUTING.md), [SECURITY.md](SECURITY.md) and the
[privacy policy](https://kibyte-crew.github.io/nook/privacy). Licensed under the [MIT License](LICENSE).

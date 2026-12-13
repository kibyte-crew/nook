<div align="center">

<img src="docs/logo.png" alt="Nook" width="120" height="120">

# Nook

**A private photo and video vault for Android.**<br>
Hidden from your gallery and every other app, locked behind a PIN, and backed up to a folder in your own Google Drive that only Nook can open.

[![Latest release](https://img.shields.io/github/v/release/kibyte-crew/nook?label=release&color=d4ff3f)](https://github.com/kibyte-crew/nook/releases/latest)
[![PR checks](https://github.com/kibyte-crew/nook/actions/workflows/pr-checks.yml/badge.svg)](https://github.com/kibyte-crew/nook/actions/workflows/pr-checks.yml)
[![License: MIT](https://img.shields.io/github/license/kibyte-crew/nook?color=33332f)](LICENSE)
![Android 11+](https://img.shields.io/badge/Android-11%2B-3ddc84)

[Website](https://kibyte-crew.github.io/nook/) ·
[Download](https://github.com/kibyte-crew/nook/releases/latest) ·
[Privacy policy](https://kibyte-crew.github.io/nook/privacy) ·
[Report a bug](https://github.com/kibyte-crew/nook/issues/new/choose)

</div>

---

> **Early software.** It works, but back up anything you can't replace, and keep
> Drive backup on. If you uninstall Nook before a photo is backed up, that photo is gone.

## Screenshots

<p align="center">
  <img src="docs/img/lock.png" alt="Lock screen" width="190">
  <img src="docs/img/library.jpg" alt="Library" width="190">
  <img src="docs/img/viewer.jpg" alt="Viewer" width="190">
  <img src="docs/img/albums.jpg" alt="Albums" width="190">
  <img src="docs/img/settings.png" alt="Settings" width="190">
</p>

## Why Nook

Android galleries show everything to everything. Nook copies the photos and videos you choose into its
own private storage, where other apps and your gallery can't see them, and puts them behind a PIN.

- **No Nook account and no Nook server.** Your backup goes from your phone straight to your own Google Drive.
- **No ads, analytics, crash reporters or third-party SDKs.** Nook talks to Google (sign-in and Drive, only if
  you turn backup on) and to GitHub: when you tap *Check for updates* or turn on update notifications, and to download
  the face models if you turn face recognition on. Nobody else.
- **Open source.** Read every line, build it yourself, and verify the release you install.

## Features

| | |
|---|---|
| **Lock** | 6-digit PIN with growing delays after wrong guesses, plus your screen lock or biometrics. Auto-locks when you leave. Screenshots and recent-apps previews are blocked unless you allow them. |
| **Decoy vault** | A second PIN opens a separate, harmless vault. It is left out of backups. |
| **Disguise** | Show Nook as Calculator, Notes, Device Health, System Tools, File Manager, Clock or Compass on your launcher and in other apps' share lists. The home screen icon follows your accent colour. |
| **Look** | A near-black design with six accent colours to choose from, lime by default. No themes to manage. |
| **Import** | From the system photo picker or the share sheet. Duplicates are spotted and skipped. |
| **Compression** | Photos become high-quality WebP at full resolution. Videos shrink to 1080p only when that saves real space. |
| **Albums** | Albums with covers, pinning, moving between albums, their own sort order and saving a whole album to the phone; favourites, a slideshow, highlights of past days at the top of the library, and a Trash you can recover from, with Undo. |
| **Viewer** | Zoom, a details sheet where you can correct a photo's date, and video with speed control, double-tap to skip, resume where you left off and saving a frame as a photo. |
| **Create** | Crop, straighten and rotate, or put 2 to 9 photos into a collage. Both save a new copy and leave your originals alone. |
| **Show mode** | Hand your phone over with only the photos you picked. Nothing else can be opened, shared or deleted, and leaving locks Nook. Needs a lock to be on; you can pin the screen too. |
| **Faces** | Off until you turn it on. Groups photos by person on the phone itself; name people, merge them and tag faces by hand, search for them, and see photos of several people together. Nook does not encrypt this data, on the phone or in your backup. |
| **Drive backup** | Resumable uploads into the hidden app-data folder of your own Google Drive, on a schedule you choose. Restore on a new phone, or [download it in a browser](https://kibyte-crew.github.io/nook/restore) as password-protected ZIP files. |
| **Free up space** | Once Drive holds a verified copy, clear full files from the phone and keep thumbnails. Opening an item downloads it again. |
| **Lend** | Put a temporary copy in your gallery to upload somewhere, with a countdown. Nook removes it after 10 minutes. |
| **Export** | AES-256 password-protected ZIP files saved to a folder you pick. The password is asked every time and never stored. |
| **Stats** | Tap the vault card in *Settings* to see where the space goes, what compression saved, backup progress and a timeline of your photos and videos. Worked out on the phone from what Nook already stores. |
| **Updates** | *Settings → About → Check for updates* asks GitHub for the latest release when you tap it. *Tell me about new versions*, off by default, checks once a day and shows a notification. Nook never installs anything itself. |

## Install

Nook is distributed as an APK on GitHub, signed with the project's release key.

1. Download `nook-vX.Y.Z.apk` and `checksums.txt` from the [latest release](https://github.com/kibyte-crew/nook/releases/latest), on your phone.
2. Check the file is the one we published:
   ```sh
   sha256sum -c checksums.txt
   ```
   You can also compare the signing certificate. See [SECURITY.md](SECURITY.md#verifying-a-release).
3. Allow your browser or file manager to install unknown apps for this one install, open the APK, and set your PIN.

Update by installing the newer APK over the old one. Your vault is kept. Requires Android 11 or newer on a 64-bit ARM (arm64) phone.
Drive backup needs Google Play services for sign-in. Without them, Nook still works as a local vault and
you can use **Export** to keep a copy elsewhere.

## What Nook does not do

Nook keeps your media away from other apps and from anyone casually holding your phone. It does **not**
encrypt files itself: they rely on Android's app sandbox and device encryption, so a rooted or
compromised phone is outside what it can defend against. File encryption is planned. The full picture is
in [SECURITY.md](SECURITY.md) and on the [website](https://kibyte-crew.github.io/nook/#security).

## Build from source

You need JDK 17 and the Android SDK.

```sh
git clone https://github.com/kibyte-crew/nook.git
cd nook
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. Everything that works on the phone alone, such as the
vault, albums, compression and export, runs from this build.

A debug build is a separate app (`io.github.kibyte_crew.nook.debug`, shown as "Nook Debug"). It installs beside the
real Nook with its own vault and settings, and it has no Google sign-in or Drive backup, so it can never touch
the real app's backup.

### Drive backup in your own build

Google sign-in is tied to a signing key, so a build you make yourself needs its own Google Cloud setup:

1. In a Google Cloud project, enable the **Google Drive API** and configure the OAuth consent screen with
   the single scope `https://www.googleapis.com/auth/drive.appdata`.
2. Create an **Android** OAuth client with package name `io.github.kibyte_crew.nook` and the SHA-1 of the
   key you sign with (`keytool -list -v -keystore your.keystore -alias your-alias`). Debug builds have no
   sign-in, so build a release to try backup.
3. Create a **Web application** OAuth client and put its client ID in a git-ignored `oauth.properties`
   file in the repo root:
   ```properties
   standard.webClientId=your-web-client-id.apps.googleusercontent.com
   ```

Never commit `oauth.properties`, keystores or `google-services.json`.

### Checks

```sh
./gradlew ktlintCheck detekt lint testDebugUnitTest
```

## Project layout

| Module | Contents |
|---|---|
| `:app` | Jetpack Compose UI, navigation, share receiver, disguise and launcher icons, background work |
| `:data` | Room database, file storage, security (PIN, lockout), repositories, Drive client, export, update check |
| `:media` | Photo and video processing, thumbnails, metadata |
| `docs/` | The project website, published with GitHub Pages |

Built with Kotlin, Jetpack Compose, Hilt, Room, WorkManager, Media3, Coil and OkHttp.

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) and the
[code of conduct](CODE_OF_CONDUCT.md) first. Found a security problem? Report it privately, as described in
[SECURITY.md](SECURITY.md), not in a public issue.

## Credits and licence

Made by **KiByte Crew: Charged By Community**. Released under the [MIT License](LICENSE).

Type: Barlow Condensed and JetBrains Mono, both under the SIL Open Font License (texts in the app's *Settings → About*).

Nook is an independent project. Google and Google Drive are trademarks of Google LLC, and Nook is not
affiliated with or endorsed by Google.

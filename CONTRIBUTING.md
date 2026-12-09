# Contributing to Nook

Thanks for helping. Nook is a small project made by volunteers, so clear, focused contributions are the
easiest to review. By taking part you agree to follow the [code of conduct](CODE_OF_CONDUCT.md).

## Before you start

- **Bugs and ideas:** search the [issues](https://github.com/kibyte-crew/nook/issues) first, then open one
  using the forms. For anything bigger than a small fix, open an issue to talk it through before writing
  code, so nobody's time is wasted.
- **Security problems:** do not open a public issue. Follow [SECURITY.md](SECURITY.md).
- **Good first issues:** look for the [`good first issue`](https://github.com/kibyte-crew/nook/labels/good%20first%20issue)
  label.

## Set up

You need JDK 17 and the Android SDK.

```sh
git clone https://github.com/kibyte-crew/nook.git
cd nook
./gradlew assembleDebug
```

Everything that works on the phone alone runs from this build. Drive backup needs your own Google Cloud
client, which the [README](README.md#drive-backup-in-your-own-build) explains.

## Making a change

1. Fork the repo and branch from `main`.
2. Keep the pull request small and about one thing.
3. Run the checks before you push:

   ```sh
   ./gradlew ktlintFormat
   ./gradlew ktlintCheck detekt lint testDebugUnitTest
   ```

4. Try the change on a phone or emulator. Say in the pull request how you checked it.
5. Open the pull request and fill in the template. CI must pass. `main` needs a review before it merges.

Write commit messages as a short summary line in the present tense ("Add export progress"), followed by a
few sentences about why when it isn't obvious.

## Rules that protect users

These are not up for debate in a pull request, because breaking them would hurt people who trust Nook.

- Media stays in app-internal storage. Never write it to shared storage or MediaStore without an explicit
  user action.
- Never log file names, paths, locations, tokens, account details or item metadata.
- No analytics, ads, crash reporters or third-party telemetry. A new network destination needs an issue
  first, and the privacy policy changes in the same release.
- Never ask for a permission Nook doesn't clearly need.
- Never delete the Google Cloud project behind a release: users' backups live inside it.
- Never commit keystores, `oauth.properties`, `google-services.json` or any secret. If you commit one by
  accident, tell the maintainers straight away so it can be rotated.
- A Room schema change needs a migration and the new schema JSON under `data/schemas`.

## Code style

- Kotlin, formatted by ktlint and checked by detekt. `./gradlew ktlintFormat` fixes most things.
- Write the reason in a comment when the code does something surprising. Skip comments that repeat the code.
- User-facing text lives in `strings.xml`. Keep it short and plain, written from the user's side of the screen.

## Debug builds

A debug build is a separate app, `io.github.kibyte_crew.nook.debug`, named "Nook Debug". It installs beside the
real Nook without replacing it, and has its own vault and settings. It has no Google sign-in or Drive backup,
so it never touches the real app's backup.

Screenshots are blocked in every build. Debug builds have a switch under Settings to allow them. Use sample
photos, never personal ones, in anything you attach to an issue or pull request.

## Project layout

| Module | Contents |
|---|---|
| `:app` | Jetpack Compose UI, navigation, share receiver, disguise and launcher icons, background work |
| `:data` | Room database, file storage, security, repositories, Drive client, export, update check |
| `:media` | Photo and video processing, thumbnails, metadata |
| `docs/` | The project website, published with GitHub Pages |

## Releases

Maintainers publish releases by pushing a version tag. The workflow builds the app, signs the APK with
the project's key, and opens a draft release that a maintainer reviews and publishes. Contributors never
need the signing key.

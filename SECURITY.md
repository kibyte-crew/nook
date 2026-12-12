# Security policy

## Reporting a vulnerability

Please report vulnerabilities **privately** through
[GitHub's security advisories](https://github.com/kibyte-crew/nook/security/advisories/new), not in a
public issue, discussion or pull request. Don't include real photos or personal data.

Helpful details: the Nook version, your Android version and device, what you did, and what you saw. We will
read every report and reply as soon as we can. We are a small volunteer project, so we can't promise a
response time. Once a fix is released, we are happy to credit you if you want.

## Supported versions

Only the latest release receives security fixes. Update by installing the newer APK over the old one.

## What Nook does and doesn't protect against

Nook keeps media in app-internal storage behind a PIN, away from other apps and casual access to an
unlocked phone.

**Protects against**
- Other apps and galleries reading your media.
- Someone borrowing your unlocked phone: Nook needs your screen lock or biometrics and its own PIN, with
  growing delays after wrong guesses.
- Screenshots and recent-apps previews, unless you allow them.
- Android's own cloud backup and device-to-device transfer, which are turned off for Nook.
- Other apps reading your Drive backup: it sits in a hidden app-data folder that only Nook, meaning the app and
  its website's Download backup page, can open.

**Does not protect against**
- A rooted or compromised phone, or someone with ADB or forensic access.
- Files being readable if the phone's own storage is: Nook does **not** encrypt files itself, and relies on
  Android's app sandbox and device encryption. File encryption is planned.
- Anyone who gets the database or your Drive backup reading face data: with face recognition on, names, face
  pictures and face patterns are stored unencrypted.
- Google, which holds your backup in your Drive account under its own terms.
- Someone who can sign in to your Google account elsewhere and restore your backup, or download it from the
  Download backup page without your PIN.

## Verifying a release

Every release lists the SHA-256 of each APK in `checksums.txt`. Download both files and check:

```sh
sha256sum -c checksums.txt
```

Releases are signed with the project's release key. You can read the signing certificate from the APK with
`apksigner` from the Android SDK build tools:

```sh
apksigner verify --print-certs nook-vX.Y.Z.apk
```

The certificate's SHA-256 digest must be:

```
edec0816fcbfc39811867ca5b5140af5cace528edc6a9feccfb4be46e32c4f50
```

If it differs, don't install the file. Only download Nook from the
[official releases page](https://github.com/kibyte-crew/nook/releases).

## Scope

In scope: the Nook app and the code in this repository. Out of scope: Google's services, Android itself, and
problems that need a rooted or already-compromised phone.

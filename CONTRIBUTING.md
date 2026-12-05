# Contributing

1. Branch from `main` and keep pull requests small.
2. Before opening one, run:

   ```sh
   ./gradlew ktlintFormat
   ./gradlew ktlintCheck detekt lint testDebugUnitTest testStandardDebugUnitTest
   ```

## Rules that protect users

- Media stays in app-internal storage. Never write it to shared storage or MediaStore without an
  explicit user action.
- Never log file names, paths, locations, tokens or item metadata.
- No analytics, ads or third-party telemetry.
- Never delete the Google Cloud projects behind a release: users' backups live inside them.
- Never commit keystores, `oauth.properties` or `google-services.json`.

## Debug builds

Screenshots are blocked. Debug builds have a switch under Settings to allow them.

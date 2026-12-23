# Setup, configuration and signing

## Toolchain

| Tool | Version |
| --- | --- |
| Android Gradle Plugin | 8.13.2 |
| Gradle wrapper | 8.14.3 |
| Kotlin | 2.2.21 (Compose compiler plugin) |
| KSP | 2.3.4 |
| compileSdk / targetSdk / minSdk | 36 / 36 / 26 |
| JDK | 17 or newer (bytecode targets Java 17) |

All library versions are in `gradle/libs.versions.toml`.

## First build

1. Install the Android SDK (platform 36, build tools 36) and point `local.properties` at it:
   `sdk.dir=/path/to/Android/sdk` (Android Studio does this automatically).
2. `./gradlew :app:assembleDebug` builds a debug app (`com.zoozy.link.debug`, so it can sit next to a
   release install).
3. `./gradlew test` runs every test, including the Robolectric UI tests.

## Local configuration (never commit)

`local.properties` or Gradle properties (`-P` or `~/.gradle/gradle.properties`):

| Key | Purpose |
| --- | --- |
| `zoozy.playLicenseKey` | The app's Base64 RSA public key from Play Console. Enables the store; without it purchases are disabled and the UI says so. |
| `zoozy.purchaseVerifyUrl` | Optional HTTPS endpoint for server-side purchase verification (see [BILLING.md](BILLING.md)). |

Both are compiled into `BuildConfig`. The license key is a public key, but keep it out of Git anyway so forks
do not accidentally ship with it.

## Release signing

Create `keystore.properties` in the project root (ignored by Git):

```properties
storeFile=/absolute/path/to/zoozy-upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

When this file exists, the `release` build type is signed with it. Use Play App Signing: this keystore is
your *upload* key and Google holds the app signing key. Never commit `*.jks`, `*.keystore` or
`keystore.properties` (all are in `.gitignore`).

Create an upload key, for example:

```bash
keytool -genkeypair -v -keystore zoozy-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Build the bundle for Play with `./gradlew :app:bundleRelease`. Release builds are minified and resource-shrunk
with R8 (`app/proguard-rules.pro` keeps kotlinx.serialization serializers for saved games).

## Versioning

`versionCode` and `versionName` live in `app/build.gradle.kts`. Increase `versionCode` for every upload.

## Database changes

The schema is exported to `core/database/schemas/`. When an entity changes:

1. Increase `ZoozyDatabase.VERSION`.
2. Add a `Migration(old, new)` to `ZoozyDatabase.MIGRATIONS`.
3. Build once to export the new schema JSON and commit it.
4. `DatabaseSchemaTest` fails if a migration is missing.

Never add a destructive migration fallback: it would delete players' progress and purchases records.

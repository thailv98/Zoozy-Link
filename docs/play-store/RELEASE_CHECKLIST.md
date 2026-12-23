# Release checklist

Items marked ✅ are done in the repository. Items marked ☐ need to be done by the developer in their own
accounts; they cannot be completed from the codebase. This checklist does not claim the app is policy
compliant — Google reviews every release.

## In the code

- ✅ Application id `com.zoozy.link`, app name "Zoozy Link", `versionCode 1`, `versionName 1.0.0`
- ✅ targetSdk 36 (meets the current Play target API requirement at the time of writing), minSdk 26
- ✅ Adaptive launcher icon with monochrome layer (`app/src/main/res/mipmap-anydpi-v26`)
- ✅ Android 12+ splash screen via `core-splashscreen`
- ✅ Release build: R8 minify + resource shrinking, ProGuard rules for saved-game serialization
- ✅ Release signing reads `keystore.properties` (not in Git)
- ✅ No advertising SDKs, no ad code, no analytics (searched the whole project)
- ✅ Play Billing 8 with verification before granting, acknowledgement, consumption, restore, pending
  purchases, refund handling
- ✅ Store disabled (with an explanation) when no license key is configured
- ✅ Backup rules include progress and settings, exclude the regenerated audio cache
- ✅ Room schema exported; migration test guards future versions
- ✅ Unit, integration and Robolectric UI tests (`./gradlew test`)

## Before uploading

- ☐ Set `zoozy.playLicenseKey` in `local.properties` on the build machine (after the first upload, see
  [BILLING.md](../BILLING.md))
- ☐ Optional: deploy the verification server and set `zoozy.purchaseVerifyUrl`
- ☐ Create the upload keystore and `keystore.properties`; enroll in Play App Signing
- ☐ Bump `versionCode` / `versionName`
- ☐ `./gradlew test` and `./gradlew :app:lintRelease`
- ☐ `./gradlew :app:bundleRelease`; smoke test the release build on a physical device (min SDK 26 device and
  a recent one; small phone and tablet)
- ☐ Check TalkBack on Home, a level, and the Shop

## Play Console

- ☐ Create the app (Game, Free, declarations)
- ☐ Upload to the internal testing track first
- ☐ Create the six one-time products with ids from [BILLING.md](../BILLING.md) and set prices per country
- ☐ Add license testers and run the purchase test checklist
- ☐ Store listing: texts from [STORE_LISTING.md](STORE_LISTING.md), icon, feature graphic, screenshots
- ☐ Publish the privacy policy (template in [PRIVACY_POLICY.md](../PRIVACY_POLICY.md)) and add its URL
- ☐ Data safety form ([DATA_SAFETY.md](DATA_SAFETY.md))
- ☐ Content rating questionnaire ([CONTENT_RATING.md](CONTENT_RATING.md))
- ☐ Target audience and content; Ads declaration: no ads
- ☐ Countries, pricing and distribution
- ☐ Review pre-launch report (accessibility, crashes) from the testing track
- ☐ Promote to production with a staged rollout

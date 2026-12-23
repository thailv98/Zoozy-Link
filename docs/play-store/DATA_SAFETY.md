# Data safety form — answers prepared from the code

Prepared from the source of version 1.0.0. Re-check before every release if dependencies change. Google's
guidance: https://support.google.com/googleplay/android-developer/answer/10787469

## What was checked

- Dependencies (`gradle/libs.versions.toml`): AndroidX, Compose, Room, DataStore, kotlinx, Google Play
  Billing. No ads, analytics, crash reporting or attribution SDKs.
- Network use: only the Play Billing library, plus `RemoteVerifier` if `zoozy.purchaseVerifyUrl` is set.
- Permissions in the merged manifest: `INTERNET`, `VIBRATE`, plus `com.android.vending.BILLING` and
  `ACCESS_NETWORK_STATE` added by the Billing library.

## Data collection and security

| Question | Answer | Why |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | **Without a verification server: No.** With a verification server: Yes (see below) | All game data stays on the device. Data that Google Play Billing itself processes is Google's collection, not the developer's. |
| Is all user data encrypted in transit? | Yes | Play Billing uses TLS; the verification endpoint must be HTTPS. |
| Do you provide a way for users to request that their data be deleted? | Not applicable without a server (uninstalling deletes all data). With a server: provide a deletion contact. | |

### If you configure the purchase verification server

The app sends package name, product id and purchase token. Declare:

| Data type | Collected | Shared | Purpose | Optional |
| --- | --- | --- | --- | --- |
| Financial info › Purchase history | Yes | No | App functionality, Fraud prevention and security | No (required to verify a purchase) |

Data is not processed ephemerally if the server stores tokens; answer accordingly.

## Other declarations in Play Console

- **Ads:** "No, my app does not contain ads".
- **App access:** all functionality is available without special access.
- **Target audience and content:** choose your age groups carefully. If you include children under 13 the app
  falls under the Families policy. The app has no ads and no data collection, but in-app purchases must
  follow the Families policy and Designed for Families requirements if you opt in.
- **Financial features:** none.
- **Government app / news app / health:** no.

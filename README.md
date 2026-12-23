# Zoozy Link

A cozy, ad-free tile-matching puzzle game for Android. Connect pairs of identical cartoon animals with a
line that bends at most twice and never crosses another tile. Clear the board to win.

- **Package:** `com.zoozy.link`
- **Language / UI:** Kotlin, Jetpack Compose (Material 3)
- **Architecture:** MVVM with a clean, multi-module layout; the game engine is pure Kotlin with no Android or
  Compose dependencies
- **Storage:** Room (progress, wallet ledger, sessions, purchases) and DataStore (settings)
- **Billing:** Google Play Billing Library 8
- **Min / target SDK:** 26 / 36
- **Offline-first:** everything works without a network connection; only purchases need Google Play
- **No advertising of any kind.** No ad SDKs, no ad-based rewards, no analytics or tracking SDKs

## Features

**Gameplay**
- 300 levels in 10 themed worlds with steadily rising difficulty: larger boards, more animal types,
  10 board layouts (diamond, frame, cross, heart and more), tighter clocks and, from world 4, sliding tiles
  (gravity down, up, left or right)
- Every board is generated from a seed and proven solvable before it is shown; deadlocks are resolved with a
  free automatic shuffle, so a player is never stuck on an unwinnable board
- Path finding with up to two turns, including routes around the outside of the board
- Combo scoring, three-star ratings, hints, shuffles, undo (Classic and Relax), timer, pause and resume
- Animated selection, connection lines, tile removal, sliding tiles, combo pop-ups and haptics
- Interactive first-level tutorial, replayable from Settings
- Auto-save after every move and when the app goes to the background; interrupted games resume exactly
- Synthesized sound effects and music (no audio files), each with its own toggle and volume

**Modes:** Classic, Timed Challenge (endless stages, time bonuses), Relax (no timer, free shuffles, three
board sizes) and Daily Challenge (the same board for everyone each day).

**Progression:** level map, daily login rewards with 7-day cycle and streak bonuses, three daily missions,
20 achievements, coin economy, 40 collectible animals in 5 packs, 9 board themes, player statistics.

**Store:** coin packs, a helper bundle, a theme bundle and Zoozy Premium (exclusive animals and themes,
bigger daily gifts, +25% coins, premium statistics). Purchases are optional; all levels can be completed
without paying.

## Project layout

| Module | Purpose |
| --- | --- |
| `game:engine` | Pure Kotlin rules: board, path finding, generation, solver, shuffle, scoring, sessions, levels, economy, missions, achievements |
| `core:common` | Time abstraction and small shared utilities |
| `core:database` | Room entities, DAOs and the database (schema exported to `core/database/schemas`) |
| `core:preferences` | DataStore-backed user settings |
| `core:billing` | Play Billing gateway, purchase verification and the purchase processor |
| `core:designsystem` | Theme, fonts, components, icons, animal art and board backgrounds, all drawn in code |
| `core:audio` | Procedural sound effects and music, played with SoundPool / MediaPlayer |
| `data` | Repositories combining database, settings and billing |
| `app` | Compose screens, view models, navigation and the dependency container |

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for details.

## Building

Requirements: JDK 17 or newer, Android SDK with platform 36 and build tools 36.

```bash
./gradlew :app:assembleDebug
```

Run all unit, integration and UI tests (UI tests run on the JVM with Robolectric):

```bash
./gradlew test
```

Optional configuration goes in `local.properties` (never committed):

```properties
# Base64 RSA public key from Play Console > Monetize > Monetization setup. Without it the store is disabled.
zoozy.playLicenseKey=MIIBIjANBgkqh...
# Optional server that verifies purchase tokens with the Google Play Developer API.
zoozy.purchaseVerifyUrl=https://example.com/verify
```

More in [docs/SETUP.md](docs/SETUP.md) and [docs/BILLING.md](docs/BILLING.md).

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Setup and signing](docs/SETUP.md)
- [In-app purchases](docs/BILLING.md)
- [Privacy policy template](docs/PRIVACY_POLICY.md)
- Google Play: [release checklist](docs/play-store/RELEASE_CHECKLIST.md), [store listing](docs/play-store/STORE_LISTING.md),
  [Data safety](docs/play-store/DATA_SAFETY.md), [content rating](docs/play-store/CONTENT_RATING.md),
  [screenshots](docs/play-store/SCREENSHOTS.md)

## Credits

All animal art, icons, backgrounds, sounds and music are original and generated in code for this project.
The Fredoka typeface is used under the SIL Open Font License (see `licenses/Fredoka-OFL.txt`).

# Architecture

Zoozy Link follows MVVM with clean-architecture layering. Dependencies point inwards:

```
app (Compose UI, ViewModels, navigation)
 └── data (repositories)
      ├── core:database   (Room)
      ├── core:preferences (DataStore)
      ├── core:billing    (Play Billing, verification, purchase processing)
      └── game:engine     (pure Kotlin rules)
core:designsystem, core:audio, core:common are shared leaf modules.
```

## Game engine (`game:engine`)

Pure Kotlin/JVM with no Android or Compose dependency, so every rule is unit tested on the JVM.

- `model/Board` — immutable grid of tile types (`-1` is empty). Positions outside the grid by one cell form
  the free margin that paths may use.
- `matching/PathFinder` — finds the shortest connection with 0, 1 or 2 turns that crosses no occupied cell.
  Corner candidates are scanned along the rows and columns of both endpoints, including the margin.
- `matching/MoveFinder` — finds or counts available pairs (used for hints, deadlock detection, tests).
- `matching/GravityRules` — slides tiles after a match (none, down, up, left, right), preserving order.
- `matching/Solver` — randomized greedy solver that plays the board with the level's own rules (including
  gravity). A successful run is a concrete solution, so it proves the board is solvable. Without gravity,
  removing a pair only frees cells, so any available move keeps every other path valid.
- `board/BoardGenerator` — fills a layout mask with paired types from a seed and keeps only boards the solver
  can clear. If random fills keep failing, it falls back to constructive placement (placing pairs in reverse
  removal order) and finally to adjacent pairs. A board that is not provably solvable is never returned.
- `board/Shuffler` — rearranges remaining tiles into a solvable configuration.
- `board/LayoutShape` — 10 masks (rectangle, diamond, frame, cross, hourglass, checker gaps, cut corners,
  twin towers, stripes, heart), always with an even tile count.
- `level/LevelCatalog` — 300 deterministic levels: 10 worlds × 30. Size, shape, number of animal types,
  gravity and time limit grow with the level number. `ModeBoards` builds timed stages, relax boards and the
  daily board (seeded by date).
- `scoring/Scoring` — combo window (3.5 s), points per match, completion bonus and star thresholds.
- `session/PuzzleGame` — the complete game session: selection, matching, scoring, timer (`tick`), hints,
  shuffles, undo, deadlock auto-shuffle, timed-mode stages, continue-with-extra-time, pause/resume and
  `snapshot()`/`restore()` (kotlinx.serialization JSON with a version field).
- `economy`, `progress` — wallet and prices, daily rewards, unlock rules and catalog, statistics, daily
  missions and achievements.

## Persistence (`core:database`, `core:preferences`)

Room database `zoozy_link.db`, version 1, schema exported to `core/database/schemas/`:

| Table | Contents |
| --- | --- |
| `level_progress` | stars, best score and time per level |
| `game_session` | one saved snapshot per mode, for resuming |
| `wallet` + `wallet_ledger` | balance plus an append-only ledger; a unique `reference` makes grants idempotent |
| `player_stats` | lifetime counters (sum / max / min merge rules) |
| `mission_progress`, `achievement_claims` | daily missions and claimed achievements |
| `unlocks` | items bought with coins |
| `purchase_records`, `entitlements` | purchase tokens with their processing state, and active entitlements |
| `daily_challenge` | daily challenge result per day |

There is no destructive migration fallback. Every future schema version must add a `Migration` to
`ZoozyDatabase.MIGRATIONS`; `DatabaseSchemaTest` enforces that a migration exists for every version step and
validates the schema against the exported JSON.

Settings live in Preferences DataStore with a corruption handler that resets to defaults instead of crashing.

## Data layer (`data`)

Repositories expose `Flow`s for the UI and suspend functions for changes. Multi-table updates run in a single
Room transaction (for example `ProgressRepository.recordGame` updates level progress, statistics, missions,
daily challenge and the wallet atomically).

## Billing (`core:billing`)

- `PlayBillingGateway` wraps `BillingClient` (automatic service reconnection, pending purchases enabled,
  exponential back-off on connection), queries `ProductDetails`, launches the purchase flow and queries owned
  purchases. All prices come from `ProductDetails`; no price is hard-coded.
- `PurchaseVerifier` implementations: `SignatureVerifier` (RSA signature with the Play license key),
  optional `RemoteVerifier` (server-side check of the token), combined by `CompositeVerifier`.
- `PurchaseProcessor` is Play-independent and fully unit tested: verify → record → grant exactly once per
  token (ledger reference `purchase:<token>`) → consume (consumables) or acknowledge and activate the
  entitlement (non-consumables). Pending purchases are recorded but not granted. `reconcile` re-processes
  owned purchases (restore, retry after crashes) and revokes entitlements no longer owned (refunds).

See [BILLING.md](BILLING.md).

## UI (`app`)

- Single activity, Navigation Compose. `AppContainer` is a small manual dependency container created by
  `ZoozyApplication`; view models are created with `appViewModel { container -> ... }`.
- `GameViewModel` owns a `PuzzleGame`, runs the clock from `elapsedRealtime` deltas (immune to wall-clock
  changes), saves a snapshot after each move, on pause and on `ON_STOP`, and serializes writes so a later save
  is never overtaken by an earlier one. Restored games open paused.
- `BoardView` gives each tile a stable id (tracked through gravity with the same rules as the engine), so
  tiles slide smoothly; animal faces are pre-rendered into a bounded bitmap cache that is cleared on memory
  pressure.
- Accessibility: every tile, button and stat has a content description, toggles use switch semantics, game
  notices are live regions, and a Reduce motion setting removes non-essential animation.

## Audio (`core:audio`)

Sound effects and the music loop are synthesized at first launch into WAV files in the cache directory and
played with `SoundPool` / `MediaPlayer`. Music pauses in the background; native resources are released on
memory pressure and rebuilt when needed.

## Tests

| Module | Tests |
| --- | --- |
| `game:engine` | path finding, board rules, gravity, solver, all 300 levels solvable, shuffles, hints, scoring, timer, undo, pause, snapshots, economy, missions, achievements |
| `core:billing` | purchase processing: verification, duplicates, pending, consumables, acknowledgement, restore, refunds |
| `core:database` | exported schema and migration coverage |
| `core:preferences` | defaults and persistence |
| `core:audio` | synthesized sounds and WAV encoding |
| `core:designsystem` | every animal has art, distinct tile colors, non-blank rendering |
| `data` | Room integration: wallet idempotency, progress, missions, achievements, daily rewards, sessions, collection, entitlements through the purchase processor |
| `app` | `GameViewModel` (matching, timer, pause, background save and restore, completion, timeout and continue, hints, shuffles) and Compose UI flows on Robolectric (home, level map, start level, match, pause/resume, completion, shop, settings, daily gift) |

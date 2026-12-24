# Architecture — Mat Aventuras

Technical guide for the native Android educational math game.
Methodology: [github-issue-adr @ 1.19.0](https://github.com/pirlruc/methodologies/tree/1.19.0/github-issue-adr).
Decision record: Epics **MAT-001**, **MAT-003**, and **MAT-028** to **MAT-032** in `docs/issues.yml` (no ADR markdown files).
Guardrails pin: `docs/guardrails/` → [pirlruc/guardrails](https://github.com/pirlruc/guardrails) @ `1.23.0`.
Scaffold pin: `.github/scaffold/` → [pirlruc/github-scaffold](https://github.com/pirlruc/github-scaffold) @ `1.23.0`.

Language split: **code, comments, KDoc, and this documentation are English**.
**User-visible UI copy and TTS default to Portuguese from Portugal (pt-PT).** English, Spanish, French, and Brazilian Portuguese packs translate the same string ids. The domain names a text by its id, so a question is in the chosen language as well.

## Decision (Y-statement)

In the context of a native Android educational math game for ages 3–5 and 6–8,
facing Compose-to-engine RAM spikes on mid-tier tablets and a local-only
privacy constraint, we decided to host all learning and dashboards in
Jetpack Compose and run reward mini-games as dedicated Activities
(Compose Canvas 2D in-process; GLES 3D in `android:process=":engine3d"`),
rejecting Unity/Godot AAR embedding for v1, to achieve killable 3D heaps
and 100% on-device data, accepting lower cinematic fidelity until a later
Epic re-evaluates a single optional engine plugin.

MAT-003 re-evaluated that plugin and **adopted Godot 4** in `:engine2d` /
`:engine3d`. Compose still never holds the engine view. Unity is not used.

## Isolation first, then one engine

Embedding Unity **and** Godot as Android libraries is the failure mode the
performance constraint warns about: two runtimes, two asset pipelines, and a
Compose Activity that cannot reclaim 200–400 MB after `finish()`. MAT-001
therefore kept playable native 2D/3D engines. MAT-003 loads **one** engine
(Godot 4) in isolated processes so the heap dies on `finish()`.

| Layer | Technology | Process |
| --- | --- | --- |
| Menus, lessons, parental PIN, leaderboard | Jetpack Compose | default |
| 2D prizes (ages 3–5, and sometimes 6–8) | Godot 4 (`gl_compatibility`); native Canvas fallback | `:engine2d` |
| 2.5D off-road race (ages 6–8) | Godot 4 Node2D with rivals; native Canvas fallback | `:engine3d` |
| Persistence | Room + DataStore | default only (engines return extras) |

The 3D Activity does **not** open Room. It returns `RESULT_FINISHED`
via `setResult`. When it finishes, the `:engine3d` process dies and the
engine heap is gone. The host Compose UI is not paused under a Godot view.

### Adopted engine: Godot 4 (MAT-003)

**Godot 4** is the reward engine. Unity-as-a-library is not used.

Godot wins on this product because it is MIT-licensed, ships as
`org.godotengine:godot` on Maven Central, starts a smaller isolated-process
heap than Unity, and has no bundled analytics. Rendering is forced to
`gl_compatibility` plus ETC2 so mid-tier tablets stay reliable. Unity would
add a heavier player, a proprietary export pipeline, and a harder INTERNET
strip.

Plugin Activities:

- ages 3–5 → `pt.mataventuras.plugin.RunnerPluginActivity` in `:engine2d`
- ages 6–8 → `pt.mataventuras.plugin.KartPluginActivity` in `:engine3d`

Contract: extras `mascot` / `name`, result `finished`, no Room, no `INTERNET`.
The Compose host uses `StartActivityForResult` only. Robolectric cannot load
`libgodot_android.so`, so those Activities attach the native Canvas/GLES
hosts instead of `GodotFragment`. Domain `OffroadRacerEngine` /
`Platformer2dEngine` stay the simulation source of truth.

See [docs/engine-plugin.md](engine-plugin.md).

Native Canvas 2D (`Platformer2dActivity`) and GLES 3D (`Kart3dActivity`)
remain in-tree as the fallback and as the unit-test hosts.

## Why Unity is not used

Embedding Unity **and** Godot together is the failure mode the performance
constraint warns about. A single engine is enough; Godot is that engine.
Unity-as-a-library would still have to live in `:engine2d` / `:engine3d`,
but it is a worse fit for APK size, heap, and a local-only privacy policy.

## Modules

```text
:domain   Kotlin JVM — models, exercises, PIN, rewards, engine simulation
:data     Android library — Room + DataStore (included only when SDK is present)
:app      Compose UI + Activities (included only when SDK is present)
```

`settings.gradle.kts` skips `:app` / `:data` when `ANDROID_HOME` and
`local.properties` are missing, so a JDK-only runner can still gate `:domain`.
When the Android SDK is present (local or CI), `scripts/verify-coverage.py`
also gates `:data` and `:app` at the org 95% line and branch defaults.
Composable functions count in both. What a screen decides lives outside the
composable (`LessonState`, `ParentGateState`, `PrizeViewModel`). There is no
coverage deviation.

## Parent mastery and worksheets

The parent dashboard, still behind the PIN gate, reads the on-device
`ParentAnalytics` summary. It does not add a store. Each module row is
labelled with the Aprendizagens Essenciais 1.º ciclo topic that
module already teaches. The cell colour and its text name the mastery band:
below 50, 50–79, or 80 or above. A profile with no sessions shows an empty
state.

`Worksheets.build` draws one question per skill from the same games as the lessons.
The same seed repeats the same list. The app writes that list with
`android.graphics.pdf.PdfDocument` and the parent saves it through
`ACTION_CREATE_DOCUMENT`. No storage permission is added.

## Family Plus entitlement

`PremiumFeature` lists `THEMED_WORLDS`, `SEASONAL_PRIZES`, and
`LANGUAGE_PACKS`. `BuildConfigEntitlements` reads
`BuildConfig.PREMIUM_UNLOCKED`. The Gradle property `premiumUnlocked`
defaults to true in every build, so these features ship unlocked. There
is no purchase flow and no billing SDK. When a feature is locked, the
child UI shows nothing. A neutral note appears only behind the parent PIN.

The parent dashboard stores the runner theme on the device. The seasonal
prize variant comes from the device date (`SeasonalCalendar`) and is
stable for that date. The Godot runner reads the theme extra. Bundled
string packs are `pt-PT` (default), `en`, `es`, `fr`, and `pt-BR`
(`locales_config.xml`). The language picker is behind the parent PIN and
covers questions, word lists, and Godot labels. Read-aloud uses `android.speech.tts.TextToSpeech`
with a `TTS_SERVICE` queries intent. If no offline voice is installed,
read-aloud is skipped. The app still declares no `INTERNET` permission.

## 2.5D off-road race (native Canvas)

`OffroadRacerEngine` simulates a Super Off Road-style dirt loop: distance
along a randomised circuit, lateral lane position, steer in `[-1, 1]`, a
short boost, gate pickups, and off-track slowdown when the kart leaves the
dirt. `OffroadScene` draws a rear-view scanline road (grass, rumble, dirt,
gates, kart body). `Kart3dActivity` in `:engine3d` hosts that Canvas view
and a pt-PT HUD (`Volta`, `Lugar`, `Arcos`, `Impulso`, `META`). Touch: tap
the left or right third to steer fully; the centre band boosts. AI karts
share the loop. The yellow META gantry is the lap line you drive under.

The unused oval GLES mesh path (`Kart3dEngine` / `KartRenderer`) was
removed: production Godot and the native fallback both use the 2D
perspective racer.

## Game engine wrapper

`EngineLauncher.intentFor(context, ageGroup, mascot, name)` picks
`RunnerPluginActivity` (ages 3–5, `:engine2d`) or `KartPluginActivity`
(ages 6–8, `:engine3d`). Ages 6–8 can also draw a 2D prize.
`MainActivity` uses `StartActivityForResult` so Compose
is not hosting a Godot view.

On device those Activities attach `GodotFragment` after the host FrameLayout
has a real pixel size. `boot.gd` still waits for a sized window, then
switches to the packed prize from the `MatAventuras` plugin only if that
scene's script compiled. Invaders ends at five lost lives or an empty fleet;
chomp and climb use three lives with i-frames. A first-time GLES restart is
returned to `MainActivity`, which relaunches the plugin Activity in a fresh
isolated process. Under Robolectric they attach `NativeKartHost` /
`NativeRunnerHost` instead. Those native hosts draw on-screen buttons
inside the safe drawing area. The Compose runner brief is the number
gate (`RUNNER_GATE`). The Godot runner scene keeps the key `RUNNER`.

Simulation is in `:domain` (`Platformer2dEngine`, `OffroadRacerEngine`)
so physics is unit-tested without an emulator.

## State and local storage

All user data stays on the device. The app declares **no `INTERNET`
permission**. No Retrofit, Firebase, or Play Games.

### Encrypted records (`mat_aventuras_enc.db`, schema version 4)

| Table | Role |
| --- | --- |
| `profiles` | Child profile: name, `AgeBand`, mascot code, avatar, points, prize time limit |
| `sessions` | One row per skill of a lesson: hits, misses, duration |
| `badges` | Unique `(profileId, code)` badges |
| `avatars` | Unique `(profileId, avatarId)` unlocks |

The file is a SQLCipher database. Its key is 32 random bytes, wrapped by an
AES-GCM key that never leaves the Android Keystore. Releases up to 0.10.0 kept a
plain `mat_aventuras.db`. `RecordMigrator` copies it on the first start, checks
the rows, and only then removes it. A start that is cut off begins again, because
the plain file is the truth until the copy is checked.

When the key is gone, the records cannot be read by anybody. The child sees a
card that asks for a grown-up. The parent can try again, or erase and start over
behind the adult check. Nothing is erased without that choice.

Leaderboard is a query: profiles ordered by points, then average
accuracy from sessions (`LeaderboardCalculator`).

PIN state is **not** in Room. `PinRepository` stores the PBKDF2 hash,
salt, and lockout, sealed with a Keystore AES-GCM key. Android Keystore
failures fail closed. Robolectric tests opt into a distinct `*_plain`
private prefs file. Plaintext PIN digits are never persisted.
`android:allowBackup` is **false**, `fullBackupContent` is false, and
`dataExtractionRules` exclude databases, shared prefs, and files so ADB
backup and device-to-device transfer cannot copy profiles or the PIN hash.

### Parental PIN

- 4 digits, PBKDF2-HMAC-SHA256, 600000 iterations (a hash written at 120000 is replaced on the next correct unlock), 16-byte salt
- Sealed at rest with a Keystore AES-GCM key
- Constant-time compare
- 5 failures → 60 s lockout (`PinPolicy`)
- Unlock is a single locked read-modify-write so concurrent taps cannot skip lockout
- Godot `change_scene_to_file` paths are allowlisted to packaged prize scenes per engine kind

## Lessons

Home shows five categories per age band (`PlayCategory`). A category mixes
several `LearningModule` skills. The skill stays the stored key, so the parent
report, the badges, and progress from earlier versions did not change.

`SessionDirector` deals the questions. Every game type of the category goes in a
bag once. A type rests across the edge of two bags, and a question that was asked
within the last twenty is drawn again. Property tests hold these rules.

Every game is a `Play`, and every answer is a tap on an index. Touch, TalkBack,
the hint, and the tests use that one path. `LessonState` keeps the board and
survives a rotation. `LessonLedger` saves each answer when it is given.

## Screens

Texts come from the language packs. Colours, type, and shapes come from
`MatAventurasTheme`, in light and dark. No screen sets a colour or a sentence of
its own; `scripts/check-hardcoded-ui.py` fails on a sentence.

| | 3–5 | 6–8 |
| --- | --- | --- |
| Question | read aloud, short text | read aloud and written |
| Sudoku | one to three empty cells in a 4 × 4 grid | four or more empty cells, and 6 × 6 as the child goes on |
| Wrong answer | no points lost | two points lost |
| Exit confirm | yes | yes |

Colour is never the only signal: shapes have names and silhouettes.
`ScreenshotTest` keeps a picture of each screen for loading, error, dark, large
text, and landscape, and `verifyRoborazziDebug` compares them.

### Mascots (inspired-by, no trademarks)

| Code | Display name (pt-PT) | Hosts |
| --- | --- | --- |
| `speedy_hedgehog` | Ouriço Veloz | counting |
| `hero_pup` | Cão Herói | numbers, logic |
| `pink_piglet` | Porquinho Rosa | shapes |
| `brave_plumber` | Canalizador Valente | add/sub |
| `mischievous_alien` | Extraterrestre Travesso | multiply, divide |

### Icon

A gold star inside an orange reward ring, with a small hedgehog, on a royal-blue
adaptive background (`drawable-nodpi/ic_launcher_foreground` plus
`mipmap-anydpi-v26`). Marketing asset: `docs/branding/app-icon.png`.

### Prizes

A prize opens every 5, 10, or 15 solved questions (`RewardsEngine`). The default
is 10. A miss does not reset the count. Finishing a prize awards 15 points.

| Band | Godot prizes | Compose prizes |
| --- | --- | --- |
| **3–5** | runner, letter climb, maze | balloons, fishing, painting, bubbles |
| **6–8** | runner, letter climb, maze, invaders, kart race | snake, breakout, tower, number gates |

`PrizeOffers` and `PrizeBag` offer every prize of the band before one comes
again. The eight Compose prizes run on one frame: a card, a countdown, rounds, a
pause, and a win card. A wrong touch never ends a game. Their rules are in
`:domain` `prize/`, and all numbers are in `prize-tuning.json`.

## Testing policy (KT-TEST-003)

- Domain tests are deterministic: inject `Random(seed)`, `SecureRandom` with a
  fixed seed, and a controllable `now` clock for PIN lockout.
- A failing test is not marked flaky. A skip names a Task and a reproduction,
  then the skip is removed.
- No `Thread.sleep` in `:domain` tests. Time is injected.
- A major behaviour change adds or updates the automated tests for that behaviour.

## Guardrails

Pinned at `docs/guardrails/` and `.github/scaffold/`, the same two submodules
[commondevops](https://github.com/pirlruc/commondevops) uses. The versions are
in `docs/companion-pins.yml`, and submodule SHAs must match it (SC-DEP-004). CI
inits `docs/guardrails` with `GUARDRAILS_READ_TOKEN`
(`scripts/checkout-guardrails.sh`). Push to `main` fails closed when that secret
is missing. Other events, including Dependabot, skip and keep
`config/kotlin.thresholds.yml` (CI-022 / CI-024). Sync scaffold files with
`.github/scaffold/scripts/sync-templates.sh`. Synced rules are the scaffold
contract; do not hand-edit them.

Departures that are not lowered numbers live in `docs/guardrail-deviations.yml`
and render into Epic MAT-006. Coverage floors stay at 95.

`:domain` kover verify is 95% line + branch. When the Android SDK is present,
`:data` and `:app` use the same numeric gate (Robolectric unit tests).
KT-DOC-001's Dokka `doc_coverage` ratio applies to publishable modules. This
app does not publish API docs, so that ratio is not applicable. Public types
still carry KDoc (`scripts/verify-kdoc.py`).
`:app` and `:data` are omitted from the Gradle build when `ANDROID_HOME` is
unset (`settings.gradle.kts`). A machine with the SDK compiles them. CI
runs ktlint, detekt, unit tests, Kover, and `:app:lintDebug` on all three
modules. CodeQL compile is the androiddevops caller in `android-codeql.yml`.
The release APK job builds the CycloneDX bill (MAT-006-T3).

### Shared CI jobs

Every `uses:` line and its `scripts_ref` name one commit (CI-018 / CI-034). The
versions are in `docs/companion-pins.yml`. A `uses:` line cannot carry a PAT, so
if an ops repo becomes private, this public repo must vendor the pinned file.

`ci.yml` always runs `quality`. Gradle, CodeQL, and MobSF are separate workflows
that skip a pull request without a change they read. Each ends in a `*-gate` job
that always reports, so a skipped or failed run is visible. Each file has its own
`name` because the reusables lock `format(github.workflow, github.ref)`. Fork
pull requests skip the reusable jobs that need a secret.

| Ops repo | Reuse here |
| --- | --- |
| commondevops | Infra lint, document and link checks, scaffold and pin checks, secrets and SAST, supply chain, Scorecard, token audit, threshold drift, policy, deviation reminder, end-of-life watch, dependency review, suppression diff, DCO, artifact sweep, release signing, and release verification |
| androiddevops | Gradle, CodeQL, MobSF, the emulator, and the release APK with its CycloneDX bill. Local device flows use `ghcr.io/pirlruc/android-maestro` |
| pydevops | `python-scripts` for the files in `scripts/` |
| containerdevops | No production image or Compose stack |
| cppdevops | No C++ sources |

Scheduled security jobs run on the 1st and the 15th so the gap stays inside
`security_rescan_interval_days` (CI-029).

Local parity (CI-008):

```bash
bash scripts/check-ci-local.sh
bash scripts/check-godot.sh
```

`check-ci-local.sh` runs the shared workflows with the inputs of their callers,
then the Python, Godot, and MobSF checks, then `scripts/ci-local.sh` for KDoc,
licences, privacy, and Gradle. Docker covers the linters that are
not on the host.

Issue sync (write token):

```bash
python3 .github/scaffold/scripts/issues-sync.py --repo pirlruc/mat-aventuras --yaml docs/issues.yml --dry-run
```

## Attack surface

The app has no network attacker: the merged manifest has no `INTERNET` permission. The cases this review treats as in scope are a shared or stolen device, guessing the parent PIN, installing a replaced APK, and extracting data from a backup. Backup and device transfer are disabled.

## Security review (ANDROID-SEC-002)

[OWASP MASVS](https://mas.owasp.org/MASVS/) is the reference for the controls
this app claims. It is not a scanner gate. MASVS-RESILIENCE is not claimed.
There is no remote endpoint, so certificate pinning does not apply.

| Group | Claim |
| --- | --- |
| MASVS-STORAGE | Profiles, sessions, badges, and avatars are in an encrypted database in the app sandbox (APP-PII-001). `allowBackup` is false and the data-extraction rules exclude databases, shared preferences, and files. |
| MASVS-CRYPTO | The records use SQLCipher (AES-256) with a random key wrapped by a Keystore AES-GCM key. The parent PIN is a PBKDF2-HMAC-SHA256 hash with a 16-byte salt. The record is sealed with a Keystore AES-GCM key. A hash stored by the old EncryptedSharedPreferences file is copied across on the next unlock. A Keystore failure fails closed. New hashes use 600000 iterations; an older hash is replaced when the correct PIN unlocks. |
| MASVS-AUTH | The parent area asks for a 4-digit PIN. Five failures lock the check for 60 seconds. Comparison is constant-time. |
| MASVS-NETWORK | The merged manifest removes `INTERNET`. `usesCleartextTraffic` is false. The app has no remote API. |
| MASVS-PLATFORM | Reward activities are not exported. The launcher is exported because it is the MAIN activity. Godot's `FileProvider` and `ProcessPhoenix` are removed at merge. The app does not use a WebView. `MainActivity` stays `singleInstance` so a reward process can deliver a restart extra to the existing launcher instead of stacking a second task. Engine activities stay `singleInstance` so a dying process cannot relaunch itself. |
| MASVS-CODE | `minSdk` is 26 and `targetSdk` is 36. Release builds enable R8. Each keep rule names a Godot class or a plugin method and why. The release keystore is not in the repository (MAT-005-T11). |
| MASVS-PRIVACY | No account, no advert, and no analytics. The only permission the app keeps is `VIBRATE`. Child display names are length-capped before they are stored or spoken. |

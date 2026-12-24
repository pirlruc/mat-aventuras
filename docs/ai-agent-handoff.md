# AI Agent Handoff Log

Living log for agents picking up work on this repository.

**Last updated:** 2026-12-24
**Last agent focus:** Round 12, version 0.11.3 (versionCode 16). 0.11.3 moves to Compose 2026.12.00. 0.11.2 corrects texts. 0.11.1 starts the Godot prizes again, which closed at once in the published 0.10.0 and 0.11.0. Five categories, a question director, new screens, new prize games, five languages, encrypted records, and a project that builds from Android Studio. Do not move an existing tag. A `workflow_dispatch` of `release.yml` must use `--ref` set to an existing tag, because `main` cannot deploy to the `release` environment.

---

## What this repo is

Native Kotlin/Compose educational math game for ages 3–5 and 6–8.
**What the child sees and hears** comes from the language packs: `values`
(the default, equal to `values-pt-rPT`), `values-pt-rBR`, `values-en`,
`values-es`, and `values-fr`. The domain names a text by `TextId`, never by a
sentence. Word lists per language are in `WordPacks`.
**Code, comments, KDoc, documentation:** English.
Privacy: on-device only. Decision log: GitHub Epics via github-issue-adr;
authored backlog is `docs/issues.yml`.

## Where things are

| Area | Place |
| --- | --- |
| Categories, game types, and the bag that deals them | `:domain` `play/` (`PlayCategory`, `GameCatalog`, `GameMaker`, `SessionDirector`) |
| What a tap does on each board | `:domain` `play/Play.kt` |
| Compose prize rules | `:domain` `prize/` (one `PrizeSession` per game) |
| Lesson decisions | `:app` `ui/lesson/LessonState`, `LessonVoice`, `LessonLedger` |
| Screens | `:app` `ui/<screen>/`, shared parts in `ui/parts/`, colours and type in `ui/theme/` |
| Texts of the domain | `:app` `ui/text/Phrases.kt` and `Labels.kt` map each id to a string |
| Compose prizes | `:app` `prize/` (`PrizeScreen` is the frame, `*Stage` draws one game) |
| Which prize comes next | `PrizeOffers` in `:domain`, `PrizeBag` in `:app` |
| Godot prizes | `app/src/main/assets/*.gd`; `host.gd` is the frame, `hud.gd` the score, `art.gd` the pictures |
| Encrypted records | `:data` `store/` (`RecordStore`, `RecordMigrator`, `StoreKeyVault`) and `cipher/SqlCipherEngine` |

## Pins

`docs/companion-pins.yml` is the list (SC-DEP-004). CI asserts that each gitlink
equals the recorded SHA, and every `uses:` line names the same commit. Library
versions are in `gradle/libs.versions.toml`.

Held back on purpose:

| Pin | Why |
| --- | --- |
| Kotlin 2.4.21 | CodeQL does not support 2.5 yet |
| Compose BOM 2026.12.00 | Needs compileSdk 37.1: install the SDK platform `android-37.1` |
| Godot 4.7.2 | No engine change together with the new pictures |

## Delivery status

Epics MAT-001 to MAT-027 and MAT-DOC-001 are done; `docs/issues.yml` has each
one. Round 12 is MAT-028 to MAT-032, PYDEVOPS-001, and MAT-AND113-001. MAT-033 followed it as 0.11.1.
MAT-PRO-001 stays open: T4 and T6 (billing) are deferred. Do not add billing,
adverts, or the INTERNET permission.

`docs/guardrail-deviations.yml` keeps KT-DOC-001 and APP-ENT-001. Neither lowers
a number. APP-ENT-002 (an entitlement is not a compile-time flag) is not met and
has no record yet: it needs the owner's approval. Do not invent an approval.

## Commands

```bash
export JAVA_HOME="$(bash scripts/studio-java.sh)" ANDROID_HOME=~/Android/Sdk
bash scripts/check-ci-local.sh          # everything CI runs, before a push
bash scripts/strict-gradlew.sh <tasks>  # Gradle with deprecations as errors
bash scripts/check-ide-sync.sh          # loads the project the way Android Studio does
bash scripts/check-godot.sh             # parses and plays each Godot prize
bash scripts/run-maestro.sh [flow...]   # device flows, in the pinned image
bash scripts/check-release-prizes.sh    # starts each Godot prize of the release build on an emulator
./gradlew :app:recordRoborazziDebug     # draws the reference pictures again
python3 .github/scaffold/scripts/issues-sync.py --repo pirlruc/mat-aventuras --yaml docs/issues.yml --dry-run
```

`python3 -m venv` fails on this host; use `uv`. Do not apt-install.

## Known pitfalls

### Build

- `./gradlew` and Android Studio use the stock wrapper and do not fail on a
  deprecation. `scripts/strict-gradlew.sh` and CI do (KT-BUILD-006), with the
  agent of `gradle/kover-visibility/`, which hides one call that Kover, AGP, and
  Detekt still make. Do not put `org.gradle.warning.mode=fail` back in
  `gradle.properties`: Android Studio would stop syncing.
- A debug build is `pt.mataventuras.app.debug`. It never touches the records of
  the released app.
- `cyclonedxBom` lists the release classpath only (SC-VULN-001). The bill of the
  released APK is made by the androiddevops release job.
- compose-lint wants a default for every `modifier` parameter, private functions
  included. A private piece that places itself takes a scope receiver instead.

### Tests

- `:app` Kover uses JaCoCo. `BuildConfig`, `ComposableSingletons`, and
  `pt.mataventuras.app.engine.godot.*` are left out, and in `:data` the package
  `pt.mataventuras.data.cipher`. Both packages load a native library that
  Robolectric cannot, and `emulator.yml` covers them each month (KT-TEST-002).
  Do not leave out more to hold 95.
- A callback or an effect that captures a parameter adds branches. Draw the same
  screen again with other values (`RedrawTest`), and keep lambdas stable.
- A drawing only counts as covered when a test calls `captureToImage`.
- Robolectric cannot make a `PdfDocument`. `PdfPagesTest` runs on a device.
- A test that opens `ComposePrizeActivity` needs `createEmptyComposeRule()`. A
  prize animates without end, so `waitForIdle`, `ActivityScenario.onActivity`,
  and `waitForIdleSync` never return.
- `verifyRoborazziDebug` is the unit test task with the picture check on. After a
  wanted change, record again and look at the pictures before the commit.

### Emulator

- Do not run it together with the full local CI. Docker and Gradle need the memory,
  and 30 GB was not enough.
- Start it with `-gpu swangle`, or `-gpu host` on a machine with a GPU. The default software renderer of emulator 37.2
  crashes the emulator itself within minutes (`error null ctx` in its log).
- `mat_api37` (Android 17) is not usable for a whole run. Its graphics driver
  aborts on `!hasReadColorBufferDma` each time the system takes a snapshot of an
  app, and that restarts Android. It looks like `Can't find service: package`.
  Button navigation removes one cause, not the snapshots.
- The parents' area sets `FLAG_SECURE`, so a screenshot of it is black. The
  Roborazzi pictures show it.
- Maestro selects by id. A choice is `checked`, not `selected`. The card of a
  Godot prize has no ids, so `prize.yaml` touches its Play button by position.

### Lessons and prizes

- `LessonState.next` is null from the solved answer until the next question. A
  finished board has no step left, and asking it for one closed the app.
- The time limit starts with play, not with the card, in Compose and in Godot.
  The Godot `Host` freezes the game until Play (`intro_hold`), so a picture that
  arrives late must redraw every layer (`art_layers`).
- `debug-win` exists in debug builds only. Release builds have no trace of it.
- A picture or a sound needs a row in `docs/media-licences.md` with its checksum,
  and `REUSE.toml` must cover it.
- Never put a sentence in a composable. `scripts/check-hardcoded-ui.py` fails.
  A count of one needs its own text (`*_one`).

### Records

- The records are in `mat_aventuras_enc.db`. The plain `mat_aventuras.db` of
  0.10.0 and earlier is moved on the first start and removed only after the copy
  was checked. Nothing is ever erased without the parent asking for it.
- A lost Keystore key means lost records. The child sees "ask a grown-up", and
  the parent can start over. The PIN alias `mat_aventuras_pin_aes` must not change.

### From earlier rounds

- ktlint 14 flags `@Composable` PascalCase names. `.editorconfig` sets
  `ktlint_function_naming_ignore_when_annotated_with = Composable`. ktlint
  joins an expression body that fits its own line length (about 140), and
  detekt's `MaxLineLength` is 120. `.editorconfig` sets `max_line_length = 120`
  for Kotlin, so ktlint and detekt use the same limit. Godot 4.7.2 `--import` aborts;
  `scripts/check-godot.sh` uses `--editor` and fails on `SCRIPT ERROR`.
  The devcontainer stays on Temurin 17. Dependabot ignores Temurin
  versions 22, 23, 24, and 26 (KT-BUILD-001). 21 and 25 stay eligible.
  Room schema export is the AndroidX Room plugin `schemaDirectory`.
  Unit tests still read `schemas` from the test source set.
- An incremental Kover report can pass at 95 while a clean run and CI are
  under it. Trust `koverVerifyDebug --rerun-tasks`. A `Canvas` draw lambda
  counts on a host Robolectric run and does not count on the GitHub
  `ubuntu-24.04` runner. Cover an ordinary Kotlin branch when CI is short.
- GitHub-hosted runners get HTTP 429 from `repo1.maven.org`. Gradle resolves
  through `maven-central.storage-download.googleapis.com` first, and
  Robolectric's own fetcher uses that same mirror.
- Sync the issues (`issues-sync.py`) right after a merge that marks tasks as done.
  `scaffold-verify` on `main` waits about six minutes for them and then fails.
- The app reads the PIN once when it starts. A test gets the app parts from `container()`
  in `Stage.kt`, which waits for that work. Do not read them from the application.
- R8 cannot see what the Godot engine and the scenes call. The device tests run the
  debug build, so a missing keep rule shows only in the release build. After a change
  of Godot, R8, or the plugin, build `:app:assembleRelease` and run
  `scripts/check-release-prizes.sh`. Run it again on the published APK of a release.
- The emulator on a runner needs `-gpu swangle`, or no Godot scene is drawn.
  `scripts/runner-emulator-gpu.sh` sets it until androiddevops #150 offers an input.
  Use the same mode locally. `GuestAngle` is no way out: emulator 37.3.10 crashes with it.
- `python-scripts.yml` has no guardrails token, so the Python gates read
  `config/python.thresholds.yml`. `scripts/check-threshold-drift.sh` compares it with
  the org profile.
- `could not read Username for 'https://github.com'` in several jobs at once means that
  `GUARDRAILS_READ_TOKEN` no longer works. The maintainer renews it (90 days at most).
- `scripts/checkout-guardrails.sh` inits `docs/guardrails` with
  `GUARDRAILS_READ_TOKEN` (full clone; a shallow fetch of the pinned commit
  fails). Push to `main` fails closed without the token. Other events skip
  and keep `config/kotlin.thresholds.yml`. Pass the token with
  `git -c http.extraheader`. A local `git config` extraheader is not visible
  to the submodule clone. The exit trap still clears a leftover local
  header. `verify-coverage.py` and `verify-privacy-manifest.py` parse XML
  with defusedxml. `verify-coverage.py` fails if the overlay is below the
  submodule org defaults when both exist.
- `:app` / `:data` are skipped when `ANDROID_HOME` is unset so a JDK-only
  run can still gate `:domain`. This host has the SDK. CI's `android` job
  runs ktlint, detekt, unit tests, Kover, and `:app:lintDebug` on all three
  modules. CodeQL CLI 2.27.0 and the debug APK bill were proved on this host
  (zero high or critical). With the SDK, coverage is required for all three modules.
- `MatAventurasApp.shouldOpenContainer` / `resolveProcessName` (API 26–27 uses `/proc/self/cmdline`). Blank process names fail closed (no Room).
- Reward points use `ProfileDao.addPoints`; lesson persist must not stamp an absolute Compose total.
- A filtered Gradle `--tests` run replaces the Kover artifact. Use a full `:app:testDebugUnitTest :app:koverVerifyDebug` before trusting 95%. The first CI run of the classroom branch was 94.88. CodeQL once failed to resolve `foojay-resolver-convention` while its tracer was preloaded; the untraced Gradle job compiled, and the next CodeQL run passed.
- Do not add `docs/adr/`. Epic MAT-001 / MAT-003 are the decision records.
- Scaffold branch convention is `feature-*`.
- VM JDK may be 21; target JVM 17 bytecode without `jvmToolchain(17)`.
- Run `:domain:ktlintFormat` before `:domain:ktlintCheck` (parallel format+check races).
- Never construct `GodotFragment` under Robolectric (`GodotRuntime.shouldEmbed`
  is false when `Build.FINGERPRINT` contains `robolectric`).
- Godot JNI types live in `pt.mataventuras.app.engine.godot` and are excluded
  from `:app` Kover because `libgodot_android.so` cannot load in unit tests.
- Do not pass `--path` / `--scene` / renderer flags to the Godot library
  command line. First-time GLES restart must return a `restart` extra to
  MainActivity (host relaunch), not `Activity.recreate()`, not ProcessPhoenix,
  and not `startActivity` of the same `singleInstance` plugin from the dying
  engine process. `EngineLauncher.relaunchIntent` allowlists plugin/native
  reward class names only.
- Compose `pointerInput` `size` is `IntSize` (`width: Int`). Use
  `size.width.coerceAtLeast(1).toFloat()`, not `coerceAtLeast(1f)`.
- Do not call `Godot` `renderView.onPause()` from `RewardGodotFragment`.
  That disconnects the BufferQueue while the GL thread is swapping and
  yields `EGL_BAD_SURFACE` / a black SurfaceView. Let `GodotFragment` order
  pause/resume. `boot.gd` counts frames in `_process` until
  `DisplayServer.window_get_size()` and the viewport are real, then
  `change_scene_to_packed` only if the prize script compiled. Do not
  `call_deferred` a function that `await`s: the coroutine stops at the
  first `await` and the blue boot rect stays up. Do not call
  `RenderingServer.force_draw()` from that wait. Do not infer a GDScript
  type from a Dictionary value (`var nx := sample.pos.x`). Godot 4.7
  drops the whole script, the scene stays the `#1E88E5` clear color, and
  the maze never starts. Type it: `var pos: Vector2 = sample.pos`.
- Grype must not scan `.ci-venv` (semgrep's protobuf/pip). Run it before the
  venv is created and `--exclude` CI/build trees.
- Native invaders/chomp/climb fallback is `ArcadeBoardView`, not a hint `TextView`. Touch steps the domain loop once; do not add `withFrameNanos` on that path. `ArcadeScene` owns the rectangles. `NativeRewardHost.placeholder` remains for kart/runner hint tags only.
- New parent PINs are sealed with a Keystore AES-GCM key (`PinSealer`).
  An old EncryptedSharedPreferences keyset is read with Tink on the next
  unlock. `security-crypto` is not a dependency. Keystore failures fail
  closed. Robolectric uses 1000 PBKDF2 iterations; a device uses 600000
  and rehashes an older hash on unlock.
- `RewardCatalog.fromName` / `packedScenePath` reject cross-engine extras so
  a 2D process cannot load `kart.tscn` (or `boot.tscn`).
- PIN unlock goes through `PinRepository.update` so lockout is not racy.
- PIN digits are ASCII `0-9` only. `PinPolicy.derive` clears the password chars and the `PBEKeySpec`.
- Do not reintroduce `fallbackToDestructiveMigration`. Schema version is 4. `MIGRATION_1_2` rewrites `THREE_YEARS` and `SEVEN_YEARS`. `MIGRATION_2_3` adds `prizeLimitSeconds` (default 120). `MIGRATION_3_4` adds `prizeEvery` (default 10) and `activitiesCompleted` (default 0). A miss does not reset that count. `security-crypto` is gone. `BandDifficulty.forAge` is the range switch. NUMBERS sudoku stays the small board on both bands. Do not bring back `isSevenYears()`.
- Prize GDScript pointer/HUD/steer helpers live on the `Host` autoload (`read_pointer`, `make_hud`, `axis_from_normalized_x`). Keep them aligned with `EngineInputMap` (dead-zone 0.14, jump flick 56 px).
- Kover 95% verify rules live once in the root `build.gradle.kts` `subprojects` block and read `config/kotlin.thresholds.yml`. Do not copy the bounds back into each module.
- `MissingSuperCall` is `@SuppressLint` on `RewardGodotFragment` only. Manifest merger stubs (`tools:node="remove"`, and the `InitializationProvider` merge node) use `tools:ignore="MissingClass"`. There is no directory-wide `lint.xml`.
- Local secret scan: `git config core.hooksPath .githooks` runs `scripts/gitleaks-pre-commit.sh` (KT-SEC-003). CI still scans; the hook fails closed if `gitleaks` is missing.
- Do not gate jobs on `github.actor == 'dependabot[bot]'` (zizmor `bot-conditions`). Dependabot updates use `cooldown.default-days: 7`. Workflow lint is zizmor inside `common-infra-lint`. There is no in-repo zizmor-action job.
- Invaders ends at 5 lives or an empty 15-ship fleet (not 8 hits / first bomb).
  Chomp and climb use 3 lives with i-frames. Keep GDScript in sync with
  `:domain` engines.
- `GodotEmbed.attach` waits for a >32 px host view (layout listener, then a
  1.2 s sized retry). Only a 4.8 s last resort attaches anyway. The layout
  listener posts the fragment commit. A commit inside that callback leaves
  the Godot view at 0×0, the GL thread never gets a surface, and the scene
  never starts. After commit, the first child is `MATCH_PARENT` and the host
  requests layout again. Both runnables are tracked by `EngineAttachRetries`
  and removed in `onDestroy`. Do not call `GodotEmbed` from that destroy
  path: loading the Godot fragment class pulls in `libgodot_android`. Keep
  `boot.gd`'s window-size wait; do not treat `onGodotForceQuit` as a GLES
  restart (`onGodotRestartRequested` already does that). `Host.finish`
  lingers 1.6 s for prize banners via a `SceneTreeTimer` signal (callers do
  not `await` it); boot errors pass `linger=false`. `Host` resolves the
  `MatAventuras` singleton lazily and calls `prizeReady()` on the object.
  `has_method` does not see those Java plugin methods, so a `has_method`
  guard never hides the boot overlay. Do not raise `PrizeBoot.TIMEOUT_MS`.
- A Keystore or IO failure while reading the PIN opens the hold-and-sum reset (`6 + 7`). The parent window sets `FLAG_SECURE` while that screen is composed. Lockout stores both a wall-clock deadline and `lockedUntilElapsedMs`. `PinKeyException` is an `IllegalStateException`; catch it first.
- Prize lives, speeds, and hit tests live only in
  `domain/src/main/resources/prize-tuning.json`. The app asset source set
  packages that file as `res://prize-tuning.json`. `Host.tune` reads it.
  Domain engines read the classpath copy. Do not put the numbers back in
  both GDScript and Kotlin. Ages 3–5 life text is `PrizeHud.livesLine`
  (hearts). Kart boost is the Impulso button, not the centre tap. A win sets
  `MainActivity.celebrateWin` and shows the Ganhaste card. Boot timeout is
  12 s (`PrizeBoot`), then Tentar outra vez. Voltar returns to the lesson.
- `MissingSuperCall`, the APK bill, and CodeQL: the compile step of CodeQL stays
  manual (`build-mode: manual`), and scanning the APK file itself gives an empty
  bill because dex has no Maven coordinates.
- Dependabot `github-private` is attached to gitsubmodule, uv, and
  github-actions. Do not attach it to gradle or docker.

## Repository rules an agent must not change

- The ruleset requires `changes`, `quality`, `gate`, `dependency-review / review`,
  `doc-verify / verify`, `infra-lint / lint`, `scaffold-verify / verify`,
  `secrets-sast / secrets-sast`, `supply-chain / supply-chain`, `pins / pins`,
  `python-gate`, and `DCO`. Keep those names. Do not edit the ruleset. Reviews
  stay at 0; the owner chose that.
- The Android jobs are not required checks. Merge only after `android-gradle`,
  `android-codeql`, and `android-mobsf` are green as well, and look at the run on
  `main` after the merge. It failed there on 1, 2, and 16 December without
  anybody noticing.
- Every commit needs `Signed-off-by`. The keystore is outside the repository. Do
  not commit it or copy the password.
- Do not dismiss Scorecard alerts. Do not mark the OpenSSF form.
- If androiddevops becomes private, this public repository cannot call it.
  Vendor the pinned workflow then.

## Suggested next work

1. Ask a native speaker to read `values-pt-rBR`, `values-en`, `values-es`, and
   `values-fr`.
2. APP-ENT-002: on 2026-12-24 the owner chose to leave `premiumUnlocked` as it is for now.
   No deviation is approved, so the ID is still not met. Ask again when billing (#216) starts.
3. Watch CodeQL for Kotlin 2.5.

*Last updated: 2026-12-24 (round 12, version 0.11.3).*

# Godot 4 plugin (MAT-003)

Mat Aventuras adopts **Godot 4** (not Unity) as the reward engine. The Compose
host still never holds a Godot view: kart and runner Activities run in
`:engine3d` and `:engine2d` so `finish()` kills the native heap.

## Why Godot 4, not Unity

Both engines run on Android. For this app the constraint is **RAM + privacy +
cold start on mid-tier tablets**, not cinematic tooling.

| | Godot 4 | Unity-as-a-library |
| --- | --- | --- |
| License | MIT (`org.godotengine:godot`) | Proprietary editor + runtime |
| Install | Maven Central AAR | Unity Hub export / custom gradle |
| Typical isolated-process heap | Smaller (tens–low hundreds of MB) | Often 200–400 MB |
| Analytics / cloud | None in the stock library | Easy to pull in services |
| `INTERNET` | Strip at manifest merge | Harder to guarantee gone |
| Mid-tier tablets | `gl_compatibility` + ETC2 | Heavier player |

Godot 4.7.2 is pinned in `gradle/libs.versions.toml`. Rendering uses
**gl_compatibility** (OpenGL ES) rather than Vulkan so mid-tier tablets stay
reliable.

## Process contract (unchanged)

1. Stock Godot Android library (`implementation(libs.godot)`).
2. Thin Activities at the contract names:
   - `pt.mataventuras.plugin.KartPluginActivity` → `:engine3d`
   - `pt.mataventuras.plugin.RunnerPluginActivity` → `:engine2d`
3. Intent extras `mascot` and `name`; result extra `finished`.
4. No Room in those processes (`MatAventurasApp` skips `AppContainer`).
5. Merged manifest has **no** `INTERNET` / network permissions (`tools:node="remove"`).
6. `allowBackup` is false. Godot's `FileProvider` and `ProcessPhoenix` stay
   `tools:node="remove"`. A GLES restart is returned to the Compose host
   (`restart` extra) so the host relaunches the plugin Activity; Phoenix
   would reincarnate the launcher or drop `StartActivityForResult`.
7. Native Canvas fallback (`NativeKartHost` / `NativeRunnerHost`) attaches
   under Robolectric because `libgodot_android.so` cannot load. The APK
   ships `armeabi-v7a`, `arm64-v8a`, and `x86_64` (no 32-bit x86).

The Compose host starts those Activities with `StartActivityForResult`. When
they `finish()`, Android kills the isolated process.

Native Canvas/GLES engines remain as:

- the **Robolectric fallback** (Godot native `.so` cannot load in unit tests)
- the **playable fallback** if a future build drops the plugin classes

Both native fallback Activities declare `:engine2d` / `:engine3d` so a device
fallback still kills the engine heap. Robolectric ignores `android:process`.

## What this repo ships

| Piece | Role |
| --- | --- |
| `org.godotengine:godot:4.7.2.stable` | Official Android library |
| `GodotRuntime` | Embed on device; skip on Robolectric |
| `GodotRewardBinder` | Godot fragment vs native host |
| `KartPluginActivity` / `RunnerPluginActivity` | Contract Activities |
| `assets/project.godot` + kart/runner/invaders/chomp/climb scenes | Packaged Godot project |
| `MatAventuras` singleton | GDScript ↔ extras / `completeReward` |
| Domain engines | Kart, platformer, off-road, invaders, chomp, climb |

Default APK: ages 3–5 → `RunnerPluginActivity` in `:engine2d`, ages 6–8 →
`KartPluginActivity` in `:engine3d`. On a real device that is Godot. Under
Robolectric the same Activities attach native Canvas instead of
`GodotFragment`.

## Controls

Every prize starts behind a card that says what to do. The game waits until the
child touches Play, and the time limit starts then.

| Prize | Controls |
| --- | --- |
| Runner, climb | Buttons for left, right, and jump |
| Kart | Buttons for left and right, and an orange boost button |
| Maze | The finger points where to go |
| Invaders | Drag to move, touch to throw |

`EngineInputMap` in `:domain` holds the same limits for the native fallback. The
score, the hearts, and the hint are drawn by `hud.gd`. Labels come from the
language pack through the `MatAventuras` singleton.

## Pictures and sound

`art.gd` reads the sheets in `assets/art/` as bytes, one per frame, after the
scene is on screen, because the import cache is not in the APK. Until a sheet
arrives, or if it is missing, a drawn shape stands in. Every layer is drawn again
when the last sheet is in. The sources and licences are in
[media licences](media-licences.md). "Remove animations" on the device lowers the
movement (`Host.calm()`).

## Godot project

Files live in `app/src/main/assets/` (no hidden `.godot` directory;
`use_hidden_project_data_directory=false`). `run/main_scene` is a full-rect
`boot.gd` counts frames in `_process`, loads the packed scene from
`MatAventuras.rewardScene()`, and calls `change_scene_to_packed` only when
that scene's script compiled. A dropped script used to leave the blue boot
clear color up with no prize running. The fragment is attached only after the host
view is larger than 32×32 px (layout listener, then a 1.2 s sized retry).
A 4.8 s last resort still attaches so a headless view cannot hang. The
fragment command line is **empty**.
Godot 4.6+ Android loads `project.godot` from APK assets. Do not pass
`--path` (CWD override, blank English error) or `--scene` (races
`boot.tscn`). GLES is set only in `project.godot`; repeating it on the
CLI made the engine request a process restart and blink the splash.

The Godot boot splash image is disabled. `config/features` is
`GL Compatibility`. When the engine still asks to restart after first-time
GLES setup, the fragment finishes with a `restart` result so **MainActivity**
relaunches the same plugin Activity (preserving `StartActivityForResult`).
The isolated process then exits so `libgodot_android` unloads. A relaunch
intent carries `godot_relaunch` so the new process cannot bounce again.
`ProcessPhoenix` stays stripped: its default rebirth is the launcher, and
starting the same `singleInstance` Activity from a dying engine process
drops the host result contract. `Activity.recreate()` cannot unload
`libgodot_android` and left a blue splash loop.

GDScript talks to Android:

```text
Engine.get_singleton("MatAventuras").completeReward(true)
```

Prize sprites and labels scale from the live window size (`Host.view_size`).
Invaders needs all 15 ships down or 5 lives lost; chomp and climb use 3 lives.

`PrizeDeviceTest` starts all five prizes on an emulator each month and checks that
the game is drawn.

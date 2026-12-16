# Pet Cam

A focused Android camera for catching pets at the right moment. Pet Cam pairs reliable photo and
video capture with short attention sounds (a squeak, a whistle, a bark) that you play while you
shoot, then lets you review and share the result in a few taps.

Built with Kotlin, Jetpack Compose and Material 3 on a multi-module Clean Architecture codebase.

| Camera (portrait, recording) | Video viewer | Gallery + viewer, expanded width |
|---|---|---|
| ![Camera](docs/screenshots/camera-portrait-recording.jpg) | ![Viewer](docs/screenshots/viewer-video.jpg) | ![Two-pane gallery](docs/screenshots/gallery-two-pane.jpg) |

![Camera in landscape: one action rail on the right, sound tray with captions along the bottom](docs/screenshots/camera-landscape.jpg)

> Screenshots are from the Android emulator's virtual camera scene.

## Features

- **Photo and video capture** with CameraX: front/back lens, flash/torch, tap-to-focus, and
  pause/resume/stop recording with a truthful recording state machine.
- **Attention sounds**: hold the shutter to play the selected sound and release to capture
  exactly one photo; sounds can loop during recording and resume only when it's safe to.
  28 bundled sounds across dogs, cats, whistles, toys and other things pets react to (treat
  bag, can opening, doorbell, squirrel, mouse, birds). All are CC0; see
  [docs/SOUNDS.md](docs/SOUNDS.md).
- **Camera layouts designed per orientation**: the familiar portrait layout, and a landscape
  action rail where every control shares one centreline, which can move to the left edge for
  left-handed use. The capture button never moves between modes or recording states.
- **Gallery**: a MediaStore-backed grid of the photos and videos Pet Cam saved, with video
  badges and durations. It refreshes on its own after you capture or delete. "Add from your
  photos" uses the system photo picker to bring in other items (such as captures from before a
  reinstall) without a broad media permission; access is kept across restarts, nothing is
  copied, and the same file never appears twice.
- **Viewer**: swipe through the gallery; pinch, pan and double-tap zoom for photos; Media3
  playback with seek for videos; delete with confirmation (the next item is shown afterwards).
  Added items are only removed from Pet Cam; the original stays in your photos.
- **Sharing**: the Android Sharesheet always works. TikTok, CapCut, Instagram and WhatsApp
  appear as shortcuts only when installed and able to take the file, and fall back to the
  Sharesheet if anything fails.
- **Adaptive navigation**: Navigation 3 with typed keys. Gallery and viewer sit side by side on
  wide screens, and the back stack survives rotation and process death.
- **Settings**: DataStore-backed camera, sound, sharing and experience preferences.

## Architecture

```mermaid
flowchart TB
    app[":app<br/>Activity, NavDisplay, DI assembly"]
    subgraph features[Features]
        camera[":feature:camera"]
        gallery[":feature:gallery"]
        viewer[":feature:mediaviewer"]
        settings[":feature:settings"]
    end
    domain[":domain<br/>pure Kotlin: use cases, repository contracts"]
    subgraph data[Data]
        dcamera[":data:camera<br/>CameraX"]
        dmedia[":data:media<br/>MediaStore"]
        daudio[":data:audio<br/>SoundPool + generated catalog"]
        dsettings[":data:settings<br/>DataStore"]
        dshare[":data:share<br/>Intents"]
    end
    core[":core:model · :core:common · :core:ui · :core:designsystem"]

    app --> features
    app -. DI wiring .-> data
    features --> domain
    data --> domain
    domain --> core
    features --> core
```

- **Unidirectional data flow**: each screen has an immutable `UiState`, typed actions, a
  ViewModel, a route that collects state with lifecycle awareness, and a stateless screen
  composable.
- **Pure domain**: `:domain` has no Android types. Repository interfaces live there;
  Android implementations live in `:data:*` and are bound with Hilt.
- **Features never depend on each other.** Cross-screen navigation goes through `:app`.
- **MediaStore is the source of truth** for media; there's no Room mirror. Items added with
  the photo picker are kept as a small DataStore list of URIs with persisted read grants.
- Layout measurements live in named metric objects (`PortraitOverlayMetrics`,
  `LandscapeOverlayMetrics`) that the UI tests assert against.

## Tech stack

Kotlin 2.4 · AGP 9.3 · Gradle 9.5 · Jetpack Compose (BOM 2026.08) · Material 3 + Adaptive ·
Navigation 3 · Hilt · Coroutines/Flow · CameraX 1.6 · Media3 1.11 · Coil 3 · DataStore ·
kotlinx.serialization · Macrobenchmark + Baseline Profiles. minSdk 24, targetSdk 37.

## Build and test

Requirements: JDK 17 and the Android SDK with API 37. The build uses Gradle toolchains and the
configuration cache.

```bash
# Unit tests, lint, debug and release (R8) builds
./gradlew testDebugUnitTest :domain:test :core:model:test lintDebug assembleDebug assembleRelease

# Instrumented UI, accessibility and integration tests (device or emulator)
./gradlew connectedDebugAndroidTest

# Baseline Profile and startup benchmarks (physical device, API 33+ recommended)
./gradlew :app:generateBaselineProfile
./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest
```

On Windows, use `.\gradlew.bat`. CI (`.github/workflows/ci.yml`) runs the static checks and
both builds on every pull request, then the instrumented suites on an emulator.

### Testing strategy

| Layer | What's covered |
|---|---|
| Domain (JVM) | Recording state transitions, sound gain, gallery filtering/sorting, share-target fallback, auto-share rules |
| ViewModels (JVM) | Exactly-once photo capture, press/hold/release/cancel, pause origin, 500 ms auto-play, delete confirmation, share errors |
| Compose UI (device) | Capture slot stability, centring and rail alignment, Pause/Stop grouping, list settling, mirroring, gallery/viewer states |
| Accessibility (device) | Accessibility Test Framework checks (touch targets, labels, contrast) on every main screen |
| Integration (device) | MediaStore insert/query/live refresh/delete; adding, de-duplicating and removing picked items; Sharesheet intents (MIME type, stream, read grant) via Espresso-Intents |

## Performance

The release build uses R8 (4.0 MB APK) and ships a Baseline Profile generated from the cold
start → camera → gallery journey (`app/src/release/generated/baselineProfiles`). Measured with
Macrobenchmark on the API 37 emulator, 5 iterations each (indicative only; use a physical
device for real numbers):

| Cold start to live camera | Median | Slowest |
|---|---|---|
| No precompilation | 2,271 ms | 6,900 ms |
| With Baseline Profile | 1,973 ms | 2,094 ms |

## Privacy

Pet Cam has no accounts, analytics, ads or network access to your media. Photos and videos are
saved to your device through MediaStore (in `Pictures/PetCam` and `Movies/PetCam`) and never
uploaded. Sharing only happens when you choose it, through the Android Sharesheet or an app you
pick. See [docs/PRIVACY.md](docs/PRIVACY.md) for permission-by-permission details.

## Known limitations

- **After reinstalling:** Android stops treating earlier captures as Pet Cam's own, so they
  no longer appear on their own. They remain in the phone's Photos app, and "Add from your
  photos" brings them back into the gallery. Deleting them from the device then has to happen
  in the Photos app.
- **Added items deleted elsewhere** disappear from the gallery the next time it loads, not
  while it's open.
- **Landscape on very short windows:** below 336 dp of height, the Photo and Video buttons
  collapse into a single mode toggle.
- **Background recording:** going to the background stops and finalizes a recording; there's no
  foreground service.

## Roadmap

A dynamic-colour setting, a gallery-to-viewer shared transition, gallery multi-select,
downloadable sound packs with integrity checks, pet profiles and favourites.

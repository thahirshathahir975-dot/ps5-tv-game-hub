# PS5 TV Game Hub

A PS5-inspired **Android TV / Google TV** game launcher and gamepad-to-touch mapping hub built with **Kotlin** and **Jetpack Compose for TV (Material 3 / TV Compose)**.

It brings sideloaded mobile APKs and installed TV games together on a dynamic obsidian-and-electric-blue horizontal shelf with smooth D-pad/gamepad focus animations, a local APK importer & installer, a `SYSTEM_ALERT_WINDOW` visual Touch Overlay Editor, an `AccessibilityService` gesture mapper, and a per-game landscape orientation helper.

---

## Key Features

1. **PS5-Style TV Launcher UI**
   - Dynamic cross-fading blurred background banner and ambient radial lighting derived from the focused game's TV banner or app icon.
   - Horizontal game shelf (`LazyRow`) with D-pad / gamepad focus states, bouncy scale animations, luminous white border ring, glow elevation, and micro badges (Force Landscape & Touch Mapped).
   - Minimal top bar with live clock, real-time Bluetooth/USB controller connection status pill, setup status badge, sound effects toggle, refresh button, and **Add APK** action.
   - Subtle synthesized PS5-style UI hover, select, toggle, and back sounds (`AudioTrack` PCM — no external audio assets required).
   - Full TV-focusable **Game Details Modal** showing app art, package name, version, **Launch Game**, **Orientation Toggle** (`Auto` / `Force Landscape`), **Configure Touch Mapping**, **Presets & Preview**, Pin/Unpin, App Info, and Uninstall.

2. **Local APK Importer & Installer**
   - Uses Storage Access Framework (`ACTION_OPEN_DOCUMENT`) to pick `.apk` files from TV internal storage or USB drives.
   - Safely checks `canRequestPackageInstalls()` (`REQUEST_INSTALL_PACKAGES`) and guides the user to Android TV Settings when needed.
   - Copies the APK to app cache, validates metadata via `getPackageArchiveInfo()`, and launches the system `PackageInstaller` session flow (with a `FileProvider` + `ACTION_VIEW` fallback for restrictive TV ROMs).
   - Automatically refreshes the game shelf and auto-pins newly installed APKs via `InstallResultReceiver` and `PackageChangeReceiver`.

3. **Gamepad-to-Touch Mapper Service & Overlay Editor**
   - Monitors Bluetooth/USB controllers (`InputManager.InputDeviceListener`), `onKeyDown`/`onKeyUp`, and `onGenericMotionEvent` (left/right sticks, D-pad/hat, face buttons, bumpers, analog triggers with deadzone filtering).
   - `TouchMapperAccessibilityService` watches the active foreground package, auto-loads that game's saved JSON profile from **Jetpack DataStore**, and translates mapped controller buttons into virtual taps and stick drags via `dispatchGesture()`.
   - Hotkey chord **`L1 + R1 + START`** pauses/resumes mapping (pass-through mode) for games with native controller support.
   - Full-screen **Visual Touch Overlay Editor** (`SYSTEM_ALERT_WINDOW`) supporting **both** mouse/touch dragging **and** Android TV **D-Pad / gamepad controls**:
     - `D-Pad`: move selected virtual control
     - `L1 / R1`: cycle between controls
     - `L2 / R2`: decrease / increase control radius
     - `A` / `Enter`: dispatch a live Test Tap
     - `Y`: cycle built-in presets (`Action / RPG`, `Twin-Stick Shooter`, `Platformer / Retro`)
     - `START`: save profile to DataStore & exit
     - `B` / `Back`: exit without saving
   - Normalized `(x%, y%)` coordinates so saved profiles scale cleanly across 720p, 1080p, and 4K displays.
   - Live in-app **Onboarding Cards** guiding users to enable Accessibility Service, Overlay Permission, and Install Unknown Apps.

4. **Screen Orientation Helper**
   - Stores per-game orientation preference (`Auto` / `Force Landscape`) in DataStore.
   - Applies landscape orientation via a lightweight `0x0` non-touchable `SYSTEM_ALERT_WINDOW` orientation anchor requesting `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` (with a safe `Settings.System` fallback if `WRITE_SETTINGS` is granted), and gracefully clears the overlay when returning to the hub.

---

## Project Structure

```text
PS5TVGameHub/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/libs.versions.toml
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── drawable/           # tv_banner.xml (320x180), adaptive icons
        │   ├── mipmap-anydpi-v26/  # ic_launcher.xml, ic_launcher_round.xml
        │   ├── values/             # strings.xml, colors.xml, themes.xml
        │   └── xml/                # accessibility_service_config.xml, file_paths.xml
        └── java/com/ps5tv/gamehub/
            ├── PS5GameHubApp.kt
            ├── MainActivity.kt
            ├── data/
            │   ├── installer/ApkInstallerManager.kt
            │   ├── model/GameApp.kt, TouchMappingModels.kt, PermissionStatus.kt
            │   └── repository/PackageRepository.kt, PreferencesRepository.kt
            ├── input/GamepadInputRouter.kt
            ├── overlay/TouchOverlayCanvasView.kt, TouchOverlayEditorManager.kt
            ├── receiver/InstallResultReceiver.kt, PackageChangeReceiver.kt
            ├── service/TouchMapperAccessibilityService.kt, TouchMapperBridge.kt
            ├── ui/
            │   ├── components/DynamicBackdrop.kt, TopBar.kt, GameShelf.kt,
            │   │              GameDetailsModal.kt, OnboardingSection.kt,
            │   │              TouchMappingPreviewModal.kt
            │   ├── screens/GameHubScreen.kt
            │   ├── theme/Color.kt, Theme.kt
            │   └── viewmodel/GameHubViewModel.kt
            └── util/DrawableUtils.kt, OrientationHelper.kt,
                     PermissionHelper.kt, UiSoundPlayer.kt
```

---

## Building the APK

Requires **JDK 17+** (works with JDK 21) and Android SDK Platform **35**.

```bash
cd PS5TVGameHub
gradle assembleDebug
```

The debug APK will be written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

---

## Sideloading to Android TV / Google TV

1. On your TV, go to **Settings → System → About** and press **OK** on **Android TV OS build** 7 times to enable Developer Options.
2. Go to **Settings → System → Developer options** and enable **USB debugging** (or **Wireless debugging** / **Network debugging**).
3. From your computer on the same Wi-Fi network:

```bash
adb connect <TV_IP_ADDRESS>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

4. Launch **PS5 TV Game Hub** from your Android TV app row (or run):

```bash
adb shell am start -n com.ps5tv.gamehub/.MainActivity
```

---

## Required Permissions & Why They Are Needed

| Permission | Purpose |
| --- | --- |
| `QUERY_ALL_PACKAGES` | Queries installed games and sideloaded apps via `PackageManager` to populate the TV game shelf. |
| `REQUEST_INSTALL_PACKAGES` | Allows starting Android's `PackageInstaller` confirmation prompt for locally picked `.apk` files. |
| `REQUEST_DELETE_PACKAGES` | Allows the **Uninstall** button in the Game Details modal to invoke the system uninstall prompt. |
| `SYSTEM_ALERT_WINDOW` | Required for the floating visual **Touch Overlay Editor** and the non-root **Force Landscape** orientation anchor. |
| `BIND_ACCESSIBILITY_SERVICE` | Used by `TouchMapperAccessibilityService` to detect the active foreground game and dispatch virtual taps/drags via `dispatchGesture()`. |
| `WRITE_SETTINGS` (optional) | Only used as a secondary orientation fallback on devices that explicitly grant it; never required. |

> **Tip for Google TV / Android TV 12–14+:** Some TV firmware hides the Accessibility or Overlay toggle deep inside **Settings → Apps → Special app access**. If a settings screen is blocked on your TV, you can grant them once via ADB:
>
> ```bash
> adb shell appops set com.ps5tv.gamehub SYSTEM_ALERT_WINDOW allow
> adb shell appops set com.ps5tv.gamehub REQUEST_INSTALL_PACKAGES allow
> adb shell settings put secure enabled_accessibility_services com.ps5tv.gamehub/com.ps5tv.gamehub.service.TouchMapperAccessibilityService
> adb shell settings put secure accessibility_enabled 1
> ```

---

## Known Limitations & Honest Notes

- **Android `AccessibilityService` MotionEvent limitation:** Android does not deliver analog `MotionEvent` (left/right joystick axes and analog triggers) directly to `AccessibilityService.onKeyEvent()`. Digital buttons (`A/B/X/Y`, `L1/R1`, `L2/R2` key events, `D-Pad`, `Start/Select`) are intercepted globally over any foreground game via `onKeyEvent()`. Analog joystick drag mapping is supported through `TouchMapperBridge.dispatchAnalogStick(...)` when motion events are routed from an active app/host window; full global analog-stick interception over arbitrary third-party apps requires root (`uinput` / `getevent`) or Shizuku privileged APIs.
- **Anti-cheat & DRM-protected mobile games:** Competitive games with kernel/root/accessibility anti-cheat detection (e.g., certain online FPS/battle royale titles) may block sideloaded APKs, detect active Accessibility Services, or reject synthetic `dispatchGesture()` touches. Use the **`L1 + R1 + START`** pass-through chord or disable the service before playing those titles.
- **Heavy 3D games & thermal/GPU limits:** Most Android TV sticks and smart TVs ship with modest ARM GPUs and passive cooling. Demanding mobile 3D titles may stutter, crash, or throttle significantly compared to modern smartphones.
- **RAM & storage constraints:** Many TV boxes only have **2–3 GB RAM** and **8–16 GB** total flash storage. Large split APKs/OBB games may fail installation with `STATUS_FAILURE_STORAGE` or be killed by Android's Low Memory Killer. Also note that `ACTION_OPEN_DOCUMENT` picks single `.apk` files (not `.xapk` / `.apks` split bundles).
- **Orientation forcing on newer Android TV OS:** Android TV enforces landscape by default, and some OEMs ignore `WindowManager` orientation requests from overlays for apps strictly locked to `portrait` in their manifest. When blocked, PS5 TV Game Hub notifies you safely without crashing.

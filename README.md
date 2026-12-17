# ScrollSense

<p align="center">
  <img src="app/src/assets/9840.jpg" alt="ScrollSense Brain Mascot" width="140" />
</p>

ScrollSense is a local-first native Android digital wellbeing application built with Kotlin and Jetpack Compose that tracks short-form video consumption, visualizes daily progress with an animated brain character, provides usage statistics and streaks, and offers optional focus limits.

---

## Features

- **Real-Time Short-Video Detection (`AccessibilityService`):**
  - Isolates platform detection rules into dedicated adapters inside `tracking/adapters/` and `tracking/config/`.
  - Deduplicates repeated accessibility bursts, preloaded neighbor nodes, reverse swipes, and comment scrolling via `VideoTransitionDetector`.
  - Scoped to user-selected packages only, with a one-tap **Turn Off Tracking (for Payments)** control on Home so UPI / payment apps (e.g., Google Pay) can be used without sideloaded accessibility interference.
- **Dashboard & Brain Character (`HomeScreen`):**
  - Displays today's video count, configured daily limit progress, remaining budget, and measured active session duration.
  - Five animated brain states driven by central thresholds in `BrainState`:
    - `0–49`: Healthy
    - `50–99`: Tired
    - `100–149`: Cracking
    - `150–199`: Damaged
    - `200+`: Gone
- **Floating Counter Overlay (`FloatingCounterOverlayManager`):**
  - Optional `TYPE_ACCESSIBILITY_OVERLAY` bubble shown exclusively on positively identified short-video surfaces.
  - Draggable with remembered screen position, rotation handling, and tiered visual assets (`9840.jpg`–`9843.jpg`).
- **Statistics, History & Streaks (`StatsScreen`, `StreakCalculator`):**
  - Day, Week, and Month views backed directly by local Room data and Vico charts (missing days are never fabricated).
  - Tracks current and best streaks under the configured daily limit using local dates.
  - JSON usage export from Settings via Android Storage Access Framework (`CreateDocument`).
- **Daily Limits, Task Unlocks & Strict Mode (`LimitsScreen`, `UnlockTaskScreen`):**
  - Optional advisory `TYPE_ACCESSIBILITY_OVERLAY` focus shield over restricted short-video surfaces once the daily limit is reached, with a single user-tapped **Leave Short Video** Back action.
  - Configurable target apps, unlock mode (**Solve 3 math problems**, **Type a sentence**, or **Manual unlock**), and cooldown duration (`0–15` min).
  - Task completion grants a **5-minute temporary unlock** anchored to both `SystemClock.elapsedRealtime()` and wall-clock deadlines.
  - **Strict Mode** locks unlocks for a user-chosen timer (`15`, `30`, or `60` min) across app and device restarts without ever blocking Android Settings, disabling the AccessibilityService, or uninstalling the app.
- **Local Notifications (`WellbeingNotificationManager`):**
  - Threshold alerts (approaching limit, limit reached), daily summary, and accessibility connection state alerts on dedicated notification channels.
- **Debug-Only Accessibility Inspector (`src/debug/`):**
  - Local-only hierarchy & event inspector for verifying platform accessibility signals during development; excluded from release builds and redacts text by default.

---

## Supported Platforms Status

| App | Package | Short-Video Surface | Status |
| --- | --- | --- | --- |
| YouTube | `com.google.android.youtube` | Shorts | **Supported** (verified via device accessibility hierarchy) |
| Snapchat | `com.snapchat.android` | Spotlight | **Supported** (verified via device accessibility hierarchy) |
| Instagram | `com.instagram.android` | Reels | **Pending confirmation** (`Unsupported` until device hierarchy signals are confirmed) |
| Facebook | `com.facebook.katana` | Reels | **Pending confirmation** (`Unsupported` until device hierarchy signals are confirmed) |

---

## Privacy & Architecture Principles

- **100% Local-First:** No backend, no Firebase/Supabase, no authentication, no cloud sync, no analytics SDKs, and no advertising/subscription SDKs.
- **Minimal Data Collection:** Only transition timestamps, local dates, package names, and session start/end timestamps are stored in Room. Passwords, messages, captions, usernames, and video content are never collected.
- **Zero Fake Metrics:** Never simulates counts using timers or random numbers; missing historical dates stay empty.

---

## Tech Stack

- **Language & Build:** Kotlin `2.1.10`, Gradle Kotlin DSL (`AGP 8.13.2`), KSP `2.1.10-1.0.31`, Min SDK `26`, Compile/Target SDK `35`
- **UI:** Jetpack Compose (`Compose BOM 2025.05.01`), Material 3, Navigation Compose `2.9.0`, Vico `2.1.3`
- **Architecture & DI:** MVVM + Repository pattern, Hilt `2.56.2`, Coroutines `1.10.1`, `StateFlow`
- **Persistence:** Room `2.7.1` (with exported schemas in `app/schemas/`), DataStore Preferences `1.1.7`
- **System APIs:** Android `AccessibilityService`, `TYPE_ACCESSIBILITY_OVERLAY`, `NotificationManager`
- **Testing:** JUnit `4.13.2`, Robolectric `4.14.1`, Jetpack Compose UI Testing

### Project Structure

```text
app/src/main/java/com/scrollsense/app/
├── blocking/        # Limit evaluation, DataStore state, strict mode & task unlock logic
├── core/            # Permission manager & shared platform utilities
├── data/            # Room database, DAOs, DataStore preferences & repositories
├── di/              # Hilt dependency injection modules
├── domain/          # Domain models, repository interfaces & streak use cases
├── notifications/   # Notification channels & wellbeing alert evaluator
├── overlay/         # Floating counter bubble & scoped restriction overlay managers
├── presentation/    # Theme, reusable components, onboarding, Home, Stats, Limits & Settings UI
└── tracking/        # AccessibilityService, isolated app adapters & transition detection engine
```

---

## Building & Running Tests

### Prerequisites

- Android Studio (Ladybug / Meerkat or newer) or Android SDK (`compileSdk 35`)
- JDK 17 or JDK 21 (configured as `JAVA_HOME`)

### Commands

```bash
# Build debug APK
./gradlew assembleDebug

# Run all local JVM & Robolectric unit/Compose tests
./gradlew testDebugUnitTest

# Build unsigned release APK
./gradlew assembleRelease
```

> **Note (Windows JDK / SSL):** If running Gradle from PowerShell on Windows behind system root certificates, ensure `JAVA_HOME` points to JDK 17/21 and pass `-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT` if needed.

---

## Known Limitations

- **Advisory Enforcement:** Without Device Owner/MDM privileges, consumer Android apps cannot enforce unbypassable blocking—disabling AccessibilityService or using split-screen/PiP bypasses overlays.
- **OEM Background Optimization:** Manufacturers such as Xiaomi (MIUI/HyperOS), Samsung (OneUI), OPPO/Realme (ColorOS), and Nothing OS may restrict background AccessibilityServices unless battery optimization is disabled for ScrollSense.
- **Payment Apps:** Some UPI/banking apps pause payments while any sideloaded AccessibilityService is active; use **Turn Off Tracking (for Payments)** on the Home screen before transacting.

<p align="center">
  <img src="docs/screenshots/app_icon.png" alt="Siyaj Icon" width="120" />
</p>

<h1 align="center">Siyaj</h1>

<p align="center">
  <strong>Digital Wellbeing, Scheduled Screen Lockdown, On-Device AI Screen Guard &amp; Browser Content Protection for Android</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Flutter-3.x-02569B?logo=flutter&logoColor=white" alt="Flutter" />
  <img src="https://img.shields.io/badge/Kotlin-Android%20Native-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/AI-ONNX%20Runtime%201.32-005CED" alt="ONNX Runtime" />
  <img src="https://img.shields.io/badge/State-flutter__bloc-blue" alt="flutter_bloc" />
  <img src="https://img.shields.io/badge/Platform-Android%209--15-3DDC84?logo=android&logoColor=white" alt="Android" />
</p>

---

## Overview

**Siyaj** (`com.nightguard.detox`) is a Flutter + native Kotlin Android application built to eliminate late-night distractions, block explicit visual content on-device using local AI, and filter restricted websites, apps, and search queries across browsers and social media. It combines flexible scheduled & quick-focus full-screen lockdowns, a battery-aware ONNX Runtime screen detector, an Accessibility-driven URL/content inspection engine, and timeout-guarded anti-tamper protection.

---

## Screenshots

| Home Dashboard | Protection Setup Sheet | Configure Schedule |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home_screen.png" alt="Home Screen" width="240" /> | <img src="docs/screenshots/permissions_sheet.png" alt="Protection Setup Sheet" width="240" /> | <img src="docs/screenshots/schedule_screen.png" alt="Schedule Screen" width="240" /> |

---

## Key Features

### 1. Flexible Scheduled Lockdown & Quick Focus
- **Multiple Schedule Windows & Days:** Configure daily or day-of-week-specific **Detox Windows** (overnight cross-midnight or same-day) in [schedule_screen.dart](lib/presentation/screens/schedule/schedule_screen.dart), evaluated via `DetoxScheduleWindow` & `DetoxScheduleEvaluator`.
- **Quick Focus Lock:** Trigger immediate timed lockouts directly from the Schedule screen (`startQuickFocus`).
- **Reliable Native Scheduling:** Powered by exact `AlarmManager` alarms (`DetoxScheduler` & `DetoxAlarmReceiver`), automatically restored across reboots and app updates via `BootReceiver`, and enforced with a full-screen native overlay (`DetoxOverlayService`).

### 2. On-Device AI Screen Guard (`com.nightguard.detox.guard`)
- **100% Local Inference:** Runs an FP32 **NudeNet v3 YOLOv8** detector (`nudenet_320n.onnx`, input `[1, 3, 320, 320]`, output `[1, 22, 2100]`) directly on Android CPUs via `onnxruntime-android:1.32.0` (ARM NEON / XNNPACK, zero cloud calls, no NNAPI instability, zero wake locks).
- **Version-Aware Capture (Android 9–15):**
  - **Android 11+ (API 30+):** Silent background screenshot capture via `AccessibilityService.takeScreenshot()` (`AccessibilityScreenshotCapturer`) — no `MediaProjection` prompt, no status-bar cast icon, and automatic resume after reboot.
  - **Android 9–10 (API 28–29):** Hardware-downscaled `MediaProjection` `VirtualDisplay` + `ImageReader` fallback (`ProjectionCapturer` & `ScreenGuardService`) with cached latest-frame handling for static screens.
- **Smart Battery & App Gates:**
  - Automatically pauses capture and releases the ONNX session on `ACTION_SCREEN_OFF`, resuming on unlock.
  - Uses an `8x8` luminance `FrameDiffGate` to skip unchanged frames and dynamically adapts polling cadence (`5.0s` default, `7.5s` on slower CPUs, `9.0s` in Battery Saver / `<20%` battery, `1.2s` during 2-of-3 burst verification), unloading `OrtSession` after 150s of clean scans.
  - Skips `FLAG_SECURE` windows safely and filters IME/keyboard overlays so typing never masks the active app.
  - **Automatic Banking & Fintech Avoidance (`BankingAppDetector`):** Scans launchable apps via `PackageManager` and skips known/detected financial apps (including **InstaPay Egypt** `com.egyptianbanks.instapay`, Egyptian banks/wallets, PayPal, Revolut, Google Wallet, and authenticators) in both `AppFilterGate` and `DetoxAccessibilityService`.
- **Strict Mode, One-Tap Fixes & Diagnostics:** Includes a Strict Mode toggle (locked during active detox sessions), one-tap missing-permission recovery buttons (`ScreenGuardBottomSheet`), OEM autostart/battery settings deep-links (`OemAutostartHelper`), and an expandable **Diagnostics** accordion for telemetry.

### 3. Multi-Layer Content Filtering & Split Custom Rules
- **Compressed Read-Only SQLite Domain Engine (`BlockedDomainsDatabase`):** Ships `blocked_domains.db.gzip` (~9.89 MiB in `assets/`) and extracts it once on first launch to app storage as a `WITHOUT ROWID` SQLite database (`1.23M+` domains across Adult, Drugs, and Gambling bitmasks) with a 1 MB SQLite page cache cap and 64-entry LRU cache.
- **4-Layer Evaluation (`ContentMatchingEngine`):**
  1. Built-in safe domains & user custom whitelists.
  2. Batched subdomain SQLite lookup + personal blocked domains (`findAnyMatchingCategory` prevents whitelisting already-banned domains and avoids duplicates).
  3. **Custom Words & Phrases (`KeywordRuleNormalizer`):** Advises multi-word phrases over single words, normalizes phrases (lowercased, whitespace-stripped), and matches single words strictly on Unicode word boundaries (`(?<![\p{L}\p{N}_])...(?![\p{L}\p{N}_])`) to avoid substring false positives.
  4. Per-app personal block/allow rules (`CustomRulesScreen` searchable launchable app picker + `Extra Filters` for SafeSearch, Shopping, Dating, Gaming, and AI apps).
- **Search, Redirect & Preview Protection:** Enforces SafeSearch across Google, Bing, DuckDuckGo, Yahoo, Yandex, and Brave Search (`SafeSearchEngine` + `SafeSearchActionDispatcher`) and blocks browser Preview Page bottom sheets.

### 4. Insights Header, Unified Notification, Onboarding & Timeout-Safe Anti-Tamper
- **Protection Insights / Streak Header (`DetoxStatusHeader`):** Displays overall protection status (`Protected`, `Setup Needed`, `Detox Active`) alongside clean streak days, today's blocks, and total blocks.
- **Unified Foreground Notification (`ProtectionNotificationManager`):** Consolidates `DetoxWatcherService`, `ScreenGuardService`, and `DetoxOverlayService` under a single persistent notification (`NOTIFICATION_ID = 1001`).
- **Guided Onboarding & OEM Checklist (`OnboardingScreen`):** Walks new users through permissions and manufacturer battery-saver exemptions (EMUI, MIUI, ColorOS/OnePlus, OneUI, vivo).
- **Timeout-Safe Anti-Tamper (`DetoxAccessibilityService` + `PermissionRequestGuard`):** Intercepts uninstall, Force Stop, and settings-tampering screens using a monotonic-clock permission-request guard (auto-expires after 45s/60s if the user doesn't return directly to `MainActivity`).

---

## On-Device AI Model Setup (`tools/prepare_models.py`)

`android/app/src/main/assets/models/nudenet_320n.onnx` (~11.6 MB) is packaged using [tools/prepare_models.py](tools/prepare_models.py), which copies the bundled FP32 `320n.onnx` model from `nudenet`, removes obsolete quantized/FP16 variants, and runs an `onnxruntime` shape/type sanity check (`[1, 3, 320, 320]` -> `[1, 22, 2100]`, `tensor(float)`):

```powershell
python -m pip install -r tools/requirements.txt
python tools/prepare_models.py
```

---

## Release Builds, Asset Packaging & ProGuard (`proguard-rules.pro`)

Release builds enable R8/ProGuard shrinking and ABI splits in [android/app/build.gradle.kts](android/app/build.gradle.kts):

- **ONNX Runtime ProGuard Rules ([android/app/proguard-rules.pro](android/app/proguard-rules.pro)):** Keeps `ai.onnxruntime.** { *; }` (and suppresses missing-ref warnings with `-dontwarn ai.onnxruntime.**`) because native `libonnxruntime4j_jni.so` reflects Java/Kotlin wrapper classes dynamically via JNI `FindClass` and `GetMethodID` (`TensorInfo`, `OnnxTensor`, `OnnxJavaType`, `OrtException`). Without these keep rules, R8 release builds would obfuscate or strip JNI targets at runtime.
- **Uncompressed Native Assets (`noCompress`):** Marks `onnx` and `gzip` in `androidResources.noCompress` so ONNX Runtime can memory-map `nudenet_320n.onnx` cleanly and Android's asset merger preserves `blocked_domains.db.gzip` verbatim (avoiding AAPT2's automatic `.gz` stripping).
- **ABI Splits:** `flutter build apk --release` (or `:app:assembleRelease`) generates `arm64-v8a`, `armeabi-v7a`, and `universal` release APKs, while App Bundle (`bundle`) tasks automatically skip APK splits.

---

## Architecture

```text
lib/
├── main.dart                                      # Composition root wiring data -> domain -> presentation
├── app.dart                                       # Root MaterialApp & lifecycle resume observer
├── core/
│   ├── theme/
│   │   ├── night_guard_colors.dart                # Midnight Navy & Gold color palette
│   │   └── night_guard_theme.dart                 # Material 3 dark theme configuration
│   ├── utils/
│   │   └── time_formatter.dart                    # UI DayTime & duration formatting helpers
│   └── widgets/                                   # icon_badge, info_banner, status_pill, surface_card
├── domain/
│   ├── entities/                                  # content_category, custom_lists_config, day_time, detox_permission,
│   │                                              # detox_schedule, detox_schedule_window, detox_status, installed_app,
│   │                                              # screen_guard_status
│   ├── exceptions/
│   │   ├── detox_exception.dart                   # Domain exception for detox & rules operations
│   │   └── screen_guard_exception.dart            # Domain exception preserving native error codes
│   ├── repositories/
│   │   ├── detox_repository.dart                  # Detox schedule, permissions, rules & insights contract
│   │   └── screen_guard_repository.dart           # AI Screen Guard repository contract
│   └── usecases/                                  # Detox use cases (get/save/cancel schedule, permissions, categories, events)
│                                                  # & Screen Guard use cases (get status, start, stop, strict mode, OEM settings)
├── data/
│   ├── datasources/
│   │   ├── detox_platform_datasource.dart         # Detox MethodChannel & EventChannel bridge
│   │   └── screen_guard_platform_datasource.dart  # AI Screen Guard MethodChannel bridge
│   ├── models/
│   │   └── detox_status_model.dart                # Native map <-> DetoxStatus mapper
│   └── repositories/
│       ├── detox_repository_impl.dart             # DetoxRepository implementation
│       └── screen_guard_repository_impl.dart      # ScreenGuardRepository implementation
└── presentation/
    ├── cubit/                                     # detox_cubit, detox_state, screen_guard_cubit, screen_guard_state
    ├── models/                                    # content_category_ui_model, permission_ui_model
    └── screens/
        ├── home/                                  # home_screen + cards, headers, bottom sheets & diagnostics UI
        ├── onboarding/
        │   └── onboarding_screen.dart             # Guided setup & OEM checklist
        ├── rules/
        │   └── custom_rules_screen.dart           # Apps, Words/Phrases, Domains & Extra Filters tabs
        └── schedule/                              # schedule_screen & time_selector_card

android/app/src/main/kotlin/com/nightguard/detox/
├── MainActivity.kt                                # FlutterActivity host, DB staging & background banking scan
├── DetoxAccessibilityService.kt                   # AccessibilityService delegating tamper, banking skip & content checks
├── DetoxOverlayService.kt                         # Foreground overlay WindowManager service
├── DetoxWatcherService.kt                         # UsageStats watchdog fallback service
├── DetoxAlarmReceiver.kt                          # Session start/end broadcast receiver
├── BootReceiver.kt                                # Reboot & package-replace restoration receiver
├── domain/
│   ├── model/                                     # BlockCategory, ContentMatchResult, DetoxScheduleConfig, DetoxScheduleWindow
│   ├── repository/                                # BlockedDomainRepository, DetoxSettingsRepository
│   └── engine/                                    # ContentMatchingEngine, DomainBlocklistCatalog, KeywordRuleNormalizer,
│                                                  # SafeSearchDebounceManager, SafeSearchEngine, UrlNormalizerEngine
├── data/
│   ├── database/                                  # BlockedDomainsDatabase (gzip -> SQLite) & AppWithUrlViewId*
│   └── preferences/                               # DetoxPreferences (SharedPreferences repository impl)
├── guard/                                         # AccessibilityScreenshotCapturer, AppFilterGate, BlockDecisionEngine,
│                                                  # BlockOverlayManager, FrameDiffGate, GuardModels, ImagePreprocessor,
│                                                  # OemAutostartHelper, ProjectionCapturer, ScreenGuardController,
│                                                  # ScreenGuardMethodCallHandler, ScreenGuardPipeline,
│                                                  # ScreenGuardService, Tier2Judge
└── platform/
    ├── accessibility/                             # AntiTamperGuard, AntiTamperRules, BrowserContentInspector,
    │                                              # BrowserViewIdResolver, PermissionRequestGuard, SafeSearchActionDispatcher
    ├── bridge/                                    # DetoxEventStreamHandler, DetoxMethodCallHandler
    ├── enforcement/                               # DetoxScheduler, DetoxServiceController, ProtectionNotificationManager
    ├── overlay/                                   # OverlayTimerController
    └── permission/                                # BankingAppDetector, InstalledAppsHelper, SystemPermissionManager
```

---

## Required Android Permissions

Siyaj guides users through onboarding and the **Protection Setup** sheet for 5 Android permissions:

| Permission | Purpose |
| :--- | :--- |
| **Display Over Other Apps** (`SYSTEM_ALERT_WINDOW`) | Renders the full-screen detox, AI Screen Guard, and content-block overlays. |
| **Accessibility Service** (`BIND_ACCESSIBILITY_SERVICE`) | Inspects browser address bars/previews, enforces Settings anti-tamper, and enables silent Android 11+ AI captures. |
| **Usage Access** (`PACKAGE_USAGE_STATS`) | Powers the background watchdog fallback (`DetoxWatcherService`) and foreground app detection. |
| **Exact Alarms** (`SCHEDULE_EXACT_ALARM`) | Triggers scheduled detox windows and Quick Focus ends at the exact minute. |
| **Ignore Battery Optimizations** | Helps prevent Android OEMs from killing background protection overnight. |

---

## Getting Started

### Prerequisites
- Flutter SDK (`^3.12.1` Dart constraint in `pubspec.yaml`)
- Android SDK & JDK 17
- Python 3.10+ (only if regenerating/verifying the ONNX asset via `tools/prepare_models.py`)

### Install Dependencies & Run Checks

```powershell
# Install Flutter dependencies
flutter pub get

# Static analysis & Flutter test suite
flutter analyze
flutter test

# Native Kotlin compilation & unit tests
cd android
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest
cd ..
```

### Build & Install Release APK

For testing alongside banking apps that check installer attribution and debuggable flags, build a release APK and specify a store installer via ADB:

```powershell
flutter build apk --release
adb install -i com.android.vending build\app\outputs\flutter-apk\app-arm64-v8a-release.apk
```

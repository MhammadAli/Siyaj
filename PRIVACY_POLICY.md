# Privacy Policy for Siyaj

**Effective Date:** December 22, 2026  
**App Name:** Siyaj (`com.nightguard.detox`)  
**Developer / Provider:** Muhammad Ali 
**Contact Email:** [Mohammed180726@feng.bu.edu.eg](mailto:Mohammed180726@feng.bu.edu.eg)

---

## 1. Overview & 100% Offline Privacy Guarantee

Siyaj is a digital wellbeing, scheduled screen lockdown, on-device AI screen guard, and content protection application for Android.

Siyaj is built with a strict **100% offline, on-device architecture**:

- **No Internet Access in Release Builds:** Siyaj release builds do **not** request the Android `INTERNET` permission. The app cannot send or receive data over any network.
- **No Accounts or Sign-In:** You do not need to create an account or provide personal details to use Siyaj.
- **No Analytics, Trackers, or Ads:** Siyaj contains no third-party analytics SDKs, crash-reporting telemetry, behavioral tracking, or advertising SDKs.
- **No Cloud Uploads or Data Sharing:** No browsing history, screen frames, app usage logs, custom rules, or personal data ever leave your device or are shared with the developer or any third party.

---

## 2. Information Stored Locally on Your Device

All configuration and protection data are stored exclusively in your device's private app storage (Android `SharedPreferences` and a local read-only SQLite blocklist database extracted from the app's bundled assets):

- **Schedule Configuration:** Your scheduled detox windows, active days of the week, and instant focus lock timers.
- **Content Filter Settings:** Enabled blocklist categories (Adult Sites, Drugs Sites, Gambling Sites, and Dating Sites) and SafeSearch enforcement state.
- **Custom Rules (Blacklist & Whitelist):** Apps, exact words, multi-word phrases, and website domains you choose to block or allow.
- **Cooldown Timestamps:** Local unlock timestamps for 24-hour rule/category disable cooldowns and the optional 72-hour Prevent Uninstall disable cooldown.
- **Protection Counters:** Local counts of blocks today and total blocks shown on your dashboard.
- **Auto-Detected Banking Package Exclusions:** Package names of detected banking, fintech, e-wallet, and authenticator apps stored locally so Siyaj automatically skips scanning or inspecting them.

---

## 3. Android Permissions & Accessibility Service Disclosure

Siyaj requests only the system permissions required to deliver its core digital wellbeing and content-blocking features on your device:

### A. Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`)
With your explicit consent, Siyaj uses Android's Accessibility Service strictly on-device to:
1. **Browser URL, Search & Preview Filtering:** Read address-bar text and browser preview-sheet metadata in supported browsers, compare them locally against the offline 1.24M+ domain SQLite database and your custom word/domain rules, block restricted pages, and enforce SafeSearch on supported search engines.
2. **User-Configured App & Tamper Protection:** Block apps you personally placed on your Blacklist, protect Siyaj's active permissions, and—only if you explicitly enable **Prevent Uninstall** (off by default)—block unauthorized uninstallation, Force Stop, or settings bypass attempts.
3. **On-Device AI Screen Guard (Android 11+):** When you enable AI Screen Guard on Android 11 or newer, capture transient in-memory screen frames of high-risk apps (browsers, social media, messaging, and video players) to detect explicit visual content locally.

**Strict Handling of Screen & Accessibility Data:**
- Captured frames are processed **immediately in memory** by the bundled on-device ONNX Runtime model (`nudenet_320n.onnx`) and discarded right after evaluation.
- Screen frames and accessibility text are **never** saved to disk, logged externally, transmitted off your device, or used for model training or profiling.

### B. Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)
Used to display the full-screen detox countdown lock screen and content-blocked overlays when a detox session is active or restricted content is detected.

### C. Usage Access (`PACKAGE_USAGE_STATS`)
Used locally to identify the active foreground app for AI Screen Guard app filtering and watchdog tamper protection. Usage records are never stored remotely or exported.

### D. Media Projection (`FOREGROUND_SERVICE_MEDIA_PROJECTION`)
Used solely as a fallback on **Android 9 and Android 10** devices when you manually start AI Screen Guard, because `AccessibilityService.takeScreenshot()` is only available starting on Android 11. Frames are processed strictly in memory on-device and are never recorded, saved, or transmitted.

### E. Exact Alarms, Boot Receiver, Wake Lock & Foreground Services
- `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, and `FOREGROUND_SERVICE_SPECIAL_USE` ensure your scheduled detox windows trigger at the exact configured minute, display the unified protection notification, and restore active schedules after a device restart or app update.

### F. Ignore Battery Optimizations (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)
Helps prevent device battery savers from terminating scheduled detox locks or background protection overnight.

### G. Installed Launchable Apps Query (`ACTION_MAIN` / `CATEGORY_LAUNCHER`)
Used strictly on-device to populate the app picker inside **Custom Lists** and to automatically detect installed banking, fintech, e-wallet, and authenticator apps so they are excluded from inspection and capture.

---

## 4. Automatic Sensitive App & Secure Screen Exclusions

To safeguard your privacy and financial security:
- **Banking, Fintech & Authenticator Exclusions:** Siyaj automatically detects and skips known and installed banking, e-wallet, payment, and authenticator apps in both Accessibility inspection and AI Screen Guard capture.
- **Secure Windows (`FLAG_SECURE`):** Siyaj skips capturing protected/secure windows.
- **Keyboard Exclusion:** On-screen keyboards and input methods are ignored so typing never triggers scanning.

---

## 5. Data Retention & Deletion

Because Siyaj operates 100% locally with no servers or external backups:
- **Clear Local Data:** You can delete all saved schedules, custom rules, and block counters at any time via **Android Settings > Apps > Siyaj > Storage > Clear Data**.
- **Uninstall:** Uninstalling Siyaj permanently removes all local app data from your device. *(If you enabled the optional **Prevent Uninstall** mode, turn it off in Siyaj and wait for its 72-hour cooldown timer to complete before uninstalling.)*

---

## 6. Children's Privacy

Siyaj does not collect personal information from anyone, including children under 13 (or the applicable age of digital consent in your jurisdiction), because it does not collect, transmit, or store any user data off-device.

---

## 7. Changes to This Privacy Policy

We may update this Privacy Policy from time to time to reflect app updates or legal requirements. Any updated version will be published with a revised **Effective Date** at the top of this document.

---

## 8. Contact Us

If you have any questions or privacy requests regarding Siyaj, please contact:

**Muhammad Ali**  
Email: [Mohammed180726@feng.bu.edu.eg](mailto:Mohammed180726@feng.bu.edu.eg)

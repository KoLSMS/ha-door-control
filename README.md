# HA Door Control

Unofficial open-source Android client for Home Assistant doors and locks. No ads, tracking, or developer-operated cloud services.

## 0.1.0-alpha.2 — read-only Home Assistant preview

This preview connects directly to a user-configured HTTPS Home Assistant origin using a long-lived access token. It reads snapshots on foreground entry or manual refresh, with no background polling. Select supported entities via a searchable picker and optionally link door contact, lock and availability sensors. Profiles and credentials are encrypted together using AES-256-GCM and Android Keystore. The offline demo has a separate local store and never accesses Home Assistant.

**No real door commands are implemented in this version.** Biometric authentication is planned, not active. The app does not control any physical device yet. The initial snapshot reads `GET /api/states`, filters supported domains in memory, and never logs credentials or entity data. Use a valid HTTPS certificate, direct base address and preferably a dedicated non-admin HA account; HA tokens are not limited to configured doors.

## Build

Open the project in Android Studio with JDK 17, Android SDK 35 and Gradle 8.13. Alternatively, with Gradle 8.13 installed, run `gradle :app:assembleDebug`. Android 11+ is required. Target API 35 is temporary for GitHub-only previews. A verified Gradle wrapper is planned.

Run `scripts/test-model.sh` with a full JDK for model and URL validation tests. Alpha APKs are debug-signed; uninstall may be required between previews and prior to the first permanent project-signed release. This removes saved profiles.

## Roadmap

* Alpha 3: allowlisted fixed HA actions with per-door authorization, biometric enforcement and failure handling.
* Beta: compatibility, accessibility, light theme, custom icons and independent security tests.
* Stable: documented signed APK releases, maintenance and security policy.

No real credentials, entity IDs, device logs, signing files or APK signing passwords may be committed. Use an isolated new signing key, never the existing private app key. Keep demo and real paths isolated.

Licensed under Apache-2.0. Not affiliated with or endorsed by Home Assistant or the Open Home Foundation.

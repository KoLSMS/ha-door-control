# HA Door Control

Unofficial open-source Android door control client for Home Assistant. No ads, tracking, or developer-operated cloud services.

## 0.1.0-alpha.1 — offline technical preview

This preview deliberately has **no Home Assistant connection, network permission, or real door command**. It supports creating, editing, removing, and sorting simulated profiles, with local demo persistence and confirmation dialogs. English and German translations are provided.

The original private app is not replaced. This project has a distinct application ID. Real device connection and biometric enforcement will be implemented and reviewed before any live-operation release.

## Build

Open the project in Android Studio with JDK 17, Android SDK 35 and Gradle 8.13. Alternatively, with Gradle 8.13 installed, run `gradle :app:assembleDebug`. A Gradle wrapper is not yet included; add a verified wrapper before CI release automation. Android 11+ is required. Target API 35 is temporary for this GitHub-only preview; reevaluate API 36 before the next release.

## Roadmap

* Alpha 2: HTTPS-only connection, Android Keystore encrypted credentials, read-only entity discovery and status snapshots.
* Alpha 3: allowlisted fixed HA actions with per-door authorization, biometric enforcement and failure handling.
* Beta: compatibility, accessibility, light theme, custom icons and independent security tests.
* Stable: documented signed APK releases, maintenance and security policy.

No real credentials, entity IDs, device logs, signing files or APK signing passwords may be committed. Use an isolated new signing key, never the existing private app key. Keep demo and real paths isolated.

Licensed under Apache-2.0. Not affiliated with or endorsed by Home Assistant or the Open Home Foundation.

## Model tests

Run `scripts/test-model.sh` with a full JDK. The model tests cover unique IDs, editing, reordering, deletion and invalid names. The APK supplied for this offline preview is an independently signed disposable test APK, not a production release; uninstall it before installing a future build signed with the final project key.

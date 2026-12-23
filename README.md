# HA Door Control

Unofficial open-source Android client for Home Assistant doors, gates and smart locks. No ads, tracking, or developer-operated cloud services.

## 0.1.0-alpha.7 — live-control preview

Connect to your Home Assistant HTTPS base address using a long-lived access token. The connection form includes a direct link to your entered server’s profile security page to create a token, without sending any credentials through the link. Add access points from the searchable entity picker, optionally link a contact, lock and availability sensor, and configure confirmation and device authentication per access point.

* ESPHome / button: press
* Smart lock: open latch (where supported), unlock, lock — distinct commands
* Relay / switch: turn on (configure a safe automatic pulse/reset in HA)
* Script: run a dedicated door script
* Cover: open, close where supported

New installations and upgrades from earlier previews start in the normal access overview. If no connection is configured, the overview is empty with a connection button. The former demo mode and sample profiles have been removed; existing real profiles are preserved.

Status is fetched on opening the app or manually refreshing; no polling. Pull down from the top to reveal a mint-green refresh indicator. The previous status remains visible while refreshing; controls are disabled until the new snapshot arrives. Screenshots are allowed in the main views; the connection dialog containing credentials remains protected.

**Alpha software:** actual physical doors can be operated. Confirm the selected entity before enabling control. This build has not yet been exercised on an actual Android phone with a real installation. A successful command confirms that HA accepted the request, not the physical door position. No automatic retries; after an ambiguous failure check the real door before trying again.

## Releases

See [CHANGELOG.md](CHANGELOG.md) for all version notes. Add new release notes to the top of that file under a version heading (`## VERSION`). Use `python3 scripts/release-notes.py VERSION` to extract the matching release notes for GitHub.

## Security and privacy

Live profiles and the token are encrypted with Android Keystore and AES-256-GCM. Direct HTTPS and normal Android certificate validation are required. No redirects, no tracking, no logs of tokens or entity data. Commands are fixed allowlisted services with exact entity targets, preflight checks, foreground/unlocked-phone checks and a duplicate-action guard. Authentication can be required individually. Prefer a separate non-admin HA account; tokens can have wider rights than the configured doors. See [SECURITY.md](SECURITY.md).

## Build

Android 11+; JDK 17, Android SDK 35, Gradle 8.13. Open in Android Studio or use `gradle :app:assembleRelease`. Run `scripts/test-model.sh` for model and action-policy tests. The public release APK is non-debuggable and signed with the project's dedicated signing key. CI also compiles the source using Gradle and verifies the published APK; the public signed asset is built separately using the documented local Android toolchain. Private signing material is never included here.

The first two previews used temporary signatures; uninstall them once before installing alpha.3. Future releases should use the dedicated project key and increasing version codes.

## Roadmap

* Beta: compatibility and real-device testing, accessibility, light theme, custom icons, independent security tests.
* Stable: documented signed APK releases, maintenance and security policy.

No real credentials, entity IDs, device logs, signing files or APK signing passwords may be committed.

Licensed under Apache-2.0. Not affiliated with or endorsed by Home Assistant or the Open Home Foundation.

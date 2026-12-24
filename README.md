# HA Door Control

![HA Door Control logo](docs/logo.png)

Unofficial open-source Android client for Home Assistant doors, gates and smart locks. No ads, tracking, or developer-operated cloud services.

## Features

Connect to your Home Assistant HTTPS base address using a long-lived access token. The connection form includes a direct link to your entered server’s profile security page to create a token, without sending any credentials through the link. In Settings (gear icon) → Manage access points, add, edit, delete or reorder access points from the searchable entity picker, optionally link a contact, lock and availability sensor, and configure confirmation and device authentication per access point.

* ESPHome / button: press
* Smart lock: open latch (where supported), unlock, lock — distinct commands
* Relay / switch: turn on (configure a safe automatic pulse/reset in HA)
* Script: run a dedicated door script
* Cover: open, close and stop where supported

On first launch, the access overview is empty until a Home Assistant connection is configured. Existing access profiles are preserved when updating.

The home screen shows status and controls only. Status is fetched on opening, manually refreshing and once after a command. Optional foreground-only live updates use the read-only Home Assistant WebSocket subscription; no recurring polling. If live status is unavailable, manual refresh remains available. The status line and the settings screen also provide a refresh action. Pull down from the top to reveal a mint-green refresh indicator. The previous status remains visible while refreshing; controls are disabled until the new snapshot arrives. Screenshots are allowed in the main views; the connection dialog containing credentials remains protected.

**Safe operation:** actual physical doors can be operated. Confirm the selected entity and test each access point in your installation before relying on it. Device compatibility varies; comprehensive real-device validation and independent security auditing are not established, particularly for the newly added live status and multiple-instance features. A successful command confirms that HA accepted the request, not the physical door position. No automatic retries; after an ambiguous failure check the real door before trying again.

## Further features

Choose individual access icons, dark/light/system appearance and compact cards. Keep separate encrypted profiles for named Home Assistant instances and switch between them on the home screen or in Settings. Reverse optional binary sensor states when needed, and enable haptic feedback if desired. In Settings → Backup and restore, export a password-encrypted configuration file or restore it on another device. The backup includes tokens, so keep the file and password private; restoration replaces saved connections and settings only after confirmation. Pin a launcher shortcut to open an access card (never to execute a command). Optionally enable app-icon quick shortcuts in Settings → Home screen. To add a timestamped read-only widget, long-press an empty space on the Android home screen, choose Widgets → HA Door Control and select an access. Tap the widget to open the corresponding access in the app. Widgets use only existing foreground reads and never poll in the background. The last reported status is not proof of the current physical state. Use connection diagnostics and a manual GitHub update check.

[Setup guide and device capability matrix](docs/SETUP.md) · [Privacy / Datenschutz](docs/PRIVACY.md)

## Download

[Download the latest signed APK from GitHub Releases](https://github.com/KoLSMS/ha-door-control/releases/latest). Android 11 or newer. Updates retain your configuration when installed over a previous version signed with the same project key.

## Releases

See [CHANGELOG.md](CHANGELOG.md) for all version notes. Add new release notes to the top of that file under a version heading (`## VERSION`). Use `python3 scripts/release-notes.py VERSION` to extract the matching release notes for GitHub.

Signed binary archives use the single [`signed-assets`](https://github.com/KoLSMS/ha-door-control/tree/signed-assets) branch. Each release adds an immutable commit on that branch, with the signed APK and checksum only. The release workflow checks out the exact asset commit SHA, not the floating branch name. Do not create per-version asset branches; the distinct GitHub release tags and their downloadable assets remain unchanged. Never store signing keys or passwords in this archive.

## Security and privacy

Live profiles and the token are encrypted with Android Keystore and AES-256-GCM. Direct HTTPS and normal Android certificate validation are required. No redirects, no tracking, no logs of tokens or entity data. Commands are fixed allowlisted services with exact entity targets, preflight checks, foreground/unlocked-phone checks and a duplicate-action guard. Authentication can be required individually. Prefer a separate non-admin HA account; tokens can have wider rights than the configured doors. See [SECURITY.md](SECURITY.md).

## Build

Android 11+; JDK 17, Android SDK 35, Gradle 8.13. Open in Android Studio or use `gradle :app:assembleRelease`. Run `scripts/test-model.sh` for model and action-policy tests. The public release APK is non-debuggable and signed with the project's dedicated signing key. CI also compiles the source independently using the Android SDK and JDK (without Maven dependencies) and verifies the published APK; the public signed asset is built separately using the documented local Android toolchain. Private signing material is never included here.

The two earliest historical builds used temporary signatures. If Android reports a signing mismatch when upgrading from one of those builds, uninstall that old build first; this removes its local data. All project-signed updates retain the existing configuration.

No real credentials, entity IDs, device logs, signing files or APK signing passwords may be committed.

Licensed under Apache-2.0. Not affiliated with or endorsed by Home Assistant or the Open Home Foundation.

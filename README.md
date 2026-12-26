<p align="center">
  <img src="docs/logo.png" alt="HA Door Control" width="128" />
</p>

<h1 align="center">HA Door Control</h1>

<p align="center">
  <a href="https://www.android.com/"><img src="https://img.shields.io/badge/Android-11%2B-3DDC84.svg" alt="Android 11+" /></a>
  <a href="https://github.com/KoLSMS/ha-door-control/actions/workflows/quality.yml"><img src="https://github.com/KoLSMS/ha-door-control/actions/workflows/quality.yml/badge.svg?branch=develop" alt="Android quality checks" /></a>
  <a href="https://github.com/KoLSMS/ha-door-control/releases"><img src="https://img.shields.io/github/downloads/KoLSMS/ha-door-control/total.svg" alt="Release asset downloads" /></a>
  <a href="https://ko-fi.com/kolsms"><img src="https://img.shields.io/badge/Buy%20me%20a%20coffee-Ko--fi-FF5E5B.svg?logo=ko-fi&logoColor=white" alt="Buy me a coffee" /></a>
</p>

<p align="center">
  A free, unofficial, open-source Android app for controlling <strong>doors, gates, garage doors and smart locks</strong> through Home Assistant.
</p>

<p align="center">
  <strong>No ads. No tracking. No developer-operated cloud services.</strong>
</p>

<p align="center">
  <a href="https://github.com/KoLSMS/ha-door-control/releases/latest">Download the latest stable APK</a> ·
  <a href="https://github.com/KoLSMS/ha-door-control/releases">All releases</a> ·
  <a href="docs/SETUP.md">Setup guide</a> ·
  <a href="docs/PRIVACY.md">Privacy policy</a> ·
  <a href="https://kolsms.info/projekte/ha-door-control.html">Project website</a>
</p>

## Download and compatibility

**Current release: [Version 2.2.1](https://github.com/KoLSMS/ha-door-control/releases/latest)**

- **Minimum Android version:** Android 11 (API 30).
- **Target SDK:** Android 16 (API 36).
- **Languages:** English and German. The app automatically follows Android's preferred supported language and uses English as its default fallback. Names supplied by the user or Home Assistant are not translated.
- **Home Assistant:** A reachable HTTPS server and a long-lived access token are required.
- **Updates:** Install the new project-signed APK over the previous version to keep your saved configuration. You do not need to uninstall it. The version code increases with each release; Android does not normally allow downgrading in place.

Official APKs and SHA-256 checksums are available on GitHub Releases. The app is currently distributed through GitHub. F-Droid inclusion is being prepared; the app is not yet listed on F-Droid or Google Play.

## Features

### Access management

- Add, edit, delete and reorder any number of access points.
- Choose individual names and icons; reorder with drag handles or arrow buttons.
- Search for and select compatible entities directly from Home Assistant. Potentially related status entities are suggested by matching entity-ID prefixes and device classes; each choice remains manual.
- Optionally display door or gate position, lock state, device availability and battery percentage. Unconfigured status fields are hidden.
- Reverse the interpretation of optional binary sensors when required.
- Manage multiple named Home Assistant instances with separate encrypted connections and access profiles.

### Supported devices

| Home Assistant entity | Actions |
| --- | --- |
| `button` | Press (including ESPHome door openers) |
| `input_button` | Press a dedicated button helper connected to an access automation |
| `lock` | Unlock, lock and open the latch where supported |
| `cover` | Open, close and stop where supported |
| `switch` | Turn on a dedicated, automatically resetting relay |
| `script` | Run a dedicated access script |

Compatibility is based on the capabilities reported by Home Assistant, not the manufacturer of the device. Configure a safe automatic pulse or reset for relay-based openers within Home Assistant itself; the app does not turn the relay back off.

### Status and interface

- A clean access overview with neutral action buttons and status information. Command acknowledgements disappear after three seconds; warnings remain visible.
- Compact grouped settings cards with subtle dividers, independent row actions and light/dark appearance.
- Refresh when opening the app, by pulling down, via the status line or from Settings. A fresh status is also requested after a completed command.
- An optional foreground-only, read-only WebSocket subscription for live status changes. No recurring status polling.
- Optional battery percentage with foreground live updates and a warning color for values of 20% or less.
- Light, dark and system appearance, compact cards, semantic status colors and optional haptic feedback.
- Accessible headings, settings and refresh actions; potentially stale states are cleared following an interrupted command.

### Home screen integration

- **Compact widget:** A resizable, read-only 2 × 1 target widget displaying the selected access, its last reported status and timestamp.
- **Pinned shortcuts:** Open a specific access card from the Android home screen.
- **App icon shortcuts:** Optionally display up to four accesses from the active Home Assistant instance when long-pressing the app icon.

Widgets and shortcuts never send door commands directly. Widgets use available app status snapshots rather than background polling. Tap a widget to open its access in the app. The Android launcher may display selected access names and cached status information to anyone who can see the home screen.

### Backup and maintenance

- Manually export and restore a password-encrypted configuration backup, including connections, access tokens, access profiles and app preferences. Older backup formats can be restored.
- Local diagnostics with predefined error categories and timestamps, without raw sensitive logs.
- Manually check for new GitHub releases from Settings.

## Getting started

1. Download and install the [signed APK](https://github.com/KoLSMS/ha-door-control/releases/latest).
2. Open the app and configure your **Home Assistant connection** using the server's HTTPS base address and a long-lived access token. The form provides a direct link to your server's profile security page to create a token.
3. Check and save the connection.
4. Open **Settings → Manage access points** and add your first door, gate or smart lock. Select its device type and command entity, then optionally configure status entities, battery status and safety preferences. Verify suggested matches before selecting them.
5. Check the displayed status and test each access deliberately while present at the device.

No example doors or simulated devices are preconfigured. See the [setup guide](docs/SETUP.md) for additional information.

## Security and privacy

HA Door Control is designed to communicate directly with your Home Assistant instance over HTTPS. It does not need a developer account or a separate backend.

- Connections, access profiles and tokens are encrypted on-device using Android Keystore and AES-256-GCM.
- Each access can require confirmation, device authentication (biometrics or screen lock), or both.
- Actions use predefined Home Assistant services and exact entity targets, with capability, availability and foreground checks. Commands are not automatically retried.
- Authorization is checked again after connection setup, immediately before writing the command body.
- The credential form is protected from screenshots. The main views can be captured.
- Configuration backups use AES-256-GCM and PBKDF2-HMAC-SHA256 with a user-selected password. Backups contain tokens and must be kept private. Restoring replaces the existing configuration only after explicit confirmation.
- The optional manual update check contacts GitHub without sending Home Assistant credentials. Diagnostics are stored locally unless you explicitly export them.

**Physical access safety:** A successful Home Assistant command acknowledgement is not proof that a door has opened, closed or locked. After an interrupted or ambiguous command, check the actual access before trying again. Test each configured device and use appropriate confirmation and authentication settings. Prefer a separate non-admin Home Assistant account where possible. Compatibility across all devices and independent security auditing are not established.

Read the [privacy policy](docs/PRIVACY.md) and [security policy](SECURITY.md) for more information.

## Building and contributing

The app is written in Java using the Android SDK, with no external runtime dependencies.

- JDK 17 and a compatible Gradle installation (Gradle 8.13 for the configured Android Gradle Plugin).
- Install Android SDK Platform 36 and Build Tools 36.0.0 for version 2.2.1.
- Open the project in Android Studio or build it using `gradle :app:assembleRelease`.
- Run the model and security regression suite with `bash scripts/test-model.sh`.
- Run the independent Android SDK build with `bash scripts/verify-android-source.sh` (requires the configured SDK and build-tools).

GitHub Actions runs automated tests and independently compiles the source. Published APKs are non-debuggable and signed separately using the project's dedicated signing key. Release workflows verify their certificate, version and SHA-256 checksum before publication. Signing keys and passwords are never committed. A proposed F-Droid build recipe and store metadata are available; see the [F-Droid preparation guide](docs/FDROID.md). Independent reproduction by F-Droid is still pending.

Read the [contribution guide](CONTRIBUTING.md) and [release quality checklist](docs/QUALITY.md) before proposing changes.

Feedback, feature requests and bug reports are welcome through [GitHub Issues](https://github.com/KoLSMS/ha-door-control/issues). Do not include real tokens, private server addresses, sensitive entity IDs, raw device logs, signing material or personal screenshots in public reports. Report security vulnerabilities through the [private reporting channel](SECURITY.md).

## Releases and version history

See [CHANGELOG.md](CHANGELOG.md) for the consolidated version history and [GitHub Releases](https://github.com/KoLSMS/ha-door-control/releases) for downloads.

Release notes are maintained in one changelog; signed APKs and checksums are archived through immutable commits on the existing `signed-assets` branch. Release workflows reference the exact signed asset commit instead of creating per-version asset branches.

## Support

If HA Door Control helps you manage access to your smart home and you'd like to buy me a coffee:

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/kolsms)

The app is completely free and donations are entirely optional.

## License

[Apache License 2.0](LICENSE).

HA Door Control is an independent project. It is not affiliated with or endorsed by Home Assistant or the Open Home Foundation.

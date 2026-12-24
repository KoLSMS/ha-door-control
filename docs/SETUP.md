# Setup guide

## Install and connect

1. Download the latest [signed APK](https://github.com/KoLSMS/ha-door-control/releases/latest) and install it on Android 11 or newer. Updates signed by the project can be installed over the existing installation; do not uninstall first.
2. On first launch there are no preconfigured access points. Open **Home Assistant connection**, enter the HTTPS base address of your Home Assistant server and create a long-lived access token using the link to your server's profile page. Paste it into the protected form.
3. Check and save the connection. In **Settings → Manage access points**, add an access, select its type and command entity, and optionally select a door contact, lock, availability or battery percentage sensor. Suggested matches use entity-ID prefixes and device classes; inspect each entity before selecting it. Choose an icon and safety options.
4. Save, check the device's reported status and deliberately test each action while present at the access. A command acknowledgement is not proof of movement. A relay must automatically reset in Home Assistant itself.
5. The main view displays your configured accesses. Swipe down to refresh; after a completed command the app also requests a fresh snapshot. Optional live status uses a foreground-only WebSocket subscription with bounded reconnect attempts. Refresh manually if live status is unavailable.
6. In **Settings → Home Assistant instances**, add another connection or switch to an existing one. Accesses and tokens stay separate. Only the selected installation is active.
7. Settings offers light, dark and system appearance, compact cards, and optional haptic feedback.
8. **Settings → Check for updates** checks GitHub Releases. Installation remains under Android's control.

## Device support

| Home Assistant entity | Actions | Notes |
|---|---|---|
| `button` | Press | ESPHome or another HA button |
| `input_button` | Press | Dedicated button helper connected to an access automation |
| `lock` | Lock, unlock, open | Latch opening requires feature support; distinct commands |
| `cover` | Open, close, stop | Only when the integration reports the capability; check safe operation |
| `switch` | Turn on | Dedicated automatically resetting relay only |
| `script` | Run | Dedicated access script only |

Compatibility depends on Home Assistant entity capabilities rather than the brand. Version 2.1.0 is a stable release accepted after maintainer testing on a real Android device; the project originated from a working ESPHome opener and smart lock installation. No complete compatibility matrix or device certification is claimed. Verify your own setup.

## Optional status

Unconfigured status fields are hidden. Optional binary sensors can use reversed on/off interpretation where needed. Select a sensor reporting a percent unit for battery status. Valid battery values are displayed from 0 to 100%; values at or below 20% have a warning color. Missing or invalid readings appear as unknown.

## Home screen integration

- **Widget:** Press and hold a free area on your Android home screen, choose Widgets → HA Door Control and select an access. The compact, resizable widget displays its last reported status and timestamp. Tap it to open the corresponding access in the app and refresh.
- **Pinned shortcut:** Edit an existing access to create a shortcut that opens its card.
- **App icon shortcuts:** Enable these in Settings to show up to four accesses from the active instance.

Widgets and shortcuts never send commands directly. Widgets do not poll in the background. Names and cached states may be visible on your home screen.

## Backup and restore

Use **Settings → Backup and restore** to manually create a password-encrypted configuration file or restore an existing one. The backup includes tokens, so protect the file and use a strong unique password of at least 12 characters. Restoring replaces the existing configuration only after explicit confirmation. Review safety options after restoring.

See the [privacy policy](PRIVACY.md), [security policy](../SECURITY.md) and [release quality checklist](QUALITY.md) for additional information.

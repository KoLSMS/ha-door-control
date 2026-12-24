# Einrichtung / Setup

1. Install the latest [signed APK](https://github.com/KoLSMS/ha-door-control/releases/latest).
2. Open the app and choose **Home Assistant connection**. Enter the direct HTTPS address of your Home Assistant. The token button opens the server profile page; generate a long-lived token there and paste it into the protected form.
3. Check the connection. In **Settings → Manage access points**, add an access, select its type and the command entity, and optionally select a door contact, lock, availability and battery percentage sensor. Suggested matches use entity-ID prefixes and device classes; inspect the actual entity before selecting it. Choose an icon and security options. Use the actual integration's state semantics.
4. Save, check the device's reported status and test deliberately while present at the access. A command acknowledgement is not proof of movement. A relay must automatically reset in Home Assistant itself.
5. The main view displays your configured accesses. Swipe down to refresh; after a command the app also requests one fresh snapshot. Enable optional foreground live status in Settings if the server supports the subscription. If the subscription drops, refresh manually.
6. In Settings → Home Assistant instances, add another connection or switch to an existing one. Accesses and tokens stay separate. Only the selected installation is active.
7. Settings → Appearance offers dark/light/system modes and compact cards. Editing an existing access offers a launcher shortcut that only opens the app to its card.
8. Settings → Check for updates checks the published GitHub version; installation stays under Android's control.

## Device support

| Home Assistant entity | Actions | Notes |
|---|---|---|
| button | press | ESPHome or another HA button |
| input_button | press | Dedicated button helper connected to an access automation |
| lock | lock/unlock/open | Latch opening requires feature support; distinct commands |
| cover | open/close/stop | Only when the integration reports the capability; check safe operation |
| switch | turn on | Dedicated automatically resetting relay only |
| script | turn on | Dedicated access script only |

Compatibility is defined by Home Assistant entity capabilities, not all brands or models. The original user installation has exercised the earlier app with an ESPHome opener and smart lock. The new multi-instance, appearance, shortcut and live-status features still require practical testing on real installations. Do not assume a specific device model is certified.

## Battery status

Select a Home Assistant sensor with the percent unit for the optional battery row. Battery values are displayed only when they are valid numbers from 0 to 100. A missing or invalid reading is shown as unknown. The widget remains unchanged.

## Interface illustration

![Schematic interface with generic sample accesses and settings](interface-preview.png)

This is an explanatory illustration, not a screenshot of a real installation. Actual screenshots of the new version will be added after on-device verification.

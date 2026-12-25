# Changelog — HA Door Control

All published versions are documented here, newest first. Historical entries describe the version at the time of its release. Future releases should add one new section at the top, written in English only.

## 2.2.1

- Fix command acknowledgements that remained visible indefinitely.
- Show a neutral, localized acknowledgement specific to the requested command and dismiss it after three seconds; keep errors and uncertain outcomes visible.
- Keep command authorization, device status verification, connection handling and stored configuration unchanged.
- Increase the version code for in-place updates.

## 2.2.0

- Stable release of the maintainer-tested compact settings layout from 2.1.1-rc.1.
- Group settings by category with shared rounded cards, subtle dividers and reduced spacing; retain accessible individual actions.
- Add English and German store metadata and a proposed reproducible F-Droid build recipe.
- Preserve the existing package ID, signing certificate, connections, access profiles and safety behavior. No functional changes from the tested release candidate.
- Increase the version code for in-place updates.

## 2.1.1-rc.1

- Group settings rows in shared rounded cards by category, with subtle inset dividers and reduced spacing.
- Preserve individual row actions, accessibility labels, minimum touch targets, and light/dark appearance.
- No changes to device commands, authorization, connections, stored configuration or widgets.

## 2.1.0

- Stable release of the successfully tested 2.1.0 release candidate.
- Optional battery percentage status with live updates and a low-battery color at 20% or less.
- Related-entity suggestions in optional sensor and lock pickers; no automatic selection.
- Support dedicated Home Assistant input-button helpers with existing action safeguards.
- Preserve existing configurations and support restoring previous backup formats.
- No functional changes from 2.1.0-rc.1. Version code increased for in-place updates. The compact widget is unchanged.

## 2.1.0-rc.1

- Show possible related entities in optional sensor and lock pickers using matching object-ID prefixes and Home Assistant device classes. Suggestions are never automatically selected; the full compatible list remains searchable.
- Add an optional percentage-based battery sensor per access, including foreground live status and a low-battery color at 20% or less. Unconfigured battery fields remain hidden; the compact widget is unchanged.
- Support dedicated Home Assistant input-button helpers through an allowlisted press action with existing confirmation, authentication, availability and foreground safeguards.
- Preserve existing configurations and support importing older encrypted backup payloads. Newly written backups include the battery entity.
- Add regression tests for helper actions, matching hints, malformed battery values and backup migration.
- Keep English and German translations aligned.

## 2.0.0

- Stable release of the tested 2.0.0 release candidate, targeting Android 16 (API 36).
- Improved command authorization immediately before request-body transmission and fresh status after interrupted commands.
- Improved accessibility of headings, settings and the refresh action.
- Expanded automated security regression tests and independent Android SDK compilation.
- Preserve the compact read-only widget, existing access profiles, settings and project signing identity.
- No functional changes from 2.0.0-rc.1; the version code increases to support an in-place update.

## 2.0.0-rc.1

- Recheck foreground authorization after opening the HTTPS request stream, before writing the command body.
- Clear stale access states after an interrupted command and request a fresh status on return, even without live status.
- Improve accessibility of page headings, access cards, settings rows and the refresh action.
- Add cancellation/no-retry regression tests and an independent CI build targeting Android 16 (API 36).
- Document the release checklist, private screenshot procedure and reproducible-build considerations for F-Droid.

## 1.6.1

- Compact 2 × 1 target widget with reduced padding, shorter status labels and an abbreviated last-reported timestamp.
- Position and lock states use the same semantic colors as the app; accessibility descriptions retain the full state labels.
- Widgets remain resizable and read-only; existing widget placements may need manual resizing in the launcher.

## 1.6.0

- Configurable Android home-screen access widget with a timestamped, read-only snapshot of position, lock state or availability. Updates use existing foreground reads and live events; no scheduled polling or background commands.
- Optional app-icon quick shortcuts for up to four accesses in the active instance. Existing individually pinned shortcuts continue to open the intended access, never execute a command.
- Navigation resolves a unique opaque access identifier and selects the corresponding instance. Removed or ambiguous access identifiers cannot trigger a command.
- Widgets and launcher opt-in settings are device-local and not part of portable backups. Launcher-visible names and widget status are disclosed before enabling.

## 1.5.0

- Optional reversed binary sensor interpretation per access. Unknown or unavailable states remain unchanged; the availability preflight uses the same configured interpretation, and confirmation and authentication requirements remain in place.
- Optional instance names and a direct instance switcher on the home screen when multiple servers exist.
- Optional haptic feedback on action-button taps, independent of the actual device state.
- Manually export and restore all connections, tokens, access profiles and app preferences using a password-encrypted backup file (AES-256-GCM, PBKDF2-HMAC-SHA256). Restore requires explicit confirmation before replacing existing configuration.
- Existing installations keep their configuration. Diagnostics and operating-system shortcuts are not included in backups.

## 1.4.1

- Clear, action-specific confirmation questions for opening, unlocking, locking, closing, stopping, and operating relays and scripts.
- More natural German and English wording for setup, authentication, connection status, errors and action feedback. Actual device state remains explicitly unconfirmed when an action is accepted.
- Removed redundant About text and duplicate settings heading; kept safety, privacy and optional sensor guidance.
- No changes to command authorization, biometric checks, networking, stored settings or signing.

## 1.4.0

- Optional foreground live status now reconnects automatically with five progressively delayed attempts. On loss, previously reported states are cleared. No polling or command retries.
- Local error journal with up to 50 fixed technical categories and UTC timestamps, manual text export and deletion. Best-effort generic crash marker, without exception details.
- Rounded dark/light dialogs, grouped settings, graphical icon previews and improved spacing and large-font readability.
- Existing credentials, access profiles and command security remain unchanged.

## 1.3.2

- Required fields are clearly marked with an asterisk in access setup and new Home Assistant connections. Existing connections can keep their saved token.
- Optional sensor labels are simplified; a separate sensor information dialog explains the expected states.
- Access management cards show only the access name and type, without entity IDs. Drag-and-drop and arrow sorting are unchanged.
- Command handling, security checks and stored configuration remain unchanged.

## 1.3.1

- Harden foreground live status: close sockets off the UI thread, cancel on pause/stop, and ignore callbacks belonging to an older connection or activity.
- Coalesce bursts of live updates and skip unchanged reported states to reduce UI work. No polling or automatic action retries.
- Relay and script safety notes appear only for the corresponding access type.
- The exact cause of sporadic crashes could not be confirmed without device logs.
- Existing credentials, server profiles and command security remain unchanged.

## 1.3.0

- Individual access icons; dark, light and system appearance; compact cards.
- Separate encrypted Home Assistant instance profiles, preserving the original profile during migration.
- One status refresh after a command; optional foreground-only read-only WebSocket status.
- Connection diagnostics, explicit GitHub update check and launcher shortcuts that only open an access card.
- Supported cover devices gain a separate stop action.
- Setup, privacy documentation, logo and issue templates.
- Automated build and model validation; practical device tests remain necessary for new features.

## 1.2.1

- All access action buttons use the same neutral background and brief touch feedback, so no command appears active at rest.
- Mint indicates positive states, orange indicates open, unlocked, transitional or unknown states, and red indicates unavailable or jammed devices.
- Layout, command handling, security checks and saved settings are unchanged.

## 1.2.0

- Compact status rows with clear, localized labels and color-coded values.
- No default “reachable” claim: device problems remain visible; only configured optional status sources are displayed.
- Smart lock and gate actions appear side by side with icons when space permits; accessible stacked layout at larger font sizes.
- Existing access profiles, credentials and security checks remain unchanged.

## 1.1.0

- Minimal access overview: control and current status only.
- Settings gear in the top-right corner, with Home Assistant connection, access management, refresh and app information.
- Add, edit, delete and reorder access points in management, with drag handles and accessible arrow alternatives.
- Existing credentials and access profiles remain unchanged.

## 1.0.0

**First regular GitHub release**

- Clean version label without development or preview wording.
- Signed Android APK for Android 11 and newer; existing Home Assistant configuration is preserved on update from the project-signed builds.
- Direct Home Assistant access control, optional confirmation and device authentication, status refresh and encrypted credentials.
- No changes to command transport, authentication or storage. No ads or tracking.

**Verification:** Automated model and build tests and APK signature checks. Compatibility with every installation has not been validated; no Play Store publication or certification is claimed.

## 0.1.0-alpha.7

**Pre-release · Visible pull-to-refresh and simplified overview**

- A mint-green circular progress indicator follows a pull-down gesture and remains visible during the Home Assistant status request.
- The previous snapshot remains visible while refreshing; controls are disabled during the request. The indicator also appears for manual and startup refreshes, including quick responses. Short or cancelled gestures do not trigger a request.
- Demo mode, sample profiles, simulation controls and simulation code are removed. Only outdated demo preferences are removed on upgrade; encrypted real access profiles and credentials remain untouched.
- No recurring polling and no changes to the physical command transport or authorization.

**Update:** Install over alpha.6 using the same project signature. Android 11+. Device testing remains pending.

## 0.1.0-alpha.6

**Pre-release · Easier access-token setup**

- Open the Home Assistant profile security page directly from the connection form.
- The link uses only the validated HTTPS server address and the fixed /profile/security path. No access token is included.
- German and English guidance explains how to create and paste a long-lived access token.
- The connection form remains open during normal browser navigation; no automatic connection or command is sent by the link.

**Update:** Install over alpha.5 with the same application ID and project signing key. Saved configuration and door control remain unchanged. Android 11+. Device testing remains pending.

## 0.1.0-alpha.5

**Pre-release · Clean start & universal access points**

- Fresh installations start with an empty access overview and a Home Assistant connection button.
- Example doors, gates and locks appear only in the explicitly selected demo mode.
- Returning from demo mode also works without a Home Assistant connection.
- Consistent access-point terminology in English and German.
- Updates from earlier previews return to the normal overview; all saved real and demo profiles remain stored separately.
- Screenshot protection for credentials and live-command security are unchanged.

**Update:** Install over alpha.4 (same application ID and project signing key, increased version code). No uninstall should be needed. Android 11+. Device testing remains pending.

## 0.1.0-alpha.4

**Pre-release · Screenshot fix**

- Screenshots are now permitted in the main live and demo views for testing and feedback.
- The Home Assistant credential dialog still blocks screenshots, including before its first visible frame.
- No changes to door actions, authentication or stored profile schema.

**Update:** Install over alpha.3; same application ID and project signing key, increased version code. No uninstall should be needed. Android 11+. This remains an alpha; practical device tests are pending. Review screenshots for personal entity names before sharing.

## 0.1.0-alpha.3

**Pre-release · First functional Home Assistant control**

- Real ESPHome/button commands, smart lock latch opening (if supported), unlock/lock, relay switch-on, dedicated scripts and cover open/close.
- Per-door confirmation and optional strong biometric/device credential authentication.
- Foreground and unlocked-device checks, allowlisted commands, entity preflight, no automatic retries.
- Encrypted profiles, searchable entities, read-on-open and pull-to-refresh, separate demo.
- Dedicated project signing key; non-debuggable APK.

**Install:** Android 11+. Use only safely self-resetting relays. Uninstall alpha.1 or alpha.2 before using this first permanently project-signed build if Android reports a signing mismatch. Previous local preview data will be removed. Use only your own Home Assistant and correctly configured devices. No real-device/physical-door tests have been completed. An accepted server request does not prove a door opened; if the request times out, verify the physical door before retrying.

## 0.1.0-alpha.2

**Pre-release · Read-only Home Assistant preview**

- Direct HTTPS connection, encrypted credentials and live profiles (Android Keystore / AES-GCM).
- Searchable entity picker and optional physical door, lock and availability sensors.
- Status snapshots on opening the live view or manually refreshing, no periodic polling.
- Offline demo remains separate; no real door commands and no active biometric authorization yet.
- English and German; Android 11+.

This is a debug-signed technical preview, not a production-signed release. It may require uninstalling the previous alpha and will remove its local demo settings. No live device or physical door control has been tested. Use HTTPS with a trusted certificate and preferably a dedicated non-admin HA account.

## 0.1.0-alpha.1

**Pre-release · Offline technical preview**

- Create, edit, delete and reorder simulated doors, garage doors and smart locks.
- Local demo profiles and optional confirmation dialogs.
- English and German interface, Android 11 or newer.
- No advertising, tracking, Internet permission or real Home Assistant connection.
- No door-opening commands are sent. Biometric authentication is planned, not active.

**Installation:** This APK is debug-signed for demonstration only. It is not a production-signed release. An uninstall may be necessary when migrating to future builds signed with the project's permanent key, which deletes local demo settings. No real-device installation or live door test has been completed.

Source: Apache-2.0. Unofficial community project, not affiliated with Home Assistant.

---


# Privacy policy

[German translation](PRIVACY.de.md)

HA Door Control is an unofficial Android client. No advertising SDKs, analytics, tracking, developer cloud or background location services are included.

- Connection URLs, access tokens, access names and associated entity IDs (including optional battery sensors) are saved on the device in an AES-GCM authenticated encrypted document using Android Keystore. Each Home Assistant instance has a separate profile. No automatic backup or export is performed. A manual password-encrypted backup can include all saved connections, tokens, instance names, access profiles and app settings. The file is written only through the Android document picker to the location you select, which may be a cloud provider you choose. The app does not upload backups itself. The backup password is not saved. Keep the file and a strong, unique password private. Restore requires explicit approval before replacing existing configuration. Diagnostic history, widgets and launcher shortcut opt-ins are not included.
- Status requests and explicitly authorized commands travel directly to the selected Home Assistant server via HTTPS. Optional foreground live status uses the same server via TLS WebSocket. The app does not send Home Assistant credentials or entity information to GitHub.
- The optional manual update check contacts GitHub's public releases API with normal network metadata (such as IP address and HTTP user agent). Opening GitHub or the token creation page launches your browser; the destination's privacy policy applies.
- If you choose a launcher shortcut or enable app-icon quick shortcuts, Android shares the access label and an opaque access identifier with the launcher. An optional widget also displays the selected access name, last reported availability/position/lock state and timestamp. Widget bindings store only opaque access identifiers in app-private preferences; the launcher retains the displayed snapshot. These are visible to anyone who can see your home screen. No widget or shortcut executes a command, and widgets perform no background network requests.
- Android's device authentication is used for optional biometric checks. The app does not collect fingerprints or face images.
- Select the relevant instance, then use Settings → Home Assistant connection → Remove stored connection to delete its saved connection and access points. Uninstalling removes local app data. Revoke its long-lived token in Home Assistant if it is no longer needed.
- The local technical error journal stores up to 50 predefined error categories and UTC minute timestamps. It contains no connection addresses, tokens, entity IDs, access names or raw exception text. It can be deleted or explicitly exported through the Android file picker; nothing is sent automatically.
- Reports submitted to the public GitHub repository are public. Do not include real addresses, tokens, entity IDs, device logs or private screenshots.

For general questions, use [GitHub Issues](https://github.com/KoLSMS/ha-door-control/issues). Report security vulnerabilities using the [private reporting channel](../SECURITY.md).


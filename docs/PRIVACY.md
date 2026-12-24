# Privacy / Datenschutz

HA Door Control is an unofficial Android client. No advertising SDKs, analytics, tracking, developer cloud or background location services are included.

- Connection URLs, access tokens, access names and associated entity IDs are saved on the device in an AES-GCM authenticated encrypted document using Android Keystore. Each Home Assistant instance has a separate profile. No automatic backup or export is offered.
- Status requests and explicitly authorized commands travel directly to the selected Home Assistant server via HTTPS. Optional foreground live status uses the same server via TLS WebSocket. The app does not send Home Assistant credentials or entity information to GitHub.
- The optional manual update check contacts GitHub's public releases API with normal network metadata (such as IP address and HTTP user agent). Opening GitHub or the token creation page launches your browser; the destination's privacy policy applies.
- If you choose a launcher shortcut, Android shares the access label and an opaque access identifier with the launcher. It cannot execute a door command by itself.
- Android's device authentication is used for optional biometric checks. The app does not collect fingerprints or face images.
- Remove an instance from Settings → Home Assistant connection to delete its saved data. Uninstalling removes local app data. Revoke its long-lived token in Home Assistant if it is no longer needed.
- The local technical error journal stores up to 50 predefined error categories and UTC minute timestamps. It contains no connection addresses, tokens, entity IDs, access names or raw exception text. It can be deleted or explicitly exported through the Android file picker; nothing is sent automatically.
- Reports submitted to the public GitHub repository are public. Do not include real addresses, tokens, entity IDs, device logs or private screenshots.

Questions: https://github.com/KoLSMS/ha-door-control/issues

## Deutsch

Die App speichert Verbindungen und Zugänge verschlüsselt auf dem Gerät. Statusabfragen und ausdrücklich ausgelöste Befehle gehen direkt an die ausgewählte Home-Assistant-Instanz; der optionale Live-Status läuft nur im Vordergrund. Werbung, Tracking und Entwickler-Cloud sind nicht eingebunden. Die manuell ausgelöste Updateprüfung kontaktiert GitHub, aber überträgt keine Home-Assistant-Zugangsdaten. Startbildschirm-Verknüpfungen geben den gewählten Namen an den Android-Launcher weiter. Biometrie wird durch Android verarbeitet. Das lokale Fehlerprotokoll speichert bis zu 50 feste technische Fehlerkategorien und UTC-Zeitpunkte (minutengenau), keine Serveradressen, Token, Entitäts-IDs, Zugangsnamen oder originalen Fehlermeldungen. Es ist löschbar und wird nur auf ausdrücklichen Wunsch über die Android-Dateiauswahl exportiert. Verbindungen können in den Einstellungen einzeln entfernt werden; widerrufe nicht mehr benötigte Token in Home Assistant.

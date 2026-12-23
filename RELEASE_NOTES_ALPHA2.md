# HA Door Control 0.1.0-alpha.2

**Pre-release · Read-only Home Assistant preview**

- Direct HTTPS connection, encrypted credentials and live profiles (Android Keystore / AES-GCM).
- Searchable entity picker and optional physical door, lock and availability sensors.
- Status snapshots on opening the live view or manually refreshing, no periodic polling.
- Offline demo remains separate; no real door commands and no active biometric authorization yet.
- English and German; Android 11+.

This is a debug-signed technical preview, not a production-signed release. It may require uninstalling the previous alpha and will remove its local demo settings. No live device or physical door control has been tested. Use HTTPS with a trusted certificate and preferably a dedicated non-admin HA account.

**Deutsch:** Erstmals direkte Home-Assistant-Anbindung im Lesemodus mit Entitätsauswahl, verschlüsselten Zugangsdaten und Statusabfragen ohne Polling. Echte Öffnungsbefehle und Biometrie folgen nach Sicherheitsprüfung. Die temporäre Testsignierung kann eine Neuinstallation erforderlich machen.

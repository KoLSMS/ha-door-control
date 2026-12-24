# Release quality / Release-Qualität

## 2.0.0 preparation

This checklist is a release gate, not a claim that all checks have passed. The stable GitHub release remains available until a signed, tested successor is ready.

- Automated: compile all resources and Java sources using the official configured Android SDK, generate DEX and verify package/target SDK; run the model/security regression suite.
- Android 16: verify edge-to-edge insets, keyboard and dialogs, gesture/back navigation, portrait/landscape, enlarged font and display size; test the compact widget and launcher shortcuts. Also test Android 11 (minimum) and Android 15.
- Connection: initial setup with empty list, invalid token, revoked token, TLS errors, offline/reconnection, switching between instances, foreground/live and manual refresh without scheduled polling.
- Commands: test only with a dedicated test access under supervision. Confirm/cancel, optional device authentication, rapid taps, foreground loss during connection setup, disabled/unavailable entities and interrupted network. Verify no duplicate or background command; an HTTP acknowledgement is not proof of actual movement.
- Storage: update over the previous signed APK, check all settings and accesses survive; test backup with correct/wrong password, corrupted backup, restoring only after explicit confirmation and device locking. Never use real credentials in fixtures.
- Accessibility: keyboard and TalkBack focus, headings, action labels, readable states without relying on color, large text and touch targets.
- Publication: APK certificate must match the installed release, version code must increase, SHA-256 must match, manifest must not be debuggable, no signing key or credentials in the repository. Use the existing changelog rather than creating individual notes files.

Current regression coverage includes command allowlists, cancellation before body transmission, no retry after a failed write, state interpretation, live update coalescing/reconnect, profile separation, portable backup encryption and widget targeting.

## F-Droid feasibility

The project uses the Apache-2.0 license, Java and Android SDK APIs, with no external runtime dependencies, advertising or tracking. A source build and reviewed metadata are required for an F-Droid submission. The current local release path uses ECJ while the CI verification path uses javac; byte-for-byte reproducibility across environments has not yet been established. A reproducible unsigned build verified against the existing signed APK would allow F-Droid to distribute the existing developer signature without disclosure of the private key. A separately signed F-Droid build would not be an in-place update for current GitHub users.

Official references: [inclusion policy](https://f-droid.org/docs/Inclusion_Policy/), [reproducible builds](https://f-droid.org/docs/Reproducible_Builds/), [Android 16 migration](https://developer.android.com/about/versions/16/behavior-changes-16).

No F-Droid or Google Play submission is authorized by this checklist.

## Deutsch

Vor der Freigabe auf echten Geräten: Einrichtung, Aktualisierung ohne Neuinstallation, Verbindungsfehler, Live-Status und manuelles Aktualisieren, Bestätigungen, Biometrie, Abbruch beim App-Wechsel, Sicherung und Wiederherstellung sowie Schriftgröße, Zurück-Geste und das kompakte Widget prüfen. Statusmeldungen sind keine Garantie, dass die Tür tatsächlich bewegt wurde. Türbefehle nur an einem kontrollierten Testzugang ausprobieren.

Für F-Droid ist ein reproduzierbarer Build mit unserer bestehenden Signatur sinnvoll. Andere Signaturen erfordern eine Neuinstallation. Private Schlüssel bleiben vertraulich. Es erfolgt keine Store-Einreichung.

## Screenshots / Bildschirmfotos

Capture only a fresh test installation connected to a synthetic test instance: empty setup, access overview, settings, confirmation dialog and compact widget. Use fictional names and entity IDs; hide server addresses, tokens, device notifications, personal launcher apps and real locations. Do not publish personal screenshots. Do not use fabricated screenshots as proof of testing.

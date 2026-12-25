# Release quality

## Release checklist

This checklist is a release gate, not a claim that all checks have passed. The stable GitHub release remains available until a signed, tested successor is ready.

- Automated: compile all resources and Java sources using the official configured Android SDK, generate DEX and verify package/target SDK; run the model/security regression suite.
- Android 16: verify edge-to-edge insets, keyboard and dialogs, gesture/back navigation, portrait/landscape, enlarged font and display size; test the compact widget and launcher shortcuts. Also test Android 11 (minimum) and Android 15.
- Connection: initial setup with empty list, invalid token, revoked token, TLS errors, offline/reconnection, switching between instances, foreground/live and manual refresh without scheduled polling.
- Commands: test only with a dedicated test access under supervision. Confirm/cancel, optional device authentication, rapid taps, foreground loss during connection setup, disabled/unavailable entities and interrupted network. Verify no duplicate or background command; an HTTP acknowledgement is not proof of actual movement.
- Storage: update over the previous signed APK, check all settings and accesses survive; test backup with correct/wrong password, corrupted backup, restoring only after explicit confirmation and device locking. Never use real credentials in fixtures.
- Command feedback: verify acknowledgement text for each action, neutral styling, three-second expiry during refresh/live updates, and persistence of errors or uncertain outcomes; never treat an acknowledgement as physical state confirmation.
- Accessibility: keyboard and TalkBack focus, headings, action labels, readable states without relying on color, large text and touch targets.
- Publication: APK certificate must match the installed release, version code must increase, SHA-256 must match, manifest must not be debuggable, no signing key or credentials in the repository. Use the existing changelog rather than creating individual notes files.

Current regression coverage includes command allowlists, cancellation before body transmission, no retry after a failed write, state interpretation, live update coalescing/reconnect, profile separation, portable backup encryption and widget targeting.

## Stable release validation

Version 2.2.0 follows maintainer acceptance of the 2.1.1-rc.1 compact settings layout. Automated model and security regression checks and an independent official Android SDK 36 build were completed. The signed release was checked against the independently compiled payload, its signing certificate, version and checksum. This does not establish full device coverage or an independent security audit. The checklist above remains applicable to future releases.

## F-Droid feasibility

The project uses the Apache-2.0 license, Java and Android SDK APIs, with no external runtime dependencies, advertising or tracking. A source build and reviewed metadata are required for an F-Droid submission. Stable releases use the official Android SDK 36 and JDK 17 build from CI, with signing performed separately. The alternative local ECJ build is not the canonical stable build path. Reproducibility in independent F-Droid build environments has not yet been established. A reproducible unsigned build verified against the existing signed APK would allow F-Droid to distribute the existing developer signature without disclosure of the private key. A separately signed F-Droid build would not be an in-place update for current GitHub users.

Official references: [inclusion policy](https://f-droid.org/docs/Inclusion_Policy/), [reproducible builds](https://f-droid.org/docs/Reproducible_Builds/), [Android 16 migration](https://developer.android.com/about/versions/16/behavior-changes-16).

F-Droid inclusion is being prepared; see the [F-Droid preparation guide](FDROID.md). No Google Play submission is planned.

## Screenshots

Capture only a fresh test installation connected to a synthetic test instance: empty setup, access overview, settings, confirmation dialog and compact widget. Use fictional names and entity IDs; hide server addresses, tokens, device notifications, personal launcher apps and real locations. Do not publish personal screenshots. Do not use fabricated screenshots as proof of testing.

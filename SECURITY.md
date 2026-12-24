# Security policy

## Supported versions

Use the [latest stable release](https://github.com/KoLSMS/ha-door-control/releases/latest). Earlier releases remain available for historical reference.

## Device actions

HA Door Control supports real physical device actions only following explicit user interaction, using a fixed domain/action allowlist and exact entity ID. Confirmation defaults to enabled for new profiles; optional strong biometrics or device credentials are checked per action. No automatic retries, no action on startup, no redirect, no silent fallback from latch opening to unlocking. Before a command the app checks the selected HA entity and any configured availability sensor, using its chosen on/off interpretation. An unknown or unavailable reading from a configured availability sensor blocks commands. Optional door position, lock and battery sensors are informational; door-opening button entities and input-button helpers can legitimately report an unknown state before their first press. The phone must be unlocked and the activity foregrounded before sending. Once a request has been transmitted, it cannot be recalled; a timeout or ambiguous server response may mean it already happened. Check the physical door first.

## Credentials and local data

Credentials and live profiles use authenticated AES-GCM encryption with a non-exported Android Keystore key; automatic Android backup is disabled. Optional manual backup files contain access tokens and are encrypted with AES-256-GCM using a password-derived key (PBKDF2-HMAC-SHA256, 600,000 iterations, random salt and nonce). A strong unique password is essential; keep backup files and passwords private. Imported files are authenticated and validated before replacement is confirmed. The connection dialog blocks screenshots; main views allow them. Review screenshots for personal entity names before sharing. Credentials are only sent to the configured direct HTTPS origin, with normal certificate and hostname verification. A Home Assistant token may have wider permissions than selected doors; revoke it in Home Assistant if the phone is lost. For relay devices configure a safe momentary/pulse action on the HA side; the app sends only turn_on.

## Home screen integration

Widgets and launcher shortcuts only navigate to a uniquely selected access in the main activity. They do not execute device commands or perform background status requests. An opted-in widget can expose a timestamped previous status on the home screen, which may be outdated; it is not proof of the current physical door or lock condition. The usual foreground, confirmation, biometric and availability checks apply to any subsequent explicit action.

## Reporting vulnerabilities

Never include access tokens, private URLs, real entity IDs, private logs, or signing keys in issues, pull requests, screenshots or commits. Use GitHub's [private vulnerability reporting](https://github.com/KoLSMS/ha-door-control/security/advisories) to report security issues confidentially to the maintainer. Select **Report a vulnerability** while signed in. If the private reporting option is unavailable, open a non-sensitive issue requesting a private contact channel without disclosing vulnerability details. Do not disclose exploitable details in public issues. Compatibility depends on the device and Home Assistant configuration. Comprehensive interoperability validation and an independent security audit are not established; verify physical operation before relying on the app.

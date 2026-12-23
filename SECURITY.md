# Security

Alpha 2 provides read-only HTTPS snapshots. It cannot issue commands to Home Assistant. The client exposes only GET /api/states, refuses redirects, uses the Android TLS trust store without certificate bypasses, limits response size, and stores credentials and live profiles in an authenticated AES-GCM envelope under an Android Keystore key. App backup is disabled. Credentials are only transmitted to the explicitly configured HA HTTPS origin. A Home Assistant token may have wider permissions than the entities selected in this app; revoke it in Home Assistant if the phone is lost.

Never include access tokens, private URLs, real entity IDs, personal logs, or signing keys in issues, pull requests, screenshots or commits. Report security issues privately to the maintainer; do not publish exploit details in public issues. A dedicated private reporting channel will be configured before real-device commands are released.

Live commands must be explicit, allowlisted, confirmed when configured, never automatically retried, and never triggered on app startup or by demo interactions. Authentication and lifecycle behavior require real-device testing before write support.

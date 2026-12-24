# Contributing to HA Door Control

Feedback, bug reports and improvements are welcome.

- Search [existing issues](https://github.com/KoLSMS/ha-door-control/issues) before opening a new one. Include the app version, Android version, device type and steps to reproduce, using fictional names and sanitized information.
- Report security vulnerabilities privately using the [security policy](SECURITY.md), not a public issue.
- Fork the repository, create a focused branch and open a pull request against `develop`. Explain the change and how you tested it.
- Keep public project documentation, issue reports and the consolidated [changelog](CHANGELOG.md) in English. Keep Android's English and German string resources in sync.
- Follow the [build instructions](README.md#building-and-contributing). Run `bash scripts/test-model.sh` and `bash scripts/verify-android-source.sh`; include relevant regression tests. Consult the [release checklist](docs/QUALITY.md).
- Test physical device actions only against a controlled test access. Preserve confirmation, authentication, availability and foreground safeguards; do not introduce automated command retries.
- Never commit credentials, private Home Assistant addresses, personal screenshots, signing keys or passwords. Use synthetic fixtures. Do not include production signing material in a contribution.

Changes are contributed under the project's [Apache License 2.0](LICENSE).

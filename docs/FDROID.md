# F-Droid inclusion preparation

This project is distributed through GitHub. F-Droid inclusion is planned, not approved or published.

## Source and build

- Package ID: `info.kolsms.hadoorcontrol`
- Initial proposed stable build: `v2.2.0` (version code 25)
- License: Apache-2.0. Java and Android SDK APIs only; no external runtime dependencies.
- Build with JDK 17, Android SDK Platform 36 and Build Tools 36.0.0, plus Python 3 and zip. Set `ANDROID_HOME` to the SDK root and run `bash scripts/test-model.sh` and `bash scripts/verify-android-source.sh`. The latter produces `build/ci-unsigned/aligned.apk` without any signing credentials or dependency downloads.
- Use the existing official SDK build path rather than switching to Gradle or the alternative ECJ build, which may produce different bytes.

## Proposed inclusion approach

The [draft fdroiddata recipe](fdroid/info.kolsms.hadoorcontrol.yml) proposes verification of the signed upstream APK using F-Droid's reproducible-build mechanism (`Binaries` and `AllowedAPKSigningKeys`). It is a starting point for packagers, not an accepted or independently validated recipe. The build environment must provide JDK 17 and the exact Android SDK packages; packagers may need to adapt environment provisioning or the recipe. No private signing materials are required or shared. The certificate hash is public. Stable version tags only are selected; automatic recipe updates are left disabled until verification and review.

The GitHub release workflow independently rebuilds the source and compares the complete APK payload with the separately signed artifact. F-Droid must still reproduce the APK in its own build environment and verify the upstream signature before an upstream-signed listing can be published.

## Store metadata and review

English and German Fastlane listing descriptions and the project icon are maintained under `fastlane/metadata/android/`. The consolidated [changelog](../CHANGELOG.md) remains the source of release history; the short localized store notes are listing metadata. Real screenshots from a sanitized test installation are still to be added; never publish private server addresses, tokens, real entity IDs or personal home-screen content.

The optional manual release check contacts the public GitHub releases API only when requested. It informs the user and leaves installation to Android; it does not download executable files automatically. A user-configured HTTPS Home Assistant instance is needed for operation. Review any applicable Anti-Features with F-Droid's maintainers.

## Submission

Prepare a merge request in [fdroiddata](https://gitlab.com/fdroid/fdroiddata) with the proposed build metadata. Test with fdroidserver, review scanner/lint results, and resolve any reproducibility differences. No publication or acceptance is guaranteed. Official guidance: [quick start](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/), [inclusion policy](https://f-droid.org/docs/Inclusion_Policy/), [reproducible builds](https://f-droid.org/docs/Reproducible_Builds/).

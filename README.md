# SafeBridge — Android source for distribution review

This is a source-only candidate for the current experimental Android version 0.11.14. SafeBridge is a free, independent safety resource, not an emergency dispatch service. Public app-store distribution and production release remain subject to physical-device safety/accessibility and maintainer review.

The current project-authored Android implementation is licensed under **GPL-3.0-or-later**; see [LICENSE](LICENSE), [scope](LICENSE-SCOPE.md), [copyright](android/COPYRIGHT.md) and [third-party inventory](android/distribution/THIRD-PARTY-REVIEW.md). SafeBridge's own distribution will remain free, without advertising, subscription or donation model. External providers are independent and their terms remain theirs.

### Build and verification

```sh
cd android
ANDROID_HOME=/path/to/android-sdk bash scripts/build.sh
ANDROID_HOME=/path/to/android-sdk bash scripts/test-host.sh
```

Verified toolchain: Android platform 35 / Build Tools 35.0.0 and Debian OpenJDK 21 (Java source/target 17). Output is `android/build/SafeBridge-unsigned.apk`. No private signing materials or required paid services are included. See [toolchain receipt](android/distribution/TOOLCHAIN-SHA256.txt), [signing continuity](android/distribution/SIGNING-CONTINUITY.md), [release/test guide](android/ANDROID-0.11.14.md), and [F-Droid readiness](android/distribution/F-DROID-READINESS.md).

The source candidate preserves current application ID com.stange.safebridge.maplab and versionCode 25. It does not include the unpublished experimental APK, older binary archives, or any user data. The earlier 0.11.12 local F-Droid-style signature-copy check passed with the documented apksigner 34.0.0 workaround; 0.11.14 uses the available Build Tools 35 test signer with the same certificate (requires independent signature-copy verification before store distribution); F-Droid independently reproducing the public developer-signed release is still the preferred continuity route once a suitable package/signer and release are approved. Do not remove an existing installation to change channels. The current source branch does not alter legacy main/history.

Store metadata draft is under `fastlane/metadata/android/en-US/`; it is not an accepted listing. Scrutinize the standard Android calculator privacy feature, foreground-only visible recording, required location-session controls, and limitations before public deployment.

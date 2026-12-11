# Alternative distribution readiness — SafeBridge

December 11, 2026. **Preparation only, not an accepted store listing.** The project should remain free, ad-free and subscription-free. The signed 0.11.11 experimental APK is for owner testing, not public production deployment.

## Preferred channels
1. **Direct signed GitHub releases**: already possible without Google Play. Publish only reviewed, signed test/production versions with release notes and checksums. [Obtainium](https://github.com/ImranR98/Obtainium) is an optional independently distributed updater for GitHub releases (not an official app store).
2. **F-Droid official catalog**: best long-term fit if the project adopts a recognized free/open-source license and the current app's source, reproducible build, truthful metadata, functionality and review satisfy [F-Droid's inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/). The owner selected GPL-3.0-or-later for the current project-authored Android source; the GNU GPL text and scoped component review are prepared. Public source and rights-review gates still apply. F-Droid also generally expects at least three months of public activity or an applicable exception; its maintainers make the decision. Store descriptions must clearly state both functions of the app; do not mislead store reviewers or users.
3. **Independent F-Droid repository**: possible with a signed repo index and HTTPS static hosting, but not equivalent to an official catalog listing; entails maintenance and a trustworthy public release channel. [Official setup](https://f-droid.org/docs/Setup_an_F-Droid_App_Repo/). No repo hosting is provisioned.
4. **Samsung Galaxy Store**: free apps are possible, but seller verification and independent review are required. [Samsung seller preparation](https://developer.samsung.com/galaxy-store/prepare.html). Accrescent developer registration is currently limited; IzzyOnDroid's current inclusion policy excludes AI-generated app code; Aptoide's manual upload options outside auto-import have commercial constraints. Prioritize F-Droid plus direct verified releases rather than evading review.

### Signing and developer verification
Package ID of experimental build: `com.stange.safebridge.maplab`. F-Droid commonly signs with its own per-app key; an in-place upgrade needs the exact same signing identity. Do not tell users to uninstall to install a differently signed store build, as their evidence/settings could be lost. [F-Droid reproducible builds](https://f-droid.org/docs/Reproducible_Builds/) can support distribution of a developer-signed reproducible APK; Two clean unsigned APK builds on the same host were byte-identical (SHA-256 f0c63ad80bd7fbf0924910713f41616a4017e6d9fa00cd833816e6845b4424e4). After the licensing-only change, a clean checkout rebuilt the exact unsigned APK, and signing the disposable copy with the original experimental key produced an exact byte-for-byte match to the previously delivered signed APK (SHA-256 020678801436a720581aff0efc335a9649d97ccbfd2361c6903001fbe323b145). This is same-host reproduction with the existing key, not independent F-Droid signature-copy verification. The developer-signed path should pin the public signing fingerprint and use F-Droid's independently verified binary recipe; never transfer the private key. See [developer FAQ](https://f-droid.org/en/docs/FAQ_-_App_Developers/). Assess the production ID/signing policy and safe migration before submission. Never publish private signing keys. Android developer verification may apply to non-Play distribution; see [official Android verification FAQ](https://developer.android.com/developer-verification/guides/faq). Do not assume F-Droid or sideloading bypasses platform policy.

## Ready to review
- Current native Java source, manifest, resources, tests and reproducible-source-oriented build script available in this package. Builds locally with Android SDK 35 and JDK 17+. No proprietary SDK dependencies downloaded by the app build script; live service and map remain unconfigured and honestly labeled.
- No Google Play Services, accounts, ads, paid service, analytics, or in-app push infrastructure.
- Direct, user-controlled third-party crisis handoffs, permissions requested for explicitly chosen features, no remote app messaging or dispatch. App-owned saved media and optional encrypted session credentials remain distinct from "no chat history".
- Store listing draft and build recipe below. **Do not submit** before the owner confirms public source rights, validates the current build on Android and obtains appropriate survivor/accessibility/security review. Do not claim a third-party service partnership or 24/7 SafeBridge operation.

## Pre-submission checklist
- [x] Owner selected GPL-3.0-or-later, and scoped LICENSE/COPYRIGHT and third-party inventory prepared. Independent rights and store review remain required.
- [ ] Commit complete current Android source to a public buildable Git branch/tag, not only an opaque ZIP. A separate source-only candidate branch contains the complete `android/` source, license and store metadata, with older main/preview history preserved. The branch has not been pushed.
- [ ] Decide distribution package ID/signature and data migration; run clean independent builds and compare APK reproducibility.
- [ ] Verify store rules for optional calculator interface; truthful listing, screenshots, clear activation instructions for users. No false claims about footprint, monitoring, response or shelter availability.
- [ ] Complete physical device, screen-reader/large-font, Quick Exit during recording/permission/share, lock-screen visibility, metadata/recording/share, permissions, and appropriate safety review. No test crisis calls or texts.
- [ ] Follow [official F-Droid submission guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/). Maintainer approval required. No submission or store acceptance yet.

## Draft F-Droid metadata (not a submission; public source ref and upstream binary URL pending)
- Name: SafeBridge
- Summary: Offline safety guidance, calculator privacy mode and official crisis-service links.
- Description: Free independent safety information and user-controlled links to established U.S. support services. Includes a functional calculator mode, Quick Exit, optional foreground recording with saved capture details, and explicit location tools. No account or messages stored by SafeBridge. Phone, browser, messaging, installation, intentional recordings and other system records may remain. Not an emergency service; no hosted live sharing in the experimental build.
- Source: https://github.com/Protoevaneglium/SafeBridge
- Build: from selected public source tag, working directory `android/`, Android platform 35 and Build Tools 35.0.0, OpenJDK 21 from Debian (the verified compiler produced Java 17-targeted classes), `bash scripts/build.sh`, unsigned output `build/SafeBridge-unsigned.apk`. Host check: `bash scripts/test-host.sh`. Independently verify this recipe with F-Droid's build system before submission (not tested there).
- License: GPL-3.0-or-later. A production version / APK URL has not been announced; the owner-test reference is not a store release.

## 0.11.12 successor
The restrained action-first owner-test APK, versionCode 23, is privately delivered with the same package and signer. See [release guide](../ANDROID-0.11.12.md). Actual new signer 34.0.0 public signature-copy preflight passed byte-for-byte on the build host. No public APK, source branch or F-Droid submission yet. Use the new versioned candidate after S24 and independent release review.

## 0.11.13 Millennium successor
The updated 0.11.13 owner-test build (versionCode 24) keeps the same package and signing identity. See [release guide](../ANDROID-0.11.13.md). Prior 0.11.12 signature-copy preflight is historical evidence; physical S24 testing, independent build and maintainer review remain required. No public release or submission.

## 0.11.14 compact Home successor
The private owner-test versionCode 25 preserves the experimental signer. See [release guide](../ANDROID-0.11.14.md). This build used the available Build Tools 35.0.0 signer; 34.0.0 signature-copy preflight evidence applies only to older versions. No public distribution or F-Droid submission.

# SafeBridge 0.11.12 — restrained action-first UI test

**Private Android test, not an emergency service and not an accepted public store release.** Install over 0.11.11 without uninstalling or clearing data. This version replaces the rejected first Figma glass/card exploration with the second, restrained design.

## UI decision
- Native Android screen structure follows the editable Figma V2 Home and Support screens. It uses Roboto/system sans-serif, one warm neutral surface and hairline list separators, plain left-aligned labels, semantic emergency red and a single muted teal selected-navigation accent. No ambient gradients, card soup, shadows, decorative icons, animations, or rasterized whole-screen UI.
- The **911** and **Quick exit** actions stay pinned above scrollable content in Home/Support and other guide screens. 911 starts Android's dialer with the U.S. number displayed, with no intermediate SafeBridge explanation screen; the user decides whether to tap Call. No call, message, dispatch or location is sent automatically. Do not place test calls or texts. Official behavior: https://developer.android.com/guide/components/intents-common#Phone and https://www.911.gov/calling-911/frequently-asked-questions/.
- Home is for one-touch actions only: Record video, Record audio, Take photo, Find me, and Saved media. Capture still requires Android permission and explicit location-tagging choice; recording remains visible and foreground-only. Saved media opens the existing recording list without triggering a capture.
- Bottom navigation stays fixed: Home, Support, Privacy. Support lists immediate help and other support, with the existing crisis-provider information, 211, inability-to-speak guidance, family/friend, warning signs, peers, prevention and other resources. All older detail routes remain wired. Privacy and existing calculator mode are preserved.
- Active location Stop/revocation status and the privacy limitations remain visible, without claiming an unconfigured live service exists. The location services, recorder capture, overlay/sidecar export, original file retention and screenshot settings remain intact. The recorder and app-owned disclosures receive modest neutral styling only. No new Android permissions.
- Native controls wrap at larger font sizes and scroll vertically. Focus state is visible; action rows have button semantics and full-row hit targets of at least 62 dp, tabs at least 48 dp, pinned controls at least 60–70 dp. Empty or failure states remain existing real status messages, not simulated.

## Host evidence
- Figma V2 editable composition inspected: 133 descendants, 21 component instances, Roboto verified, no raster images/placeholder controls. Layout preview shared before implementation. Actual Android on-device screenshot has not been obtained.
- Host tests: 630 numbered Java assertions, existing capture/privacy/metadata/location regression checks, source UI wiring and 6 normal-text palette contrast pairs checked at >= 4.5:1. The underlying recording files, video/photo stamp/export, calculator, screenshot and location-service classes are byte-identical to the 0.11.11 source; RecordingActivity changes are only window layout/button presentation.
- App ID com.stange.safebridge.maplab, versionCode 23, versionName 0.11.12-action-first-lab, min API 26/target 35. Same existing signer, v2/v3 and ZIP alignment verified. Built using Android SDK Platform 35 Build Tools 35.0.0; signed with official Build Tools 34.0.0 for F-Droid compatibility. apksigcopier 1.1.1 copied the public signature onto the exact unsigned build and verified byte-for-byte locally. This is not independent F-Droid verification or public store approval.
- Signed APK SHA-256: b4a47441f5691e011c16f6177edf70a93347f97e60921b74f5199c1ee9dae4fa; unsigned SHA-256: 05f413281c6231ed98401784dcbfa6ca3640d15ee0360733e80984f0ec5a0774; 176,828-byte signed APK.

## S24 acceptance
1. Install over the existing test app; confirm historical saved recordings remain.
2. Home/Support: check the pinned buttons, text legibility, tab navigation, column alignment, narrow landscape and larger text. Tap 911 only to display the prefilled dialer; **do not call**. Cancel in phone app. Test Quick Exit and the existing user-selected return gesture in a safe environment.
3. Record harmless audio/video and photo; confirm Stop and Quick Exit are visible, original playback, visible stamped share copy, metadata and recipient behavior. Confirm screenshot protection settings and actual locked-screen behavior.
4. Open Support, confirm all six categories and underlying resource links; do not place test calls or send crisis texts.
5. Report exact errors or screenshot layout issues only with harmless test content. No live recipient service is configured; do not rely on this app for emergencies.

GPL-3.0-or-later applies to the project-authored Android source; existing rights inventory and no public release status remain. F-Droid review package must be updated to a public, independently reproduced and authorized source/binary pair before submission.

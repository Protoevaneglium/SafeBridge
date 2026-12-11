# SafeBridge 0.11.13 — Millennium blue-gray test

Owner-test build, not a public production or emergency service release. This revision follows the approved V3 layout and editable [V4 Millennium Figma design](https://www.figma.com/design/Rl0FNIRHXME8T01hbGm98a?node-id=12-197), rendered and reviewed before implementation. No Android runtime screenshot is claimed.

## Visual changes

- Ice-blue to steel-gray ambient tonal surface (#F2F6FC → #C8D7E7), navy ink (#172B40), cool secondary text (#40566D), white-blue grouped action surfaces, and restrained deep slate-blue active navigation (#244E79 → #1E436A). Red is reserved for emergency actions. The directional one-pixel optical edges and translucent control materials are drawn natively, with underlying sharp content and no bitmap mockups, heavy blur or continuous background capture.
- Larger 39sp/800-weight page titles, 24sp/800-weight section headings, 19sp bold action labels and an unmistakable 50sp/900-weight 911 hero for ordinary portrait screens. Android fallback type remains native. Grouped action rows are 64dp minimum; compact/narrow or larger-font devices retain smaller pinned 911 and Quick Exit controls above the vertically scrolling content. All tab buttons remain accessible with minimum 48dp targets.
- Quick Exit is in the header on ordinary layouts, paired with 911 in compact layouts. Fixed floating navigation separates Home, Support and Privacy. Emergency opens the standard phone dialer, not an automatic call; Quick Exit preserves the existing user-directed calculator function. Support remains a directory of established services, not a dispatch service.
- Inspired by [Apple's material/control hierarchy](https://developer.apple.com/design/human-interface-guidelines/materials) and [Google's Material 3](https://m3.material.io/) tonal surfaces and expressive typography, adapted to native Android rather than copying Apple's implementation. Calculator's own neutral interface is unchanged.

## Evidence and limits

- Source based on exact signed 0.11.12 source branch commit 6ba0c373c7ee0c5313455b63f3fc77c40f91f249. Scope: MainActivity UI presentation, UtilityChrome native materials, style color resources, build version, and design/contrast tests. All capture, media stamping, sidecar metadata, file handling, location services, calculator, permission declarations, provider and screenshot-protection source files are byte-identical to the 0.11.12 baseline.
- 630 Java host assertions and static regression checks passed, including 30 normal-text contrast pair checks with a minimum 5.17:1 for the evaluated palette/background extremes; 3:1 icon contrast tested separately. These are source/host results, not TalkBack, physical-display, runtime or emergency-use certification.
- Android package com.stange.safebridge.maplab, versionCode 24, versionName 0.11.13-millennium-lab, min API 26, target API 35. Android SDK platform and Build Tools 35, signing with Build Tools 34.0.0 official archive (SHA-256 e858c4b60069d0431051b225d384413b1643e1289b00a4825aed347f25bd510f). v2/v3 and alignment verified, same experimental signing certificate SHA-256 b74a2044e6148334685a69d48c00538b76787ed77d8f5445df3a46348b4015d5. No private credentials are included in the source.
- Signed APK bytes: 176,629. SHA-256 307940469c2910250d53b6a577fb48af0383ed62703d95b55013b77a19fabb6f. Unsigned SHA-256 736f8ece9477ecde77cd5d46ddfdaf57ecdbb1d9ac7dfa8f68dc0e86bdf3af46; two clean same-host builds matched byte-for-byte. Independent F-Droid verification has not run.

## Owner device check

1. Install over the existing SafeBridge APK without uninstalling or clearing data. Check Home, Support, Privacy, readability, larger font, and short screens. System bars vary by Android device.
2. Use harmless synthetic captures to check audio/video/photo, stop, stamp, local saved file and share metadata. Verify saved media retained after update; review permissions and screenshot protection safely.
3. Check that Quick Exit goes to the existing calculator utility and that 911 opens the phone dialer only. Cancel the dialer without calling. Do not test crisis networks with calls/texts. No hosted live recipient service is configured.
4. Report any actual S24 defects before public distribution; do not rely on this test app for emergencies.

The public repository and store distribution remain unchanged pending physical device and independent release review. The source is GPL-3.0-or-later for project-authored Android code; external sources and signing credentials are outside that license scope.

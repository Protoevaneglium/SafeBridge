# SafeBridge 0.11.14 — Compact Home test

Owner-test build only, not a production emergency service or app-store release. This revision responds to the S24 Home screen not fitting: remove explanatory text between the bubbles and let the essentials fit together in one compact view.

## Changes
- Home uses the existing Millennium blue-gray material surfaces, a compact expressive title and Quick exit, and a red 911 control labeled “Open dialer.” Three label-only pairs show Record video / Record audio, Take photo / Find me, Saved media / Can’t speak. There are no Home section headings, row descriptions or explanatory paragraphs. Can’t speak opens the unchanged offline quiet-help screen.
- On ordinary portrait devices the minimum layout budget is below the available height. The essential buttons use at least 76dp (62dp in compact mode); the nav remains fixed. The enlarged-font/short-display fallback permits real vertical scrolling rather than cropping controls. 911 and Quick exit stay pinned above that fallback, and active-location Stop/status controls are retained. These are sizing estimates, not measured device screenshots.
- Detailed guidance and disclosures are in Support and Privacy. The explicit 911 label and its accessibility text state it opens the dialer; the user decides whether to call. No automatic calls or texts.
- Only the Home presentation, Support footer wording, build version and relevant tests change. All recording, video stamp, metadata, sharing, location, calculator and screenshot protection logic, resources, permissions and app package are unchanged. Clear warnings remain at points of consent/use. No files are deleted.

## Verification
- Source starts from 0.11.13 exact commit `2a8174d23ccc29df3a9a7b0222b4dc7c665ec798`. Existing 630 host assertions, static source gates and 30 palette text-contrast pairs passed. Compact Home routes, touch-size budget, no between-control copy and retained emergency/support/navigation checked. Two host unsigned builds matched. Physical S24 sizing, gesture/large-font accessibility, recording and upgrade are not yet verified.
- APK name: `SafeBridge-0.11.14-compact-home-lab.apk` (180,924 bytes). SHA-256 `422166d80ad504cae699a187c3a21b3e5f5039eff4c82f798b42e8072439a6a8`. Unsigned SHA-256 `3e32be6bdac057f3eb901e10ea2fd340a06e99324156e4b49e2c2192e822b00f`.
- App ID com.stange.safebridge.maplab, versionCode 25, minimum API 26, target API 35. v2/v3 verified under unchanged experimental signer SHA-256 `b74a2044e6148334685a69d48c00538b76787ed77d8f5445df3a46348b4015d5`. Build Tools 35.0.0 used for this private owner test; prior 34.0.0 F-Droid signature-copy verification is historical, not established for this build. No independent F-Droid verification or submission. No signing key in source.

## User test
Install in place without uninstalling or clearing data. Open Home on the S24 at ordinary display/font size and check that all six bubbles, 911, Quick exit and fixed tab bar are visible without scrolling. Check large text/landscape access if desired; the layout must never hide controls. Only open the 911 dialer without placing a call. Confirm harmless synthetic video/audio/photo capture and metadata stamps as before. No hosted live service is configured; do not rely on this experimental build for emergencies.

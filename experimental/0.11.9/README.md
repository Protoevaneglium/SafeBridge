# SafeBridge 0.11.9 experimental Android test

**Not an emergency service or production-ready safety tool.** No hosted live location service is configured. Do not rely on this test build in an emergency.

## Changes
- Find Me → Share snapshot · choose recipient opens the Android chooser directly, without an intermediate explanation screen. Copy confirmation remains separate.
- Share clip with details (or select a recent clip) opens the system share sheet with typed media and the exact frozen capture metadata as message text. The separate metadata-file option sends the derivative plus text attachment. Receiving apps may strip text, tags or attachments; check before sending.
- Photos retain their metadata footer; video exports now render a visible capture-data stamp into the pixels on-device. Timestamp, duration, capture-location coordinates if saved, estimated accuracy, fix time/age, stale/approximate/mock indicators and caveats are displayed. The full metadata text accompanies the share and is embedded as an MP4 comment. Audio remains tagged and includes the same share text.
- Only the previously consented saved capture fix is used, never a newly sampled location at share time. No location fix is fabricated. Original recordings are private and unchanged. Video transcoding is offline, bounded and cancels when the user leaves; an unsupported encoder/export fails rather than silently sending an unstamped file.
- Package com.stange.safebridge.maplab; versionCode 20; same experimental signing certificate as 0.11.7/0.11.8. Existing data is not intentionally migrated or removed.

## Verify on a test device with harmless synthetic recordings
1. Update without uninstalling. Capture a snapshot, tap Share snapshot once, confirm native chooser opens; cancel without sending.
2. Record short front/rear camera landscape/portrait clips with permission for tagging. Share to yourself or a consenting test recipient; the new video should play, retain audio synchronization, and show a readable stamp throughout. Check the readable message text separately. Repeat with location denied and confirm the stamp/text explicitly says unavailable.
3. Capture photos and audio; confirm photo footer and readable media share text. Test the separate text-file option. Cancel before sending to any real recipient; inspect actual receiving-app behavior when appropriate.
4. Check export interruption, file size, longer clips, permission change and original playback. Never test via an emergency call.

## Verification
Android SDK 35 build, APK signatures v2/v3, alignment and same signer verified. 245 host assertions/cases (recording storage/export, metadata selection, photo policy, container tags, location freshness and stamp policy/rotation) plus static source checks passed. Android codec rendering, audio continuity, actual system chooser/recipient delivery and S24 install have **not** been verified. No new permissions or network destinations.

Source archive includes Android app and reproducible Android build plus host tests. It contains no private signing material or live service credentials. Historical service development is not included in this Android-only checkpoint.

Build: Android SDK platform/build tools 35 and JDK 17+, zip. From extracted archive run:
```sh
ANDROID_HOME=/path/to/sdk bash scripts/build.sh
python3 scripts/checks.py
```

# SafeBridge 0.11.10 — experimental recording repair

**Not an emergency service or production-ready safety tool.** No hosted live-location service is configured. Never rely on this test APK instead of emergency services.

## What changed
- Removed the ten-item storage ceiling from both the recording screen and the shared private file store. This was a real blocker in 0.11.9: ten interrupted files prevented both audio and video from starting even if the saved-recordings list contained zero completed clips. No originals or incomplete recordings were deleted to make room.
- Capture now checks actual available filesystem space. The recorder uses a smaller cap when space is scarce, with 2 MiB finalization headroom; recording stops explicitly near low storage. The prior safeguards of five minutes and approximately 50 MiB **per recording** remain; there is no limit on the count of saved media. Existing media remains in app-private storage.
- Uses the Android 12+ context-aware recorder constructor (legacy constructor on API 26–30), explicit MPEG-4/H.264/AAC encoding with a supported camera profile, and single-channel AAC audio. Surface readiness is retried when its size changes. Required permission failures and recorder startup errors now give actionable status instead of silently appearing idle. Recording remains user-triggered, visible, foreground-only and stops when the screen is left. Location remains optional and consented.
- Privacy tab now offers **Screenshot protection: ON/OFF**, on by default. The setting applies to the app's activity and dialog windows and persists in backup-excluded app storage. Disabling requires explicit confirmation. This is standard Android FLAG_SECURE, not authentication or protection from other cameras, a compromised device, or other apps. The Android share sheet is outside the app's window.
- Preserves previous one-tap snapshot sharing and user-selected media sharing. Audio preserves metadata and readable message text; shared photos and videos retain the visible capture-data stamp and sidecar metadata. The video stamp is rendered into the exported copy; the original is unchanged. No newly sampled location at share time. Unavailable location is labeled honestly.
- Package `com.stange.safebridge.maplab`, versionCode 21, min26/target35, prior experimental signing certificate, no new permissions, no new network destinations.

## Reproduced regression
Restored the exact 0.11.9 Android source archive from repository commit `44d8a7dc40a78259c1aa9e868b163a9a2ed69aee`; verified archive checksums and all 63 manifest file hashes. Compiled its original private recording storage class in isolation. After creating ten incomplete fixture files with zero completed recordings, creating both an audio and a video file failed with the original ten-item error. That proves a shared blocking condition; the S24's actual cause still needs testing.

## Verification
- Native Android SDK 35 resource/Java/D8 build, alignment, APK signing v2/v3, package/version and unchanged signer verified.
- 621 numbered host Java assertions/cases across 18 suites passed, plus static source checks. Regression suite saves 30 completed alternating audio/video fixtures with 16 incomplete files already present, reopens storage, and checks all originals and sidecars remain; concurrent photo/new-clip creation succeeds for all 12 workers. Free-space boundary decisions passed. Existing metadata, export, stamp-policy, location consent, navigation, and live-recovery tests passed.
- Host fixtures are intentionally synthetic file content; they do not exercise the Android camera, microphone, codec, UI, system screenshot behavior, playback, or receiving app. No physical Android device/emulator was available. S24 recording and visible stamp are not independently verified. No emergency call or data share occurred.

## Test on your S24
1. Install over 0.11.9; do not uninstall or clear data. Confirm previous saved clips remain.
2. Tap Record audio; grant the microphone permission if Android asks. Use a harmless 5-second spoken test, Stop, then confirm it appears as Audio. If it fails, record the exact displayed status rather than granting unrelated permissions or deleting existing files.
3. Tap Record video; allow camera/mic as prompted. Record 5 seconds with both camera and audio; Stop. Share clip with details to yourself or a consenting test recipient and check that the exported video plays and the visible stamp includes saved capture details. With location declined, the stamp says unavailable. Check the separate text option as well. Repeat with front camera and photo.
4. In Privacy, confirm screenshot protection is ON. Try an ordinary Android screenshot of a harmless app screen; the OS should block or blank it. Toggle OFF after the confirmation, verify the screenshot is possible; return ON and reopen the app to confirm persistence. Privileged/OEM behavior may vary.
5. Capture additional clips without deleting the old ones; every completed item should remain in the Saved recordings list. Share recent displays the latest five for convenience; it does not limit saved media.

## Rebuild
Android SDK platform/build tools 35, JDK 17+, zip.
```sh
ANDROID_HOME=/path/to/sdk bash scripts/build.sh
ANDROID_HOME=/path/to/sdk bash scripts/test-host.sh
```
Sign with your authorized signing key. No private signing material, user recordings, or live-service credentials are included.

# SafeBridge 0.11.11 — calculator and privacy/handoff test

**Independent U.S.-focused safety resource, not an emergency service. Not a public production release.** Keep an appropriate local emergency contact available. Do not rely upon a test APK for rescue, dispatch or guaranteed confidentiality.

## Calculator and privacy
- The calculator is now a real standalone native utility screen: neutral dark palette, expression and result displays, standard number/operator keys, decimal, sign, percent, AC, backspace and repeated equals. It works offline; no calculation history is saved.
- From the help screens, tap **Quick exit** to return to calculator mode. The existing opt-in calculator launcher mode remains selected after returning to help. Use the existing deliberate long-press of equals to open help; normal equals evaluates the calculation. Privacy allows restoring the ordinary SafeBridge launcher. The calculator mode never impersonates a system or third-party product, and installation/store metadata must remain truthful.
- Main's app-owned help routes and dialogs, recording screen and its app-owned dialogs, and nearby-map screen offer Quick Exit. The child recording screen retains its existing foreground-only capture/stop/finalization behavior on pause. Leaving the recorder stops capture; it never records covertly in calculator mode.
- Quick Exit cancels pending UI work, discards transient unshared snapshot/display state and resets navigation. It does not erase saved recordings, other intentional evidence, an already-shared file, or external activity records. In calculator launcher mode, ordinary backgrounding returns to the calculator; an active user-initiated file selection or Android permission prompt may complete without that automatic reset. On recreation, calculator mode starts in calculator rather than restoring help navigation. Android timing and third-party app screens are outside SafeBridge's control.
- Screenshot protection stays on by default. No accounts, app chat/message history, push-notification service, analytics or advertising. Backup remains disabled. Explicitly saved recordings and metadata, privacy preferences, and optional encrypted live/prepared session management are **not** a zero-footprint promise.
- For explicitly started location sessions, Android requires a visible foreground-service notification with Stop controls. New notification builders/channels restrict lock-screen visibility using Android's standard secret visibility; device settings may differ, system indicators may remain, and notification shade controls remain available. Quick Exit does **not** terminate an intentionally active location-sharing session. Use Stop. There is no hosted live service in this build.
- Calls, SMS, browser activity, service replies, downloads, app installation records, network records, device monitoring and exported media may all leave traces. Quick Exit cannot close an external phone or messaging app. If monitoring is suspected, use a safer device if available; seek planning help from a trained advocate. [Survivor internet-safety guidance](https://www.thehotline.org/plan-for-safety/internet-safety/).

## Established services (verified official pages December 11, 2026)
**Support now** opens the following user-controlled options. No accounts or dispatch in SafeBridge; no call, text, location, report or user details are sent automatically. The app opens the system dialer/text composer or official service website after its disclosure/confirmation. The user decides whether to place/send a call/message. Service providers set their own terms and confidentiality limits.

| Provider | Official contact | Link |
|---|---|---|
| U.S. National Human Trafficking Hotline | 1-888-373-7888; text BEFREE or HELP to 233733; 711 relay | [Help/chat](https://humantraffickinghotline.org/en/get-help), [referrals](https://humantraffickinghotline.org/en/find-local-services), [confidentiality](https://humantraffickinghotline.org/en/confidentiality-policy) |
| National Domestic Violence Hotline | 1-800-799-7233; text START to 88788 | [Help/chat](https://www.thehotline.org/get-help/), [local providers](https://www.thehotline.org/get-help/directory-of-local-providers/) |
| 211 local service referral network | Call 211 in U.S.; eligibility and availability vary | [Find your local 211](https://211.org/about-us/your-local-211) |
| Immediate danger, U.S. | 911; text to 911 only where supported if unable to call | [Official guidance](https://www.911.gov/calling-911/frequently-asked-questions/) |

No claim of 211 API integration, real-time shelter bed availability or guaranteed referral/response. The [211 National Data Platform](https://register.211.org/Home/FAQs) has access requirements. Public referral links are the supported free path. Private shelter datasets are not accessed.

## Test on Samsung S24, before broader release
1. Install over 0.11.10, **do not uninstall**. Check existing recordings are still there.
2. From Home or a help page, tap Quick Exit; try 12 + 7 = 19, repeated equals = 26, 200 + 10% = 220, percent etc. Rotate and check text sizing. Open help using the existing equals long-press and repeat Quick Exit. Background and reopen in calculator mode; test screen lock and accessibility at larger font.
3. Verify screenshot protection and app-owned dialog exits. Open media/metadata, try short harmless audio and video, leave the recorder via Quick Exit and verify the original is finalized if playable. Reopen, share a harmless clip to yourself or consenting recipient and confirm visible stamp and included metadata. Earlier 0.11.10 video/stamp were confirmed by Travis on his S24; this build has not been run there.
4. From Support now, verify the official website links and pre-addressed dialer/text composers display correct numbers. **Do not send test texts or place test crisis calls.** Confirm no links or contact actions happen on Quick Exit.
5. On a safe test device, verify Android lock-screen behavior and notification shade Stop controls when explicitly testing the on-device location session. Stop afterward. No test uses a live recipient service.

## Verification boundary
630 numbered host assertions across 18 suites and static checks passed. The signed package and signer match the existing test-app identity, with versionCode 22. Two clean unsigned builds on the same host had identical SHA-256 f0c63ad80bd7fbf0924910713f41616a4017e6d9fa00cd833816e6845b4424e4. The video/photo stamp, capture file, metadata, storage limits, provider and screenshot settings implementations are unchanged from the user-tested 0.11.10; recorder changes are UI exits only. Host Java suites and source/build checks verify code and packaging, not Android UI, accessibility, physical capture, phone app, lock-screen OEM behavior, actual response from crisis services, or public store acceptance.

## Rebuild
Android SDK platform/build tools 35, JDK 17+, zip; no paid runtime dependency.
```sh
ANDROID_HOME=/path/to/sdk bash scripts/build.sh
ANDROID_HOME=/path/to/sdk bash scripts/test-host.sh
```
Sign with the authorized signing key. No key, user data or configured live-service credentials packaged.

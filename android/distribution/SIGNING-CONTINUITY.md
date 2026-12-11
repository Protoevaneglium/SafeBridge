# Signing continuity and reproducibility checkpoint

Current owner-test identity:
- APK: SafeBridge-0.11.11-privacy-lab-experimental.apk, 176,828 bytes.
- Application ID: com.stange.safebridge.maplab; versionCode 22; versionName 0.11.11-privacy-lab; minimum API 26; target API 35.
- Original and fresh-rebuilt APK SHA-256: 020678801436a720581aff0efc335a9649d97ccbfd2361c6903001fbe323b145.
- Unsigned APK SHA-256: f0c63ad80bd7fbf0924910713f41616a4017e6d9fa00cd833816e6845b4424e4.
- Signing certificate SHA-256 (public fingerprint): b74a2044e6148334685a69d48c00538b76787ed77d8f5445df3a46348b4015d5. Android v2/v3 signature verification passed.
- Toolchain: Android SDK platform 35 revision 2 and Build Tools 35.0.0; Debian OpenJDK 21.0.13.1+2-1-deb13u1-Debian, source and target level 17, ZIP timestamps normalized. Exact SDK tool input hashes recorded separately in TOOLCHAIN-SHA256.txt.

The source has only license/documentation changes. In a fresh checkout of the exact 0.11.11 source and on the same host/toolchain, the rebuild matched the earlier unsigned hash; signing one disposable test copy with the authorized experimental signing identity reproduced the *exact signed APK*. The previous APK itself was not changed; this is not a new runtime release. 630 host checks across 18 suites and static checks passed again. No Android emulator or physical S24 upgrade test was performed during licensing.

## F-Droid-style signature-copy preflight (local host)

F-Droid documents a compatibility defect in apksigner from Build Tools 35 and newer (see [official reproducible-build guidance, signing-tool section](https://f-droid.org/en/docs/Reproducible_Builds/)). We reproduced it: apksigcopier 1.1.1, exact upstream commit 3546ac613de67d8328eb8ee73d09d00636e71845, copied the public signature from the prior valid 0.11.11 APK to an exact unsigned rebuild; the copied file failed APK v3 integrity verification. We did not weaken verification or change the user's existing APK.

Fetched official Android Build Tools 34.0.0 Linux archive from Google's SDK repository, checked its published SHA-1 and size, and recorded SHA-256. Signed a **disposable, unpublished same-version lab copy** of the exact unsigned APK using apksigner from 34.0.0 and the existing experimental certificate. Ran apksigcopier against that lab APK and the unsigned rebuild **without using a private key in the copy step**. The result verified under Android v2/v3 with the same certificate, and byte-for-byte matched the lab signed reference:
- original signed lab/reference and copied verification APK SHA-256: ff708b31417b65e4828276eb8186dd92e6b57bcbe094722e8a06efdc78225d44
- unchanged certificate SHA-256: b74a2044e6148334685a69d48c00538b76787ed77d8f5445df3a46348b4015d5
- exact unsigned rebuild hash remains f0c63ad80bd7fbf0924910713f41616a4017e6d9fa00cd833816e6845b4424e4

This resolves the observed **local** signature-copy compatibility issue using the documented signing-tool choice, not the independent F-Droid build/qualification gate. Both same-version lab artifacts are deliberately unpublished and not intended for install. The original 0.11.11 APK previously delivered remains valid and unchanged. For a future store candidate, use a newly versioned release, original suitable certificate after custody review, and documented compatible apksigner, then require independent verification.

## Next independent verification, not yet completed

Use F-Droid's [developer-signed reproducible workflow](https://f-droid.org/en/docs/Reproducible_Builds/). An upstream developer-signed reference APK must be public at the approved release URL; the build metadata needs the exact immutable source commit and matching AllowedAPKSigningKeys fingerprint. F-Droid independently rebuilds and tests signature copying against the public signed APK; no private signing key is transferred. The current signing key is an experimental key under local custody and must not be assumed a suitable production key without an explicit custody/backup decision. No new signing identity was created or shared. Do not allow a second signer to silently replace existing installations.

Test a harmless, synthetic upgrade fixture on a disposable Android device: install the prior same-signer build, make short synthetic audio and video captures with non-sensitive dummy context, verify counts and saved metadata, install the independently verified newer APK without uninstalling, confirm data and normal recording/share functions remain. Also verify Quick Exit, accessibility, lock screen and privacy controls. Do not test crisis calls or send personal information. The current owner confirmed prior .11.10 video/stamp behavior, but .11.11 is not yet physically qualified.

Do not claim official F-Droid availability until maintainers complete review; no submission, public APK upload, licensing of external provider data, or release-signature migration is part of this checkpoint.

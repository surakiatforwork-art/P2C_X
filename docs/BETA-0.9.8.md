# P2C_X 0.9.8-beta.1

## Installation and returning to the previous version

Beta uses application ID `com.phantom.p2cx.beta`, label **P2C_X Beta**, its own image authority and its own private data. The existing `com.phantom.p2cx` installation is not overwritten, uninstalled or cleared. This is a side-by-side fallback, not an Android in-place downgrade to a lower versionCode.

1. Keep the original app installed. Install the Beta APK separately.
2. In LSPosed, disable the original P2C_X module for the apps being tested and enable Beta with the desired scope. Do not run both modules against the same target.
3. Open Beta, complete its registration/image permissions as needed, then restart the target apps or reboot.
4. To return, disable Beta, re-enable the original module/scope and restart the targets or reboot. The original app still has its original settings and data. The Beta screen includes a button with these steps and a shortcut to the original app.

Beta does not copy another app's private preferences or license token. Settings changed in Beta do not automatically change the original app. Returning to an older app does not make that older app understand a newer backup schema. Do not uninstall or clear either app as a rollback step.

Returning to an older version does not override the administrator's minimum-version policy or a suspended device. Keep an allowed baseline version available during Beta testing.

## Automatic routing enabled in Beta

- Existing Intent capture, CameraX file/stream/MediaStore, CameraX JPEG memory and Timestamp native bridge are the enabled route families. New standby framework/YUV/native adapters remain inactive.
- The actual method receiver, signature, executor, output destination and success/error callback contracts are checked before suppressing capture. Multiple destination or callback matches are rejected. Unknown/incomplete contracts retain the original camera behavior.
- Verified R8 callback exceptions require the corresponding GhostShift/Nera package and verified version. Timestamp's outer bridge naturally takes precedence over its inner CameraX implementation.
- A single process-local lease spans the enabled adapters, with cancellation/timeout and ownership-aware release. CameraX stops a pending request if its owner is destroyed. No automatic real-camera retry occurs after a gallery selection was accepted.
- Successful route hints are bounded and in-memory, keyed by package/versionCode, update time, APK/split file identity and method. Every call still validates its live contract. The hint is not an authorization bypass or a skip-validation cache.
- CameraX RAW/HDR output formats are not opted in through the JPEG memory route. Other unverified routes stay on the original path.

## Diagnostics

Beta stores the last 30 gallery-route events locally; the screen shows the most recent 12. Events identify the caller, route, reason and stage. A result-scoped, UID-bound one-use Binder acknowledgement records successful/failed callback delivery after confirmation. It carries no image content. Unknown/ambiguous fallback reasons remain in LSPosed logs because no gallery activity was launched for those calls. No target process sends telemetry over the network.

## Settings protection

The Beta menu supports user-selected JSON export/import via Android's document picker. Schema 1 includes module switches, confirmed editor settings and album/scroll history. Images, registration names/tokens, license decisions, server policy, updater downloads and LSPosed scope are excluded.

Imports validate the complete file before writing, reject unknown schema/files/types and invalid editor geometry, and save a private pre-import snapshot. Failed commits attempt to restore previous preference contents. Imports merge the keys present in the backup, preserving unrelated/new album history. A recovery button restores values present in the pre-import snapshot. This is a settings backup, not a full app-data or photo backup.

Beta's update page does not download the stable package into Beta. Android package verification remains in place, and the stable release is a different application ID.

## Build

```powershell
.\gradlew.bat assembleRelease assembleDebugAndroidTest -Pp2cxBeta=true --offline
```

The Beta artifact must be copied and checked before a build with another channel property, because the common Gradle output path is reused. Without `-Pp2cxBeta=true`, the base application ID is retained and automatic routing is disabled. No base-package build is installed during Beta validation.

The original target APK fixtures are local, git-ignored AndroidTest assets only. They are not included in the release APK.

## Validation scope

Automated checks cover side-by-side package/provider resolution, request-based file/stream selection, revalidated hints, rejection of unknown/ambiguous contracts, exclusive adapter ownership, settings round trips and preservation of license data. Original target APKs are used as isolated DEX fixtures. Emulator tests do not replace a full LSPosed hardware test on Note 9.

Android's application-ID and private-storage behavior is documented at:

- https://developer.android.com/build/configure-app-module
- https://developer.android.com/training/data-storage/app-specific

### Final Beta artifact verification

- APK: `artifacts/beta/P2C_X-v0.9.8-beta.1.apk`
- Application ID: `com.phantom.p2cx.beta`; versionCode 24.
- SHA-256: `03012dc8b70fd6f08c0f33723fef9f801569d3288b7704e56aca00da31d1e354`.
- Release build and lint vital checks passed; APK v2 signature verified.
- Emulator checks passed: betaOnly, targetsOnly (Keeper/GhostShift/Nera APK fixtures), salemateOnly, transferOnly, preparedOnly, timestampOnly and controlOnly.
- Final artifact installed as an update to the emulator's Beta package; betaOnly passed again. The base package was not replaced or cleared.
- Note 9 was absent from the final ADB inventory. Physical LSPosed capture validation remains pending.

# Timestamp native bridge adapter

Build: 0.9.3-timestamp-test (versionCode 15).
Target: `com.example.timestamp`, current local Timestamp 1.7.1 APK.

## Change

Intercept `NativeCameraPlugin.capture(PluginCall)` in the selected Timestamp process
instead of waiting for CameraX `takePicture`. Both instant preview capture and
high-quality capture use this bridge. Other packages retain their existing hooks.
The adapter validates the target's reflection contract before suppressing a call.
When the module is disabled, the original capture runs normally.

After selection, copy the permitted result URI into Timestamp's own private cache,
run its existing `prepareJpeg(File, aspect, mirror)` processor and resolve the
original Capacitor call with a local `path`, `width` and `height`. Timestamp's
existing photo storage and `NativeCamera.release` consume and remove the file.

No edits to Timestamp are required. Its preview still closes normally on pause;
the adapter owns the pending selection independently of the plugin's `taking`,
`generation` and 10-second timer. One request is permitted at a time. Cancellation,
activity destruction and the 10-minute picker timeout reject the pending call;
failed or late processing deletes its temporary file.

The known viewfinder aspect is forwarded to the editor as a ratio recommendation.
The WebView fallback (`getUserMedia` + Canvas) does not call this bridge and remains
unsupported by this adapter.

## Validation

- Debug APK, instrumentation APK and lint passed.
- Installed the current Timestamp APK and patched P2C_X on Timestamp_Storage_Test
  emulator.
- `am instrument -w -e timestampOnly true com.phantom.p2cx.test/com.phantom.p2cx.ContractChecks`
  passed against the actual Timestamp DEX/Capacitor classes. Tests validate both
  capture argument modes, ratio recommendation, private JPEG result path, actual
  crop/mirror output and dimensions, unchanged native pending state, operation
  after preview generation changes, and invalid aspect rejection.
- This is an isolated native contract/JPEG-processing test. It does not exercise
  live LSPosed interception, Capacitor WebView promise delivery across pause/resume,
  or a full gallery-selection round trip. No physical device was connected.

## Device check

Install the test APK over the existing module, select Timestamp in the P2C_X scope,
open P2C_X to sync settings, then fully restart Timestamp. Test instant and quality
separately, including waiting more than 10 seconds in the gallery, cancellation,
front-camera mirroring, repeated taps and disabling the module. Confirm that a
selected image becomes a normal Timestamp photo card and that real capture works
when P2C_X is disabled. Test only the native engine; WebView fallback is separate.

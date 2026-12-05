# SaleMate 24.0.0 camera audit and P2C_X adapter

Package: `com.anonymous.salemate`; base APK SHA-256:
`60dfbd3f33753854c46d0d060eae35491cb5bd277e2d3798b456bacd20e20b12`.
Evidence is the owner's `testapp/salemate_source` extraction, with original
decompiled fragments and REA evidence IDs retained there. No target APK was edited.

## Confirmed native flows

| Route | Capture | Return / storage |
| --- | --- | --- |
| Expo Camera | `ExpoCameraView.takePicture` invokes CameraX's two-argument in-memory capture, passing Executor and OnImageCapturedCallback | `onCaptureSuccess(ImageProxy)` reads JPEG plane bytes, launches ResolveTakenPicture, then closes the proxy |
| Normal photo | ResolveTakenPicture processes orientation, app mirroring, quality, EXIF/base64 options | Writes the app's cache JPEG and returns the normal response through its Expo Promise |
| Fast mode | Original capture callback resolves early; processing continues | Original PictureSavedDelegate emits an id/data event through onPictureSaved |
| PictureRef option | Original processor returns a PictureRef | Managed by Expo's runtime; retained through the original callback, not separately implemented by P2C_X |
| Expo ImagePicker | Camera Intent with an output URI | An alternate photo route already covered by the module's existing camera-intent hook |
| MediaLibrary | Downstream asset creation through ContentResolver/MediaStore | Separate from camera interception; left to the target's original storage flow |

The APK includes React Native/Expo and a Hermes 99 bundle. Static fragments prove
these native capabilities, but do not prove which screen/options the SaleMate UI
uses in every case. No account, network workflow or upload was exercised.

## Why the previous module missed this

P2C_X previously selected only CameraX file capture methods with three arguments:
`OutputFileOptions, Executor, OnImageSavedCallback`. SaleMate calls an in-memory
variant with only `Executor, OnImageCapturedCallback`. It has no output file options
or saved-file callback at that interception point.

The actual SaleMate DEX contains two compatible entry methods, including a compiler
generated capture delegate. The new selector validates the two-argument signature
and `onCaptureSuccess(ImageProxy)` instead of requiring the literal takePicture
name, so both entry methods are covered.

## Implementation: 0.9.4-expo-test, versionCode 16

- Extend CameraXHook with a separate in-memory branch; the existing three-argument
  file branch and Timestamp bridge remain in place.
- Open the existing P2C_X gallery/editor and forward valid capture ratio metadata.
- Return the selected JPEG through an ImageProxy interface in the target loader:
  JPEG format, one ByteBuffer plane, actual dimensions, upright rotation metadata,
  crop rectangle, ImageInfo and idempotent close.
- Call the original onCaptureSuccess on its supplied Executor. Expo retains its
  own Promise, options, processing, saved file and fast-mode event behavior.
- Cancellation/invalid input uses the actual CameraX exception and original
  onError callback. Normal capture remains unchanged when the module is disabled.
- Bound encoded image input to 64 MiB; close releases the module's JPEG reference.
- Add SaleMate to the suggested scope and package visibility list. Users must
  select the app in LSPosed and restart it after updating the module.

This adapter supplies JPEG images, not a hardware Media.Image, YUV/RAW frame,
video stream or live camera preview replacement. getImage returns null.

## Validation

Debug and instrumentation builds plus lint passed. Tests load the unchanged base
APK's actual DEX on the emulator without launching SaleMate or installing its ARM64
native split. They validate:

- both in-memory capture signatures and actual ImageProxy interfaces;
- JPEG dimensions/format and image metadata;
- the real Expo BarcodeAnalyzerKt plane-to-byte conversion;
- the real ResolveTakenPicture image processing and saved cache JPEG/base64;
- the real normal Promise completion and fast-mode event envelope;
- the actual Expo callback's onError path propagating cancellation to its Promise;
- malformed JPEG rejection and idempotent close / buffer release.

These are isolated native contract tests. Full LSPosed interception, app UI
selection/return, view/coroutine lifecycle across pause, and the PictureRef native
runtime path still need on-device validation. No SaleMate login or upload was
performed. This is an unreleased test build.

## Follow-up on the physical Note 9

The tested gallery/edit/confirm round trip passed with 0.9.6-transfer-test after
allowing the module in SaleMate's HMA rule and adding a caller-UID-bound selected
image transfer. The owner confirmed the image appears in SaleMate, and the live
module log confirms delivery. See TESTING-0.9.5-launch.md and
TESTING-0.9.6-transfer.md for the two failures and validation details. No release
or server-side save/upload was performed.

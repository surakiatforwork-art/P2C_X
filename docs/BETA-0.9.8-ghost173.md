# 0.9.8-beta.5: GhostShift 1.73 compatibility

## Confirmed failure

The device log showed `y.j0.G(y.f0, Executor, q6.x)` discovered in GhostShift 1.73, followed by AMBIGUOUS because the ordinary saved/error callback methods are absent after R8 optimization. LSPosed had loaded Beta successfully with the remote enabled switch true. Changing the UI method alone could not repair this contract.

The actual installed APK was copied as a local, git-ignored instrumentation fixture. SHA-256: `d11053ae57cafa0a0ad20665f4d3e19087551fb9abb12678cf77bd99f3edd71c`. No target APK is bundled into the release.

## Change

A package/version constrained adapter accepts only GhostShift 1.73 with callback q6.x. It validates the exact file, error/success function interfaces and mirror field before suppressing capture. Selected JPEG bytes are saved through the existing file transport, and the real success function receives that file URI and the original mirror flag. Cancellation invokes the target's error-function contract with its own exception type and removes the temporary output. Where R8 removed exception constructors, it uses the same typed allocation technique already used for earlier verified GhostShift builds; it does not fabricate a standard CameraX result callback.

Wrong package, unknown version, wrong destination or changed function signatures remain rejected. This does not relax generic callback validation and does not intercept an unverified framework.

The user still selects **CameraX file** for GhostShift's CameraX mode. A memory method will not turn its file request into a memory request. WebView mode uses a separate pipeline and remains unavailable.

## Convenience and support limits

- Method selection now explains each method's required receiving contract and shows the per-app preset.
- A mismatched CameraX destination reports the actual requested method instead of asking the user to guess among all choices. It never changes the user's choice automatically.
- An unsupported callback produces a throttled notice explaining that scope alone is insufficient.
- Existing runtime families remain Intent output/thumbnail, CameraX file/stream/MediaStore/JPEG memory and the explicit Timestamp native bridge. Legacy camera, WebView Canvas, Camera2 buffers and other framework result builders remain prepared-only until integrated and validated with their real callbacks/lifecycle.
- Broad compatibility should use documented app-owned integration points where available, plus independently tested adapters for each actual result contract. Still-image conversion helpers do not establish support for live preview, RAW/HDR, video, native/JNI or secure camera workflows. This build makes no claim of universal compatibility or Messenger support.

## Verification

Release build and full lintRelease passed. On emulator-5580, ghost173Only passed against the actual GhostShift 1.73 DEX: discovery, version/package/file validation, JPEG file delivery, URI/mirror preservation and typed cancellation. manualOnly and targetsOnly regressions passed (Keeper, earlier GhostShift and Nera). The Beta APK installed successfully on e3b20843. Full picker-to-GhostShift delivery on the physical device still needs a live test.

APK SHA-256: `48f2d47c00b2a51ce1f4882e32df03b4441bb191e4b19128bc88bca2e7ef72a7`. Device GhostShift profile was set to camerax-file through the app UI and GhostShift was force-stopped/reopened without clearing data. Live user capture confirmation is pending.

# 0.9.8-beta.4: explicit per-app methods

This supersedes automatic method selection in earlier Betas. The Beta screen now exposes a method picker on every app card, independently of scope approval. Save commits a `route.<package>` entry in private state preferences and mirrors only valid route entries to the framework's private remote state. When disconnected, preferences remain local and are mirrored on reconnection. These preferences do not add LSPosed scope or grant a license.

Available methods are off/original camera, Camera Intent, CameraX file, CameraX OutputStream, CameraX MediaStore, CameraX JPEG memory, and the existing Timestamp native bridge (only for Timestamp). The live CameraX request is still validated for its real callback/output contract, then must match the single user-selected method. Method validation is not automatic method selection. There is no attempt to use another adapter on a mismatch. A mismatched CameraX destination produces a throttled notice and leaves the original call intact. Other unselected route families are ignored.

Default profiles use the app's previously studied family: GhostShift/Keeper/Nera use CameraX file, SaleMate uses CameraX JPEG memory, and Timestamp uses its native bridge. These are editable starting presets, not a promise that every future version or camera mode supports the same path. Other packages default to off until explicitly configured. WebView/Canvas and other prepared-only methods are described as unavailable and cannot be selected. No unimplemented route is advertised as working.

The picker includes cancel, save and restore-default selection. Search and the existing scope/restart workflow remain available. Changing a method affects the next capture request. Already accepted image selections retain their existing callback contract. No user data or original Stable preferences are cleared.

Settings backups now include allowlisted route entries, reject unknown method identifiers and continue to exclude license/token data. Older Betas may reject backups containing these new entries before making any changes.

Validation: release build/full lint; manual-method instrumentation checks for persistence, app isolation, presets, exact destination/memory matching, invalid method rejection and backup validation; existing Beta and restart regression checks. Physical LSPosed delivery remains a separate hardware test.

## Verification result

Release build and full lintRelease passed. Emulator manualOnly, betaOnly and restartOnly passed. UI smoke check searched Timestamp, opened its method dialog, changed the method to OutputStream, saved, reopened and verified that the same radio option remained selected; then restored the app preset. The Beta APK was installed with `adb install -r` on test device e3b20843; version 0.9.8-beta.4 was confirmed alongside the untouched Stable 0.9.7. No target-app force-stop or live LSPosed camera delivery was performed in this check.

# SaleMate gallery launch diagnosis

Device: owner's Note 9, LineageOS Android 17. Initial module: 0.9.4-expo-test.

## Observations

- LSPosed loads P2C_X into `com.anonymous.salemate`, with the switch enabled.
- Both in-memory CameraX entry hooks register successfully.
- Every shutter press reaches the module, but opening GalleryActivity fails before
  any image selection. ActivityTaskManager returns START_CLASS_NOT_FOUND (-92).
- Launching that same installed/exported activity from the shell succeeds.
- The original catch converted the exception into a cancellation without logging
  its cause, explaining the apparently unresponsive repeatable shutter button.
- Added explicit PICK_IMAGE action and matching exported intent filter. Installed
  0.9.5-launch-test (versionCode 17); build and lint passed. Device retest confirms
  the named action alone does not fix this device's ActivityNotFoundException.

## Device configuration conflict

HMA-OSS's SaleMate policy is blacklist mode and applies the xposed/root-app presets,
with no per-app opposite-list exception. Source review confirms extraOppositeAppList
in blacklist mode permits a package before evaluating templates/presets.

Backed up the complete original HMA configuration and added only
`com.phantom.p2cx` to SaleMate's extraOppositeAppList. Other rules/settings remain
unchanged. The first ADB stdin write did not complete; it was terminated, and the
complete configuration was restored from backup using a staged file. Read-back
was compared to the expected complete JSON before resuming testing.

No root-hiding/Play Integrity settings were disabled. No third-party APK was edited.
The owner's retest and fresh LSPosed logs confirmed the gallery now opens. Image
return then exposed a separate provider lookup failure; see TESTING-0.9.6-transfer.md.
No SaleMate save/upload action was performed by the assistant.

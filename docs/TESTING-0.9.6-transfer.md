# Selected-image handoff: 0.9.6-transfer-test

After the per-app HMA exception, the Note 9 opens the gallery correctly. Returning
an edited image still failed with `FileNotFoundException: No content provider` for
the module's ImageProvider. The provider is installed, and dumpsys confirms the
target UID already holds the read URI grants. Do not broaden provider export or
remove file protections to address this.

## Result-scoped transport

GalleryActivity retains the normal URI/grant and additionally attaches a Binder
capability to the result for the original calling package's UID. The in-memory
CameraX adapter uses it to obtain a read-only ParcelFileDescriptor directly from
the module, avoiding a second ContentProvider lookup. JPEG data is streamed on
the background delivery thread; it is not placed in an Intent or Binder payload.

- Server binds one already-confirmed UUID JPEG in the module cache; no caller path
  is accepted by the transaction.
- Only the original caller UID can open it, once, within ten minutes.
- The provider remains non-exported and the fallback URI protocol is unchanged.
- Other packages/UIDs and attempts to reference another cache/private path fail.
- The returned descriptor is read-only and closes with the input stream.

## Validation

- Debug APK, instrumentation APK and lint passed.
- transferOnly instrumentation passed: >2 MiB stream transfer, small Intent with
  no file descriptors, capability preserved through parceling, one-use behavior,
  rejection of the wrong UID and path restriction.
- salemateOnly instrumentation still passes the actual Expo JPEG, cache/base64,
  Promise/fast-event and cancellation contracts.
- Installed versionCode 18 on the physical Note 9 and restarted SaleMate.
- Owner confirmed the selected image returns into SaleMate successfully on the
  Note 9. LSPosed independently logged `P2C_X in-memory image delivered:
  com.anonymous.salemate` at 20:37:39 on 2026-12-05.
- This confirms the tested gallery/edit/confirm round trip. It does not establish
  every SaleMate screen, PictureRef option, or server-side save/upload behavior.
- No login, save/upload action or release was performed.

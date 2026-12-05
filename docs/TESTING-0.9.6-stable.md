# v0.9.6 stable validation

- Release APK: com.phantom.p2cx, versionName 0.9.6, versionCode 19, debugging disabled.
- APK signature verification passed; certificate matches published stable v0.9.1.
- `npm run test:control` passed signed bridge/token and automatic-approval checks.
- `:app:assembleRelease :app:assembleDebugAndroidTest :app:lintRelease --offline` passed.
- Release APK upgraded the emulator app successfully. The matching instrumentation
  APK passed transferOnly, salemateOnly, timestampOnly and controlOnly against
  this release build.
- Transfer tests cover >2 MiB streaming, parcel-safe capability, UID restriction,
  one-use behavior and private-path rejection.
- Actual SaleMate DEX tests cover in-memory capture entry points, JPEG planes and
  metadata, Expo processing/cache/base64, Promise/fast event and cancellation.
- Actual Timestamp DEX tests cover native bridge arguments, JPEG dimensions/path,
  crop/mirror processing and invalid input. WebView capture is not covered.
- Control tests cover permissions/offline response retention, editor rendering,
  recommendations, crop zoom and output invariance.
- Before promotion, the owner confirmed the gallery/edit/confirm result returns
  into SaleMate on the Note 9 with build 0.9.6-transfer-test. No capture logic was
  changed when promoting to stable. See TESTING-0.9.6-transfer.md for live evidence.
- Fresh full LSPosed callbacks were not automated on the emulator. No server-side
  SaleMate save/upload was tested. HMA must permit launching the module gallery.
- Publication candidates were checked for local deployment credentials; private
  environment/configuration/signing files and third-party APK fixtures are excluded.

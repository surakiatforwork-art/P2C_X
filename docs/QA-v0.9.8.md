# Stable v0.9.8 verification

- Application ID: `com.phantom.p2cx`
- Label: `P2C_X`
- Version: `0.9.8`, versionCode `31`
- Release is non-debuggable; capture contracts/manual methods are enabled independently of the isolated Beta channel.
- APK SHA-256: `cffa129d2c5fc82e3912d7d0baf2b3d016d30c9a3a655eec8dd76ee7b73fd10c`

## Upgrade preservation

The release certificate was compared with the distributed v0.9.7 APK and matched. `adb install -r` updated the physical test device e3b20843 from Stable 0.9.7 to 0.9.8. Before/after typed preference comparisons preserved all 143 inspected values in 16 state/editor/gallery/name groups. No app data was cleared, neither package was uninstalled, and Beta remains independently installed. A private local pre-upgrade preference snapshot was retained outside tracked release sources.

## Checks

Release assembly and full release lint passed. Server bridge/Sheets/admin tests passed, including read-only name lookup, immutable stored names, block/global/minimum-version retention and configurable approval.

The following instrumentation branches passed on emulator-5580 using the original stable package namespace:

- Contract isolation/transport and backups (`betaOnly`, historical test name)
- Manual per-app methods (`manualOnly`)
- Actual GhostShift 1.73 DEX (`ghost173Only`)
- Keeper, earlier GhostShift and Nera DEX (`targetsOnly`)
- SaleMate/Expo memory callbacks (`salemateOnly`)
- Caller-bound image transfer (`transferOnly`)
- Prepared result/pixel/native buffer helpers (`preparedOnly`)
- Timestamp bridge (`timestampOnly`)
- Name recovery/validation (`greetingOnly`)
- Minimum-version screen/recovery (`policyOnly`)
- Root command validation/settings fallback destination (`restartOnly`)
- Stable identity and full optional updater (`stableUiOnly`)
- Mandatory naming, returning-user popup, connected indicator and network failure UI (`greetingUiOnly`)

DEX/helper tests do not establish live camera compatibility for every app. Standby WebView/Camera2/native/RAW/HDR/video paths are not promoted to supported runtime adapters by this merge. No Messenger compatibility claim is made.

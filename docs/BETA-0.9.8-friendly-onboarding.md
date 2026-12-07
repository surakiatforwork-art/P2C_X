# 0.9.8-beta.7: friendly greeting and device-name recovery

The greeting card is the first home section. It says “สวัสดี [ชื่อ] 👋” instead of account/permission language. The successful state is “เชื่อมต่อระบบแล้ว” with a green check; pending, offline, blocked, global pause and mandatory-update states retain distinct non-success wording. Technical device-code copying moved into connection help. Existing authorization and minimum-version enforcement are preserved.

## Identity flow

1. A locally named installation continues its normal check-in flow and accepts the server's stored name.
2. Without a confirmed local name, the app performs a device-code lookup before showing any naming form. The lookup sends the same hashed device identifier used by the existing system and the app version; it does not upload usage or model information.
3. A definitive `found:false` response enables the mandatory “สวัสดีเพื่อนใหม่” dialog. It contains one nickname input and one submit button; no postpone button, outside dismissal or navigation into app features is available. Back exits the activity rather than bypassing the form. Names retain the existing 1–40 code-point validation. Draft text survives activity recreation.
4. A known device response restores the server's existing name/token, retains its status/policy, and shows an ordinary dismissible “สวัสดี [ชื่อ]” welcome popup without a naming field. A subsequent normal check-in uses the existing approval policy.
5. A network failure is not interpreted as a new device. The app offers retry/application settings instead of asking for a replacement name. Lookup failures cannot create or rename an account.

## Backend compatibility

The existing access endpoint additionally accepts `type:lookup`. Unknown devices receive no access decision or token. Known devices receive the existing identity and current-version policy decision. Apps Script lookup reads device records without registering, renaming, approving or writing usage. An existing legacy record with an empty nickname may acquire its first name through registration, preserving its status. Existing nonempty names remain immutable from the app; administrator changes remain supported.

Apps Script version 8 and the Vercel access backend were deployed without changing deployment identifiers, signing secrets, spreadsheet schema, device records or administrative policy. A private pre-deployment source/config backup was kept. Register/check-in behavior for existing releases remains backward compatible.

## Verification

- Server unit checks passed: lookup absence, name/token restoration, no new registration/audit writes, preserved block, existing approval/minimum-version semantics.
- Live API read-only checks passed for unknown and existing device codes, including a blocked device; device count and administrative policy were unchanged. No registration was made by the live verification.
- Android release build, full lintRelease and APK signature verification passed.
- `greetingOnly`, `greetingUiOnly`, `policyOnly` and `betaOnly` passed on the emulator. UI checks covered no-skip mandatory naming, disabled entry points, recovery popup without input, green accepted state and network-failure distinction. Identity fixtures were isolated or restored; no UI-test identity was registered with the live service.
- Beta.7 was installed in place on device e3b20843 and opened without clearing app data. The original Stable package remains separate.

For the small UI-only test package, build with `-Pp2cxUiTests=true`; APK fixtures are omitted. Omit this property when running the real target-DEX tests. Incremental APK packaging can retain unused ZIP space after removing large assets; recreating only the generated test APK avoids unnecessary emulator storage use.

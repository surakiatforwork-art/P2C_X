# v0.9.7 validation and registration investigation

Stable validation completed: backend and admin JavaScript contracts; approval policy authorization and validation; automatic/manual modes; numeric minimum-version comparisons; cached-policy refresh; explicit block preservation; app permission retention; version-gate screen and recovery; release signature matches 0.9.1; versionCode 22/versionName 0.9.7; debugging disabled; SaleMate in-memory and Binder transfer contracts; Timestamp native contracts. Light/dark dialogs were visually checked on the emulator. The stable APK was installed over the Note 9 test version without clearing data.

Live deployment: Apps Script version 7 and Vercel production admin updated. Public API registration returned policy metadata and honored the current approval mode. The synthetic QA record was blocked after verification. Existing policy was preserved (minimum 0.0.0, automatic approval on); no global version gate was enabled on real users during tests.

Minimum-version policy is applied on successful checks, with last-known decisions retained offline. Source-level legacy clients without server access cannot be remotely disabled.

Network notice build (`0.9.7-network-test`, code 21): registers the public default-network callback while MainActivity is visible. Android's blocked status triggers a single notice per foreground visit with an app-details settings button. Returning from that button retries enrollment/check-in. DNS failures alone do not trigger the notice. Blocked-status callbacks require Android 10 or later; older supported Android versions retain the connection error text. The callback does not change permissions or network policy.

Note 9 manual validation: network allowed showed no notice; disabling app network access caused the notice; its settings button opened P2C_X app details. Network access was restored after testing. Release build and release lint passed.

The published v0.9.6 APK registered a fresh emulator nickname and received automatic approval from the production service on 2026-12-06. The registration source and endpoint are unchanged from v0.9.1. The affected physical-device failure was subsequently reproduced as described below.

Confirmed recovery weaknesses: request exceptions were discarded, the UI provided no in-flight status, and an unsuccessful first registration waited 12–18 minutes before retrying.

The stable build retains the diagnostic build's sanitized DNS, timeout, TLS, HTTP, or generic connection failures. It retries devices without a registration token after 15 seconds; enrolled devices keep the existing randomized interval. It preserves saved names, tokens, and permission decisions. Network errors never grant access.

Validation: release build and release lint passed; control-only instrumentation passed, including short registration retry, normal enrolled interval, explicit approval/block, and retention of decisions on offline/malformed responses. Fresh registration with the original v0.9.6 APK was confirmed in both the app UI and backend records.

The user subsequently confirmed the network-notice build worked after installing over 0.6.0. Stable publication follows the completed validation above.

Manual emulator offline check: disabling Wi-Fi and mobile data, then pressing permission retry displayed the DNS/network failure message; the existing approval was retained. Emulator network settings were restored after the check.

Affected Note 9 reproduction: user cleared app data, installed 0.6.0, then updated to 0.9.6 and submitted nickname `pptest`. The app remained unregistered. Diagnostic build reported UnknownHostException category while shell DNS resolved the service successfully. Android netpolicy showed UID 10234 policy 262144 (REJECT_ALL). In app data usage settings, Allow network access was off. Enabling it removed REJECT_ALL. This establishes a per-app network restriction on the affected device; the origin of that setting and whether other users have the same restriction remain unconfirmed.

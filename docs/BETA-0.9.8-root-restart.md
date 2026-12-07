# Beta 0.9.8-beta.2: scope requests and app restart

The main screen opens a module-owned scope/restart screen. It lists visible launcher apps and existing framework scopes, excluding the module packages and system apps. Package visibility uses a launcher intent query, not QUERY_ALL_PACKAGES. Apps hidden by the OS/package visibility policy may require adding through LSPosed.

The installed libxposed service 101.0.0 exposes getScope/requestScope. Requests retain the framework confirmation. After an approval callback, the exact requested package must appear both in the callback and the framework's re-queried scope before a restart is offered. Failure or denial never force-stops an app. The initial module activation still happens in LSPosed.

The user may explicitly request root via su or use the force-stop action. Root is not a manifest/runtime permission and is never silently granted. Approval belongs to the installed root manager. A successful check is informational: every stop executes a new root-UID guard. The command uses the module's Android user, validated package names, a bounded wait and bounded output. No package data, runtime grants, framework database or root-manager settings are modified.

Every stop requires an app-named confirmation about unsaved work. The module packages, system/privileged UIDs, system apps and shared-UID apps cannot be stopped through this root action. No reboot or automatic relaunch occurs. Success offers an explicit launch button. A root denial, unavailable su, timeout or nonzero result offers an app-themed popup opening ACTION_APPLICATION_DETAILS_SETTINGS for that exact app, where the user can press Force stop manually. The OS page is not automated.

The option to offer restart after scope approval is enabled by default, stored privately, and can be disabled. It is not an automatic consent to discard work. Scope changes alone do not change capture method selection or add WebView capture support.

Validation includes command injection rejection, correct Android user selection, root UID guard, exact app-settings destination, release build/lint and emulator checks. Actual LSPosed approval and root-manager behavior require a physical-device interaction; emulator contracts do not establish those results.

## Verification result

Release build and full lintRelease passed (existing warnings remain). restartOnly checks and betaOnly regression checks passed on emulator-5580. The scope screen opened successfully and the real no-su request displayed the root-denial popup. No target apps were stopped as part of validation. Physical LSPosed request approval and root-authorized stop remain to be tested interactively.

APK: `artifacts/beta/P2C_X-v0.9.8-beta.2.apk`, application ID `com.phantom.p2cx.beta`, versionCode 25.
SHA-256: `800b5b39223e63396f518e161c314c92c2fdd76dab4dd25d3f62ed01574e7110`.

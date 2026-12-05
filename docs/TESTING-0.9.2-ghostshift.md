# GhostShift 1.64 compatibility

GhostShift 1.64 uses the R8 capture callback `l6.s` with `z6.e.k0` and
`z6.c.u0`, replacing the previously supported 1.29 callback `j6.f` with
`x6.e.f0` and `x6.c.o0`. The release build has removed the normal CameraX
callback methods and result/exception constructors. The old adapter therefore
fails before opening the picker and leaves the original capture untouched.

Added the verified 1.64 adapter while preserving the original 1.29 adapter.
The scoped configuration observed during diagnosis did not include GhostShift;
the owner confirmed they removed it after the earlier failed test.

Validation:

- Debug build, instrumentation build and lint passed.
- Installed the actual GhostShift 1.64 release APK on the test emulator.
- `am instrument -w -e ghostOnly true com.phantom.p2cx.test/com.phantom.p2cx.ContractChecks`
  passed DEX capture discovery, output options, renamed capture signature,
  viewport/rotation contract, JPEG output, success URI callback and cancellation.
- This isolated APK test does not prove live LSPosed interception or gallery return
  on the physical phone. Those require selecting GhostShift in the module scope
  and restarting the target after installing the patched module.
- Physical device log subsequently confirmed the previous failure:
  `Unsupported CameraX callback layout` with `y.f0.G(y.d0, Executor, l6.s)`.
  Patched build 0.9.2-ghostshift-test (versionCode 14) installed successfully;
  fresh GhostShift process loads the module with enabled remote settings and
  registers that capture method. Full user capture/return remains to be confirmed.

# Keeper file-capture transfer fix

Note 9 with P2C_X stable 0.9.7 and Image Keeper 1.4.16: LSPosed loaded the module and intercepted CameraX successfully. The recorded selection failed during output writing with `FileNotFoundException: No content provider: content://com.phantom.p2cx.images/...`. Account approval and remote module switch were valid. SaleMate's in-memory path successfully delivered its image in the same session.

The CameraX file-output branch did not pass the result's existing caller-bound image transfer to CaptureOutput. It continued opening the provider URI while the in-memory branch already used the transfer.

The fix passes the existing capability through file, stream and MediaStore output writing. It preserves one-use, UID-bound read access and does not change provider export or app visibility settings. Legacy results without a transfer retain the existing URI path.

Validation: release build/lint passed. Instrumentation wrote the full JPEG to file and stream using a Context that rejects any content-resolver lookup; byte comparisons, cancellation, large-file transport, one-use reads, UID isolation and invalid path checks passed. Physical-device user confirmation is pending. Build: 0.9.8-keeper-test (code 23); no public release yet.

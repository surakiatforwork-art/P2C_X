# SaleMate runtime compatibility investigation

No SaleMate source or decompiled method bodies were opened. Runtime method/type metadata and device logs only.

Device: Samsung Note 9 SM-N960F. Native package reports 24.0.0; app UI reports 25.0.0. Earlier V2408A is not connected.

Runtime standard ImageCapture class unavailable in current process; scanner candidate ho2 did not expose the supported capture contract. ExpoCameraView.takePicture(PictureOptions, promise, File, context) remains callable. Added scoped Expo bridge for the existing manually selected JPEG-memory profile; other profiles and packages remain unchanged. PictureRef/non-JPEG requests retain the original capture.

Observed tests:
- Build and lint passed.
- Shutter opens P2C_X gallery via Expo bridge.
- Cancel returns to camera; subsequent shutter opens gallery again.
- Generated 640x480 JPEG selected, confirmed; promise delivered with fast=false; SaleMate displays one pending image.
- No Finish/Save/Upload pressed. Existing app data retained via adb install -r.

Not verified: fast=true event path, base64/exif option paths, the disconnected V2408A device, and independently native-built version 25.

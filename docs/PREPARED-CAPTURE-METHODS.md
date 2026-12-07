# Prepared still-capture methods

## Scope and activation

These are explicit, standby data/result adapters. No new package detection, automatic route selection, hook installation, app setting, permission grant, camera access, upload or runtime registration was added. `CameraHook.onPackageReady` keeps its existing Intent, CameraX and explicit Timestamp setup. The separate Keeper file-transfer fix remains in the working tree.

`CaptureMethods.inventory()` is an inventory, not a dispatcher. New preparation code is called only by tests or a future adapter explicitly invoking it. The Note 9 installation was not replaced during this preparation work. The emulator received the build for isolated validation. No release or push was performed for this stage.

## Existing methods retained

| Family | Existing handler | Result |
| --- | --- | --- |
| ACTION_IMAGE_CAPTURE / ActivityResultContracts TakePicture | CameraHook | Requested output URI or thumbnail Bitmap |
| CameraX file capture | CameraXHook, CaptureOutput | Atomic JPEG file and original callback; Keeper |
| CameraX output stream | CaptureOutput | Write caller-owned stream without closing it |
| CameraX MediaStore | CaptureOutput | Insert/write result URI and original callback |
| Obfuscated CameraX | DexCaptureScanner, CaptureCallback | Nera/GhostShift version-specific contracts |
| CameraX JPEG memory capture | MemoryCapture | ImageProxy JPEG, dimensions, crop, ImageInfo; Expo/SaleMate |
| Timestamp native plugin | TimestampHook | Existing prepareJpeg and Capacitor path/width/height response |

## Added standby methods

| Method | Implementation | What is actually prepared |
| --- | --- | --- |
| Confirmed JPEG source | PreparedFrame.read | Read once from URI or existing UID-bound Binder transport; bounded bytes and dimensions |
| File / URI / stream | PreparedResults | Atomic file replacement, caller-owned stream writes, Intent output URI |
| MediaStore / ContentResolver collection | PreparedResults.writeCollection | Pending insert for MediaStore, write, publish; delete only the inserted row on failure/cancellation |
| Camera Intent thumbnail | PreparedResults.cameraIntent | Bitmap in data extra, max edge 256; output-URI variant returns empty result Intent |
| Legacy android.hardware.Camera | PreparedResults.legacyJpeg | One-shot PictureCallback JPEG delivery on supplied Executor; caller supplies its Camera and owns preview/shutter lifecycle |
| Bitmap | PreparedFrame.bitmap/thumbnail | Owned decoded Bitmap or bounded thumbnail; consumer recycles it |
| JPEG / PNG / WebP | PreparedFrame | Preserve JPEG bytes or explicitly re-encode; no silent format substitution |
| Base64 / data URL | PreparedFrame | No-wrap Base64 or data:image/jpeg;base64; maximum 8 MiB input for bridge strings |
| Planar YUV_420_888 / I420 | FramePixels | BT.601 limited-range SDR Y/U/V planes, ceil chroma dimensions for odd sizes |
| NV21 | FramePixels.nv21 | Interleaved VU; rejects odd dimensions |
| RGBA_8888 | FramePixels | Explicit RGBA byte order and row/pixel stride |
| CameraX JPEG/YUV/RGBA ImageProxy | PreparedImageProxy | Interfaces in target loader; read-only planes, dimensions, crop and timestamp, idempotent close; getImage is null |
| Expo picture response | PreparedResults.expo | URI, dimensions, optional Base64 schema; does not replace Expo's processor, Promise, fast event or PictureRef |
| React Native Image Picker response | PreparedResults.reactNativePicker | assets array with local URI/path, dimensions, size, name, MIME and optional Base64; real WritableMap/Promise binding is still separate |
| Capacitor Photo | PreparedResults.capacitor | URI, Base64 and DataUrl variants. URI requires the owning runtime to supply converted webPath; saved remains false |
| Cordova camera | PreparedResults.cordova | Explicit plugin-major choice: v7 legacy path/Base64, v8+ file URI/data URL |
| Flutter file result | PreparedResults.flutterPath | Valid receiving-app private file path, for a future plugin-specific XFile/channel adapter; no fabricated Dart object |
| WebView Canvas still result | PreparedFrame.dataUrl | Encoded still image only; no evaluateJavascript, getUserMedia or video-track interception |
| WebView HTML file chooser | PreparedResults.webFileChooser | One-shot ValueCallback of Uri array or null cancellation; owning app must supply readable URI/grant; no WebChromeClient hook |
| Camera2/ImageReader writable buffers | PreparedImageWriter | Explicit YUV/RGBA ImageWriter producer; respects actual native row/pixel strides, checks capacity, transfers image ownership and sets a monotonic timestamp |

Framework builders return data schemas, not initialized framework runtime objects. Their integration must bind the real callback/channel/Promise of the specific plugin version. None is advertised as a universal native plugin replacement.

## Camera2/native limitations

The real ImageWriter → ImageReader YUV and RGBA round trips pass on the emulator. This establishes buffer production, **not** interception of a CameraCaptureSession. Camera request sequencing, CaptureResult/TotalCaptureResult, camera timestamps, surfaces, frame numbers, image ownership and consumer lifecycle still need a concrete session adapter and hardware tests.

JPEG ImageReader/BLOB production is not implemented through ImageWriter. A compressed byte array is not sufficient to claim a valid native JPEG Image. PRIVATE/hardware buffers, sensor RAW/Bayer/DNG, RAW+JPEG callbacks, JPEG_R gain maps/Ultra HDR, device HEIC encoding, NDK/JNI sessions, live preview/video, audio and secure capture are not enabled or claimed supported. Selected SDR JPEG cannot recreate original sensor data. Unsupported pixel formats fail explicitly.

## Ownership and limits

- Source is an already-rendered upright JPEG, not an arbitrary unrotated camera file.
- Encoded source limit 64 MiB, dimensions at most 8192 per side and 24 million pixels. Base64 bridge input limit 8 MiB. No auto-downscaling or silent success on truncation.
- Caller selects exactly one route, handles app lifecycle/permissions and checks module policy. No route fallback runs automatically.
- File moves are atomic in the destination directory. Streams remain caller-owned. A failed collection insertion is rolled back; an already-existing caller URI cannot provide transactional rollback.
- Once completion prevents duplicate callbacks and does not send a second completion if a consumer callback throws. It is not a full asynchronous camera request scheduler.
- ImageWriter dequeue can block, so queue rejects the main thread. Caller owns a dedicated worker, writer/reader lifecycle, supported surface format and matching dimensions.

## Validation

Build: release APK and instrumentation APK plus release lint. Instrumentation entry:

```text
adb -s emulator-5580 shell am instrument -w -e preparedOnly true com.phantom.p2cx.test/com.phantom.p2cx.ContractChecks
```

Checks cover exact JPEG output, atomic-file cancellation, stream ownership, Intent thumbnail/output URI, all framework schemas, Cordova version differences, callback one-shot/rejection/cancellation, encoding round trips, numerical YUV samples, NV21 order, odd chroma sizes, buffer padding/interleaving, rejected invalid formats/short buffers, actual CameraX interfaces from the SaleMate APK, close behavior, MediaStore pending/publish and failure rollback through a local isolated provider, and real native YUV/RGBA ImageWriter → ImageReader pixel comparisons.

No new target-app runtime route was activated to obtain these results.

## Primary references consulted

- Android ImageCapture: https://developer.android.com/reference/androidx/camera/core/ImageCapture
- Legacy PictureCallback: https://developer.android.com/reference/android/hardware/Camera.PictureCallback
- ImageWriter lifecycle and buffer ownership: https://developer.android.com/reference/android/media/ImageWriter
- Image plane strides: https://developer.android.com/reference/android/media/Image.Plane
- WebView file chooser callback: https://developer.android.com/reference/android/webkit/WebChromeClient
- Capacitor Camera Photo/result types: https://capacitorjs.com/docs/apis/camera
- Cordova camera return formats by plugin major: https://cordova.apache.org/docs/en/latest/reference/cordova-plugin-camera/
- React Native Image Picker asset schema: https://github.com/react-native-image-picker/react-native-image-picker
- Flutter Camera example/XFile usage: https://pub.dev/packages/camera/example

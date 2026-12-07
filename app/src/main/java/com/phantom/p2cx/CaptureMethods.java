package com.phantom.p2cx;

import java.util.List;

/** Inventory only. Deliberately no detect(), select(), install(), package scan or persisted preference. */
final class CaptureMethods {
    enum Readiness { EXISTING_ROUTE, PREPARED_ONLY, BUFFER_ONLY, UNSUPPORTED }
    static final class Method {
        final String id,implementation;final Readiness readiness;
        Method(String id,Readiness readiness,String implementation){this.id=id;this.readiness=readiness;this.implementation=implementation;}
    }
    static List<Method> inventory(){return List.of(
        new Method("camera-intent-output",Readiness.EXISTING_ROUTE,"CameraHook / PreparedResults.cameraIntent"),
        new Method("camera-intent-thumbnail",Readiness.EXISTING_ROUTE,"CameraHook / PreparedFrame.thumbnail"),
        new Method("camerax-file",Readiness.EXISTING_ROUTE,"CaptureOutput / PreparedResults.writeFile"),
        new Method("camerax-stream",Readiness.EXISTING_ROUTE,"CaptureOutput / PreparedResults.writeStream"),
        new Method("camerax-mediastore",Readiness.EXISTING_ROUTE,"CaptureOutput / PreparedResults.writeCollection"),
        new Method("camerax-jpeg-imageproxy",Readiness.EXISTING_ROUTE,"MemoryCapture / PreparedImageProxy"),
        new Method("obfuscated-camerax",Readiness.EXISTING_ROUTE,"DexCaptureScanner / CaptureCallback: Nera, GhostShift"),
        new Method("timestamp-native",Readiness.EXISTING_ROUTE,"TimestampHook.Contract"),
        new Method("camerax-yuv420-imageproxy",Readiness.PREPARED_ONLY,"PreparedImageProxy / FramePixels"),
        new Method("camerax-rgba-imageproxy",Readiness.PREPARED_ONLY,"PreparedImageProxy / FramePixels"),
        new Method("legacy-camera-jpeg",Readiness.PREPARED_ONLY,"PreparedResults.legacyJpeg"),
        new Method("jpeg-bytes",Readiness.PREPARED_ONLY,"PreparedFrame.jpeg"),
        new Method("bitmap",Readiness.PREPARED_ONLY,"PreparedFrame.bitmap"),
        new Method("png-webp-encoding",Readiness.PREPARED_ONLY,"PreparedFrame.encode"),
        new Method("nv21-i420-planes",Readiness.PREPARED_ONLY,"FramePixels"),
        new Method("expo-picture-result",Readiness.PREPARED_ONLY,"PreparedResults.expo; original Expo callback remains preferred"),
        new Method("react-native-image-picker",Readiness.PREPARED_ONLY,"PreparedResults.reactNativePicker"),
        new Method("capacitor-photo",Readiness.PREPARED_ONLY,"PreparedResults.capacitor"),
        new Method("cordova-camera",Readiness.PREPARED_ONLY,"PreparedResults.cordova, explicit plugin major"),
        new Method("flutter-file-path",Readiness.PREPARED_ONLY,"PreparedResults.flutterPath; bridge binding still required"),
        new Method("webview-canvas-data-url",Readiness.PREPARED_ONLY,"PreparedFrame.dataUrl; no WebView hook"),
        new Method("webview-file-chooser",Readiness.PREPARED_ONLY,"PreparedResults.webFileChooser; owning app supplies readable URI"),
        new Method("camera2-imagereader-yuv-rgba",Readiness.BUFFER_ONLY,"PreparedImageWriter; no session or CaptureResult replacement"),
        new Method("raw-dng-private-hardware",Readiness.UNSUPPORTED,"Needs sensor/native contracts; cannot derive genuine RAW from JPEG"),
        new Method("jpeg-r-ultra-hdr-heic",Readiness.UNSUPPORTED,"No gain map or device encoder adapter"),
        new Method("video-getusermedia-native-camera-session",Readiness.UNSUPPORTED,"Still-result adapters are not stream/session replacements")
    );}
}

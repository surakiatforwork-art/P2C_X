package com.phantom.p2cx;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

/** CameraX's in-memory JPEG contract used by Expo Camera. No Expo promise is fabricated. */
final class MemoryCapture {
    private final Object callback;
    private final Method success, failure;
    private final Constructor<?> error;
    final Class<?> imageType;

    static boolean supports(Method method) {
        Class<?>[] types = method.getParameterTypes();
        if (method.getReturnType() != void.class || types.length != 2 || types[0] != Executor.class) return false;
        try {
            Class<?> image = Class.forName("androidx.camera.core.ImageProxy", false, types[1].getClassLoader());
            types[1].getMethod("onCaptureSuccess", image);
            return image.isInterface();
        } catch (ReflectiveOperationException | LinkageError e) { return false; }
    }

    MemoryCapture(Object callback) throws Exception {
        this.callback = callback;
        ClassLoader loader = callback.getClass().getClassLoader();
        imageType = Class.forName("androidx.camera.core.ImageProxy", false, loader);
        Class<?> exception = Class.forName("androidx.camera.core.ImageCaptureException", false, loader);
        success = callback.getClass().getMethod("onCaptureSuccess", imageType);
        failure = callback.getClass().getMethod("onError", exception);
        error = exception.getDeclaredConstructor(int.class, String.class, Throwable.class);
        success.setAccessible(true); failure.setAccessible(true); error.setAccessible(true);
        if (!imageType.isInterface()) throw new IllegalArgumentException("Unsupported ImageProxy implementation");
    }

    Image prepare(Context context, Uri source) throws Exception {
        return prepare(context, source, null);
    }

    Image prepare(Context context, Uri source, android.os.IBinder transfer) throws Exception {
        byte[] jpeg;
        try (InputStream input = ImageTransfer.open(context, source, transfer); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new java.io.IOException("Cannot read selected JPEG");
            byte[] buffer = new byte[65536]; int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > 64 * 1024 * 1024) throw new java.io.IOException("Selected JPEG exceeds memory limit");
                output.write(buffer, 0, count);
            }
            jpeg = output.toByteArray();
        }
        return image(imageType, jpeg);
    }

    void success(Image image) throws Exception {
        try { success.invoke(callback, image.proxy); }
        catch (Exception e) { image.close(); throw e; }
        // Ownership passes to the callback, which must close ImageProxy after reading it.
    }
    void failure(String message) throws Exception { failure.invoke(callback, error.newInstance(0, message, null)); }

    static Image image(Class<?> type, byte[] jpeg) throws Exception { return new Image(type, jpeg); }

    static final class Image {
        final Object proxy;
        private final AtomicReference<byte[]> data;
        final int width, height;
        private Rect crop;

        Image(Class<?> type, byte[] jpeg) throws Exception {
            BitmapFactory.Options dimensions = new BitmapFactory.Options(); dimensions.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, dimensions);
            if (jpeg.length < 3 || (jpeg[0]&255) != 255 || (jpeg[1]&255) != 216 || dimensions.outWidth <= 0 || dimensions.outHeight <= 0)
                throw new IllegalArgumentException("Expected a valid JPEG");
            width = dimensions.outWidth; height = dimensions.outHeight; crop = new Rect(0,0,width,height);
            data = new AtomicReference<>(jpeg);
            ClassLoader loader = type.getClassLoader();
            Class<?> planesType = type.getMethod("getPlanes").getReturnType(), planeType = planesType.getComponentType();
            Class<?> infoType = type.getMethod("getImageInfo").getReturnType();
            if (!type.isInterface() || !planeType.isInterface() || !infoType.isInterface()) throw new IllegalArgumentException("Unknown CameraX image interfaces");
            Object plane = Proxy.newProxyInstance(loader, new Class<?>[]{planeType}, (object, method, args) -> {
                switch (method.getName()) {
                    case "getBuffer": return ByteBuffer.wrap(bytes()).asReadOnlyBuffer();
                    case "getPixelStride": return 1;
                    case "getRowStride": return width;
                    default: return objectMethod(object,method,args);
                }
            });
            long timestamp = android.os.SystemClock.elapsedRealtimeNanos();
            Object info = Proxy.newProxyInstance(loader, new Class<?>[]{infoType}, (object, method, args) -> {
                switch (method.getName()) {
                    case "getRotationDegrees": return 0; // Editor output is already upright.
                    case "getTimestamp": return timestamp;
                    case "getSensorToBufferTransformMatrix": return new Matrix();
                    case "getTagBundle": return method.getReturnType().getMethod("emptyBundle").invoke(null);
                    case "populateExifData": return null;
                    default: return objectMethod(object,method,args);
                }
            });
            proxy = Proxy.newProxyInstance(loader, new Class<?>[]{type}, (object, method, args) -> {
                switch (method.getName()) {
                    case "getWidth": return width;
                    case "getHeight": return height;
                    case "getFormat": return ImageFormat.JPEG;
                    case "getImageInfo": return info;
                    case "getCropRect": return new Rect(crop);
                    case "setCropRect": crop = args[0] == null ? new Rect(0,0,width,height) : new Rect((Rect)args[0]); return null;
                    case "getPlanes": bytes(); Object array = Array.newInstance(planeType,1); Array.set(array,0,plane); return array;
                    case "getImage": return null; // A selected JPEG has no hardware Media.Image.
                    case "toBitmap": byte[] encoded=bytes(); return BitmapFactory.decodeByteArray(encoded,0,encoded.length);
                    case "close": close(); return null;
                    default: return objectMethod(object,method,args);
                }
            });
        }
        private byte[] bytes() {
            byte[] value = data.get();
            if (value == null) throw new IllegalStateException("ImageProxy closed");
            return value;
        }
        void close() { data.set(null); }
        boolean closed() { return data.get() == null; }
    }

    private static Object objectMethod(Object object, Method method, Object[] args) {
        switch (method.getName()) {
            case "toString": return "P2C_X JPEG " + object.getClass().getInterfaces()[0].getSimpleName();
            case "hashCode": return System.identityHashCode(object);
            case "equals": return args != null && args.length == 1 && object == args[0];
            default: throw new UnsupportedOperationException("Unsupported CameraX image member: " + method);
        }
    }
}

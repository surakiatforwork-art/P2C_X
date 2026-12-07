package com.phantom.p2cx;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/** Adapter for the owner's Timestamp Capacitor camera, including preview snapshots. */
final class TimestampHook {
    static final String PACKAGE = "com.example.timestamp";
    private final RuntimeState state;
    private final ActivityResults results;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean busy = new AtomicBoolean();
    private Pending pending;

    TimestampHook(RuntimeState state, ActivityResults results) { this.state = state; this.results = results; }

    void install(ClassLoader loader) {
        try {
            Class<?> plugin = Class.forName(PACKAGE + ".NativeCameraPlugin", false, loader);
            Class<?> call = Class.forName("com.getcapacitor.PluginCall", false, loader);
            // Validate the complete reply contract before intercepting any captures.
            Method prepare = plugin.getDeclaredMethod("prepareJpeg", File.class, double.class, boolean.class);
            call.getMethod("resolve", prepare.getReturnType());
            call.getMethod("reject", String.class);
            Hooks.method(plugin.getDeclaredMethod("capture", call), new Hooks.Callback() {
                @Override protected void before(Hooks.Call invocation) {
                    if (!state.enabled()) return;
                    try {
                        Contract contract = new Contract(invocation.thisObject, invocation.args[0]);
                        Activity owner = (Activity) plugin.getMethod("getActivity").invoke(invocation.thisObject);
                        if (owner == null || owner.isFinishing() || owner.isDestroyed()) return;
                        if(BuildConfig.CAPTURE_CONTRACTS&&!state.route(owner).equals("timestamp-native"))return;
                        if (!busy.compareAndSet(false, true)) {
                            invocation.setResult(null);
                            main.post(() -> { try { contract.reject("An image selection is already pending"); } catch (Exception e) { Hooks.log(e); } });
                            return;
                        }
                        invocation.setResult(null);
                        CaptureLease lease=BuildConfig.CAPTURE_CONTRACTS?CaptureLease.acquire():null;
                        if(BuildConfig.CAPTURE_CONTRACTS&&lease==null){busy.set(false);main.post(()->{try{contract.reject("Another capture adapter is pending");}catch(Exception e){Hooks.log(e);}});return;}
                        main.post(() -> { pending = new Pending(owner, contract,lease); pending.open(); });
                    } catch (Exception e) { Hooks.log("P2C_X unsupported Timestamp capture: " + e); }
                }
            });
            Hooks.all(Activity.class, "onDestroy", new Hooks.Callback() {
                @Override protected void after(Hooks.Call invocation) {
                    if (pending != null && pending.owner == invocation.thisObject) pending.finish(null, "Camera activity closed");
                }
            });
            Hooks.log("P2C_X Timestamp native capture ready (instant and quality)");
        } catch (Exception | LinkageError e) { Hooks.log("P2C_X Timestamp adapter unavailable: " + e); }
    }

    /** Reflection stays in the target class loader; no Capacitor library is bundled into the module. */
    static final class Contract {
        final Object plugin, call;
        final Method prepare, resolve, reject;
        final double aspect;
        final boolean mirror;
        Contract(Object plugin, Object call) throws Exception {
            this.plugin = plugin; this.call = call;
            prepare = plugin.getClass().getDeclaredMethod("prepareJpeg", File.class, double.class, boolean.class);
            prepare.setAccessible(true);
            if (!JSONObject.class.isAssignableFrom(prepare.getReturnType())) throw new IllegalArgumentException("Unknown Timestamp image result");
            resolve = call.getClass().getMethod("resolve", prepare.getReturnType());
            reject = call.getClass().getMethod("reject", String.class);
            aspect = ((Number)call.getClass().getMethod("getDouble", String.class, Double.class).invoke(call, "aspect", 0.0)).doubleValue();
            mirror = Boolean.TRUE.equals(call.getClass().getMethod("getBoolean", String.class, Boolean.class).invoke(call, "mirror", false));
            if (!Double.isFinite(aspect) || aspect <= 0 || aspect > 10) throw new IllegalArgumentException("Invalid image aspect");
        }
        JSONObject prepare(File file) throws Exception {
            JSONObject result = (JSONObject) prepare.invoke(plugin, file, aspect, mirror);
            if (result == null || result.optInt("width") <= 0 || result.optInt("height") <= 0 || !file.isFile() || file.length() == 0)
                throw new IllegalArgumentException("Invalid Timestamp JPEG result");
            result.put("path", file.getAbsolutePath());
            return result;
        }
        void resolve(JSONObject result) throws Exception { resolve.invoke(call, result); }
        void reject(String message) throws Exception { reject.invoke(call, message); }
        Intent picker() {
            // The viewport aspect is known even though instant mode never calls ImageCapture.
            int width = Math.max(1, (int)Math.round(aspect * 10000));
            Intent picker=ActivityResults.picker().putExtra(TargetProfile.WIDTH, width).putExtra(TargetProfile.HEIGHT, 10000);
            if(BuildConfig.CAPTURE_CONTRACTS)CaptureRouter.annotate(picker,"timestamp-native","Validated capture/prepareJpeg/resolve/reject contract");return picker;
        }
    }

    private final class Pending {
        final Activity owner;
        final Contract contract;
        final AtomicBoolean completed = new AtomicBoolean();
        final Runnable timeout = () -> finish(null, "Image selection timed out");
        int request = -1;
        final CaptureLease lease;ActivityResults.Selection selection;
        Pending(Activity owner, Contract contract,CaptureLease lease) { this.owner = owner; this.contract = contract;this.lease=lease; }
        void open() {
            if (owner.isDestroyed() || owner.isFinishing() || !state.enabled()) { finish(null, "Image selection cancelled"); return; }
            try {
                // Do not call NativeCameraPlugin.capture(): its taking/generation/10s timer
                // would be cancelled by onPause as soon as our gallery opens. Resolve the
                // original Capacitor call independently, while normal camera pause remains intact.
                request = results.open(owner, contract.picker(), selection -> {
                    this.selection=selection;
                    Uri image = selection.image();
                    if (image == null || !state.enabled()) { finish(null, "Image selection cancelled"); return; }
                    new Thread(() -> {
                        File file = null;
                        try {
                            if (completed.get()) return;
                            Context context = owner.getApplicationContext();
                            file = File.createTempFile("timestamp-native-", ".jpg", context.getCacheDir());
                            try (FileOutputStream output = new FileOutputStream(file)) { if(BuildConfig.CAPTURE_CONTRACTS)CaptureOutput.copy(context,image,output,selection.transfer());else CaptureOutput.copy(context, image, output); }
                            JSONObject response = contract.prepare(file);
                            File ready = file;
                            main.post(() -> finish(ready, response));
                        } catch (Exception | OutOfMemoryError e) {
                            if (file != null) file.delete();
                            main.post(() -> finish(null, "Cannot prepare selected image"));
                            Hooks.log("P2C_X Timestamp JPEG: " + e);
                        }
                    }, "P2CX-Timestamp").start();
                });
                main.postDelayed(timeout, 600000);
                Hooks.log("P2C_X Timestamp image selection opened");
            } catch (RuntimeException e) { finish(null, "Cannot open P2C_X gallery"); }
        }
        void finish(File file, Object response) {
            if (!completed.compareAndSet(false, true)) { if (file != null) file.delete(); return; }
            main.removeCallbacks(timeout); results.forget(request);
            try {
                if (file != null && response instanceof JSONObject && !owner.isDestroyed() && !owner.isFinishing() && state.enabled() && (!BuildConfig.CAPTURE_CONTRACTS||lease!=null&&lease.valid())) {
                    contract.resolve((JSONObject) response);
                    if(selection!=null)selection.report(true);
                    Hooks.log("P2C_X Timestamp image delivered");
                    // Timestamp owns the file now and removes it with NativeCamera.release().
                } else {
                    if (file != null) file.delete();
                    contract.reject(response instanceof String ? (String) response : "Image selection cancelled");
                    if(selection!=null)selection.report(false);
                }
            } catch (Exception e) {
                if (file != null) file.delete();
                Hooks.log("P2C_X Timestamp response: " + e);
                if(selection!=null)selection.report(false);
            } finally { if(lease!=null)lease.close();pending = null; busy.set(false); }
        }
    }
}

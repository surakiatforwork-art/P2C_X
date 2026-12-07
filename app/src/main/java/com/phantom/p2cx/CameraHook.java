package com.phantom.p2cx;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.OutputStream;

public final class CameraHook extends io.github.libxposed.api.XposedModule {
    @Override public void onModuleLoaded(ModuleLoadedParam param) { Hooks.attach(this); Hooks.log("P2C_X Modern API " + getApiVersion() + " loaded: " + param.getProcessName()); }
    @Override public void onPackageReady(PackageReadyParam app) {
        if (!app.isFirstPackage()) return;
        if (ModuleIdentity.modulePackage(app.getPackageName()) || app.getPackageName().equals("android")) return;
        RuntimeState state = new RuntimeState(this);
        Hooks.log("P2C_X initial remote switch: " + state.enabled());
        ActivityResults results = new ActivityResults();
        results.install();
        if (TimestampHook.PACKAGE.equals(app.getPackageName())) new TimestampHook(state, results).install(app.getClassLoader());
        new CameraXHook(state, app.getPackageName(), results).install(app.getClassLoader());
        Hooks.all(Instrumentation.class, "execStartActivity", new Hooks.Callback() {
            @Override protected void before(Hooks.Call param) {
                Activity owner = null;
                int intentIndex = -1;
                int requestIndex = -1;
                for (int index = 0; index < param.args.length; index++) {
                    if (param.args[index] instanceof Activity) owner = (Activity) param.args[index];
                    if (param.args[index] instanceof Intent) intentIndex = index;
                    if (intentIndex >= 0 && index > intentIndex && param.args[index] instanceof Integer && requestIndex < 0) requestIndex = index;
                }
                if (owner == null || intentIndex < 0 || requestIndex < 0) return;
                Intent original = (Intent) param.args[intentIndex];
                int originalRequest = (int) param.args[requestIndex];
                if (!MediaStore.ACTION_IMAGE_CAPTURE.equals(original.getAction()) || originalRequest < 0 || !state.enabled()) return;
                if(BuildConfig.CAPTURE_CONTRACTS&&!state.route(owner).equals("camera-intent"))return;
                if(BuildConfig.CAPTURE_CONTRACTS&&(!(param.method instanceof java.lang.reflect.Method)||((java.lang.reflect.Method)param.method).getReturnType()!=Instrumentation.ActivityResult.class))return;
                CaptureLease lease=BuildConfig.CAPTURE_CONTRACTS?CaptureLease.acquire():null;
                if(BuildConfig.CAPTURE_CONTRACTS&&lease==null){param.setResult(new Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null));return;}
                java.util.concurrent.atomic.AtomicBoolean answered=new java.util.concurrent.atomic.AtomicBoolean();
                android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
                final Runnable[] timeout=new Runnable[1];
                Activity caller = owner;
                Uri output = original.getParcelableExtra(MediaStore.EXTRA_OUTPUT);
                int code = results.register(owner, selection -> {
                    if(BuildConfig.CAPTURE_CONTRACTS&&!answered.compareAndSet(false,true))return;
                    if(timeout[0]!=null)main.removeCallbacks(timeout[0]);
                    Uri source = selection.image();
                    if (source == null || !state.enabled()) {
                        results.forward(selection, originalRequest, Activity.RESULT_CANCELED, null);
                        if(lease!=null)lease.close();
                        return;
                    }
                    new Thread(() -> {
                        Bitmap bitmap = null;
                        try {
                            boolean edited = output != null && ModuleIdentity.IMAGE_AUTHORITY.equals(source.getAuthority());
                            if (!edited) {
                                if(BuildConfig.CAPTURE_CONTRACTS){try(PreparedFrame frame=PreparedFrame.read(caller,source,selection.transfer())){bitmap=output==null?frame.thumbnail(256):frame.bitmap();}}
                                else bitmap = Images.decode(caller, source, output == null ? 256 : 4096);
                            }
                            if (!state.enabled()||BuildConfig.CAPTURE_CONTRACTS&&!lease.valid()) throw new java.io.IOException("P2C_X switched off or request expired");
                            Intent response = new Intent();
                            if (output == null) {
                                response.putExtra("data", bitmap);
                                bitmap = null;
                            } else {
                                try (OutputStream destination = caller.getContentResolver().openOutputStream(output, "wt")) {
                                    if (destination == null) throw new java.io.IOException("Cannot open capture output");
                                    if (edited) {if(BuildConfig.CAPTURE_CONTRACTS)CaptureOutput.copy(caller,source,destination,selection.transfer());else CaptureOutput.copy(caller, source, destination);}
                                    else Images.jpeg(bitmap, destination);
                                }
                            }
                            if(BuildConfig.CAPTURE_CONTRACTS&&!lease.valid())throw new java.io.IOException("Capture request expired");
                            results.forward(selection, originalRequest, Activity.RESULT_OK, response);
                            selection.report(true);
                            Hooks.log("P2C_X Camera Intent result delivered: " + app.getPackageName());
                        } catch (Exception | OutOfMemoryError error) {
                            Hooks.log("P2C_X Camera Intent image: " + error);
                            results.forward(selection, originalRequest, Activity.RESULT_CANCELED, null);
                            selection.report(false);
                        } finally { if (bitmap != null) bitmap.recycle();if(lease!=null)lease.close(); }
                    }, "P2CX-intent").start();
                });
                if(BuildConfig.CAPTURE_CONTRACTS){timeout[0]=()->{if(answered.compareAndSet(false,true)){results.forget(code);lease.close();ActivityResults.cancel(caller,originalRequest);}};main.postDelayed(timeout[0],600000);}
                param.args[requestIndex] = code;
                Intent picker=ActivityResults.picker();
                if(BuildConfig.CAPTURE_CONTRACTS)CaptureRouter.annotate(picker,output==null?"camera-intent-thumbnail":"camera-intent-uri","ACTION_IMAGE_CAPTURE with valid request code and "+(output==null?"Bitmap thumbnail":"output URI"));
                param.args[intentIndex] = picker;
                Hooks.log("P2C_X Camera Intent intercepted: " + app.getPackageName());
            }
        });
    }
}

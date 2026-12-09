package com.phantom.p2cx;

import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

final class CameraXHook {
    private final RuntimeState state;
    private final String packageName;
    private final ActivityResults results;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean busy = new AtomicBoolean();
    private WeakReference<Activity> activity = new WeakReference<>(null);
    private final java.util.Set<String> installed = new java.util.HashSet<>();
    private final AtomicBoolean scanning = new AtomicBoolean();
    private boolean expoInstalled;
    private volatile Pending current;
    private long lastMismatch;

    CameraXHook(RuntimeState state, String packageName, ActivityResults results) {
        this.state = state;
        this.packageName = packageName;
        this.results = results;
    }

    void install(ClassLoader loader) {
        if(BuildConfig.CAPTURE_CONTRACTS)Hooks.all(Activity.class,"onDestroy",new Hooks.Callback(){@Override protected void after(Hooks.Call call){Pending pending=current;if(pending!=null&&pending.owner.get()==call.thisObject)pending.cancel("Camera activity closed");}});
        Hooks.all(Activity.class, "onResume", new Hooks.Callback() {
            @Override protected void after(Hooks.Call param) {
                resumed((Activity) param.thisObject);
            }
        });
        Hooks.exact(Instrumentation.class, "callActivityOnResume", Activity.class, new Hooks.Callback() {
            @Override protected void after(Hooks.Call param) {
                resumed((Activity) param.args[0]);
            }
        });
        installCapture(loader);
        Hooks.exact(Application.class, "attach", Context.class, new Hooks.Callback() {
            @Override protected void after(Hooks.Call param) {
                installCapture(loader);
                discover((Context) param.args[0], loader);
            }
        });
    }

    private void resumed(Activity foreground) {
        if (foreground == null || foreground.isFinishing() || foreground.isDestroyed()) return;
        Activity previous = activity.get();
        activity = new WeakReference<>(foreground);
        if (previous != foreground) Hooks.log("P2C_X capture lifecycle resumed: " + packageName);
        installCapture(foreground.getClassLoader());
        discover(foreground, foreground.getClassLoader());
    }

    private synchronized void installCapture(ClassLoader loader) {
        installClass("androidx.camera.core.ImageCapture", loader);
        if (!expoInstalled && packageName.equals("com.anonymous.salemate")) {
            Class<?> bridge=Hooks.find("expo.modules.camera.ExpoCameraView",loader);
            if(bridge!=null)for(Method method:bridge.getDeclaredMethods()) {
                Class<?>[] args=method.getParameterTypes();
                if(!method.getName().equals("takePicture")||method.getReturnType()!=void.class||args.length!=4||args[2]!=java.io.File.class||!args[0].getName().equals("expo.modules.camera.PictureOptions"))continue;
                try {
                    args[1].getMethod("resolve",Object.class);
                    args[1].getMethod("reject",String.class,String.class,Throwable.class);
                    bridge.getMethod("onPictureSaved",android.os.Bundle.class);
                    Hooks.method(method,new Hooks.Callback(){@Override protected void before(Hooks.Call call){interceptExpo(call);}});
                    expoInstalled=true;Hooks.log("P2C_X Expo picture bridge ready: "+packageName);
                }catch(ReflectiveOperationException error){Hooks.log("P2C_X Expo bridge unsupported: "+error.getClass().getSimpleName());}
            }
        }
    }

    private void interceptExpo(Hooks.Call call) {
        Activity owner=activity.get();
        if(!state.enabled()||owner==null||owner.isFinishing()||owner.isDestroyed()||!state.route(owner).equals("camerax-jpeg-memory"))return;
        try {
            if(busy.get()) {
                Method reject=call.args[1].getClass().getMethod("reject",String.class,String.class,Throwable.class);
                reject.setAccessible(true);call.setResult(null);
                reject.invoke(call.args[1],"E_P2CX_BUSY","An image selection is already pending",null);
                return;
            }
            ExpoPictureCallback callback=new ExpoPictureCallback(call.thisObject,call.args[0],call.args[1],owner.getCacheDir());
            CaptureOutput output=new CaptureOutput(new ExpoPictureCallback.Output(callback.file));
            CaptureLease lease=CaptureLease.acquire();
            if(lease==null){callback.file.delete();return;}
            if(!busy.compareAndSet(false,true)){callback.file.delete();lease.close();return;}
            Pending pending=new Pending(owner.getApplicationContext(),output,callback,null,command->main.post(command),ActivityResults.picker(),null,lease);
            current=pending;call.setResult(null);
            Hooks.log("P2C_X Expo JPEG bridge selected: "+packageName);
            main.post(()->pending.open(owner));
        }catch(Exception error){Hooks.log("P2C_X Expo contract rejected; original capture retained: "+error);}
    }

    private void discover(Context context, ClassLoader loader) {
        if (!scanning.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                java.util.Set<String> candidates = DexCaptureScanner.find(context.getApplicationInfo());
                for (String name : candidates) installClass(name, loader);
                installCapture(loader);
                Hooks.log("P2C_X CameraX discovery complete: " + packageName
                        + "; candidates=" + candidates.size() + "; installed=" + installedCount());
            } catch (Throwable error) { Hooks.log("P2C_X CameraX discovery: " + error); }
        }, "P2CX-discovery").start();
    }

    private synchronized int installedCount() { return installed.size(); }

    private synchronized void installClass(String name, ClassLoader loader) {
        if (installed.contains(name)) return;
        Class<?> capture = Hooks.find(name, loader);
        if (capture == null) return;
        for (Method method : capture.getDeclaredMethods()) {
            Class<?>[] types = method.getParameterTypes();
            boolean memory = MemoryCapture.supports(method);
            if (!memory && (method.getReturnType() != void.class || types.length != 3 || types[1] != Executor.class)) continue;
            if (!memory && name.equals("androidx.camera.core.ImageCapture") && !method.getName().equals("takePicture")) continue;
            Hooks.method(method, new Hooks.Callback() {
                @Override protected void before(Hooks.Call param) {
                    intercept(param);
                }
            });
            installed.add(name);
            Hooks.log("P2C_X CameraX ready: " + packageName + " " + method);
        }
    }

    private void intercept(Hooks.Call param) {
        if (!state.enabled()) return;
        Activity owner = activity.get();
        if (owner == null || owner.isFinishing() || owner.isDestroyed()) return;
        String selected=BuildConfig.CAPTURE_CONTRACTS?state.route(owner):null;
        if(selected!=null&&!selected.startsWith("camerax-"))return;
        try {
            CaptureRouter.Plan plan=BuildConfig.CAPTURE_CONTRACTS?CaptureRouter.prepare(owner,(Method)param.method,param.thisObject,param.args):null;
            if(plan!=null&&plan.status!=CaptureRouter.Status.READY){Hooks.log("P2C_X router "+plan.status+": "+plan.reason+"; original capture retained");warn(owner,"P2C_X ยังไม่รองรับ callback ของแอปรุ่นนี้ ไม่ใช่ปัญหา scope");return;}
            boolean inMemory = param.args.length == 2;
            if(selected!=null&&!RouteProfiles.matches(selected,inMemory,plan.output==null?null:plan.output.destinationKind())){
                Hooks.log("P2C_X manual method mismatch: selected="+selected+"; actual="+plan.id+"; no alternative selected");
                String actual=inMemory?"camerax-jpeg-memory":"camerax-"+plan.output.destinationKind();
                warn(owner,"แอปขอ "+RouteProfiles.label(actual)+"\nกรุณาเลือกวิธีนี้ใน P2C_X ไม่มีการเปลี่ยนให้อัตโนมัติ");
                return;
            }
            MemoryCapture memory = plan!=null?plan.memory:inMemory ? new MemoryCapture(param.args[1]) : null;
            CaptureOutput output = plan!=null?plan.output:inMemory ? null : new CaptureOutput(param.args[0]);
            CaptureCallback callback = plan!=null?plan.callback:inMemory ? null : CaptureCallback.create(param.args[2], output);
            Executor executor = (Executor) param.args[inMemory ? 0 : 1];
            // Suppress repeated shutter events while the selected image is pending.
            if (!busy.compareAndSet(false, true)) {
                param.setResult(null);
                executor.execute(() -> {
                    try { if (memory != null) memory.failure("An image selection is already pending"); else callback.failure("An image selection is already pending"); }
                    catch (Exception error) { Hooks.log(error); }
                });
                return;
            }
            CaptureLease lease=BuildConfig.CAPTURE_CONTRACTS?CaptureLease.acquire():null;
            if(BuildConfig.CAPTURE_CONTRACTS&&lease==null){busy.set(false);param.setResult(null);executor.execute(()->{try{if(memory!=null)memory.failure("Another capture adapter is pending");else callback.failure("Another capture adapter is pending");}catch(Exception error){Hooks.log(error);}});return;}
            param.setResult(null);
            Context context = owner.getApplicationContext();
            Pending pending = new Pending(context, output, callback, memory, executor, CaptureRecommendation.attach(ActivityResults.picker(), param.thisObject),plan,lease);
            if(plan!=null){CaptureRouter.annotate(pending.picker,plan.id,plan.reason);Hooks.log("P2C_X router selected "+plan.id+": "+plan.reason);current=pending;}
            main.post(() -> pending.open(owner));
        } catch (Exception error) {
            Hooks.log("P2C_X unsupported CameraX contract: " + error);
        }
    }

    private void warn(Activity owner,String message){
        long now=android.os.SystemClock.uptimeMillis();if(now-lastMismatch<5000)return;lastMismatch=now;
        main.post(()->{if(!owner.isFinishing()&&!owner.isDestroyed())android.widget.Toast.makeText(owner,message,android.widget.Toast.LENGTH_LONG).show();});
    }

    private final class Pending {
        private final Context context;
        private final CaptureOutput output;
        private final CaptureCallback callback;
        private final MemoryCapture memory;
        private final Executor executor;
        private final android.content.Intent picker;
        private final AtomicBoolean answered = new AtomicBoolean();
        private final CaptureRouter.Plan plan;
        private final CaptureLease lease;
        private WeakReference<Activity> owner=new WeakReference<>(null);
        private ActivityResults.Selection selection;
        private int requestCode = -1;
        private final Runnable timeout = () -> cancel("Image selection timed out");

        Pending(Context context, CaptureOutput output, CaptureCallback callback, MemoryCapture memory, Executor executor, android.content.Intent picker,CaptureRouter.Plan plan,CaptureLease lease) {
            this.plan=plan;this.lease=lease;
            this.picker = picker;
            this.context = context;
            this.output = output;
            this.callback = callback;
            this.memory = memory;
            this.executor = executor;
        }

        void open(Activity owner) {
            this.owner=new WeakReference<>(owner);
            if (owner.isFinishing() || owner.isDestroyed()) { cancel("Camera activity closed"); return; }
            try {
                requestCode = results.open(owner, picker, selection -> {
                    this.selection=selection;
                    if (!state.enabled()) {
                        cancel("Image selection cancelled");
                        return;
                    }
                    Uri image = selection.image();
                    if (image == null) { cancel("No selected image"); return; }
                    if (!answered.compareAndSet(false, true)) return;
                    main.removeCallbacks(timeout);
                    new Thread(() -> {
                        try {
                            if (!state.enabled()) throw new java.io.IOException("P2C_X switched off");
                            if (memory != null) {
                                MemoryCapture.Image selected = memory.prepare(context, image, selection.transfer());
                                deliver("in-memory image delivered", () -> {
                                    if (!active()) { selected.close(); memory.failure("Image selection cancelled"); return; }
                                    memory.success(selected);
                                });
                            } else {
                                Uri saved = output.write(context, image, selection.transfer(), this::active);
                                deliver("image saved", () -> {if(!active())failure("Image selection cancelled");else callback.success(saved);});
                            }
                        } catch (Exception | OutOfMemoryError error) {
                            Hooks.log("P2C_X image write: " + error);
                            deliver("image write error", () -> failure("Cannot save selected image: " + error.getMessage()));
                        }
                    }, "P2CX-deliver").start();
                });
                main.postDelayed(timeout, 600000);
                Hooks.log("P2C_X image selection opened: " + packageName);
            } catch (RuntimeException error) {
                Hooks.log("P2C_X gallery launch failed: " + packageName + " " + error);
                Hooks.log(error);
                cancel("Cannot open P2C_X picker: " + error.getClass().getSimpleName());
            }
        }

        private void cancel(String message) {
            if (!answered.compareAndSet(false, true)) return;
            Hooks.log("P2C_X selection cancelled: " + packageName + " reason=" + message);
            results.forget(requestCode);
            main.removeCallbacks(timeout);
            deliver("cancelled", () -> failure(message));
        }

        private void failure(String message) throws Exception { if (memory != null) memory.failure(message); else callback.failure(message); }

        private void deliver(String outcome, Completion completion) {
            Runnable action = () -> {
                try {
                    completion.run();
                    boolean success=(outcome.equals("image saved")||outcome.equals("in-memory image delivered"))&&active();
                    if(success)CaptureRouter.succeeded(plan);
                    if(selection!=null)selection.report(success);
                    Hooks.log("P2C_X " + outcome + ": " + packageName);
                } catch (Throwable error) { if(selection!=null)selection.report(false);Hooks.log("P2C_X callback failed: " + error); }
                finally { busy.set(false);if(lease!=null)lease.close();if(current==this)current=null; }
            };
            try { executor.execute(action); }
            catch (RuntimeException rejected) { main.post(action); }
        }

        private boolean active(){Activity activity=owner.get();return state.enabled()&&(!BuildConfig.CAPTURE_CONTRACTS||lease!=null&&lease.valid()&&activity!=null&&!activity.isFinishing()&&!activity.isDestroyed());}
    }

    private interface Completion { void run() throws Exception; }
}

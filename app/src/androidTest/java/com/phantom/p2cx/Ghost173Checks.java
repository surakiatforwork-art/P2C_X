package com.phantom.p2cx;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import dalvik.system.DexClassLoader;
import java.io.*;
import java.lang.reflect.*;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

final class Ghost173Checks {
    private static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
    private static Object allocate(Class<?> type)throws Exception{Class<?> u=Class.forName("sun.misc.Unsafe");Field f=u.getDeclaredField("theUnsafe");f.setAccessible(true);return u.getMethod("allocateInstance",Class.class).invoke(f.get(null),type);}
    private static void put(Object object,String name,Object value)throws Exception{Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);f.set(object,value);}
    static void run(Context context,Context test,StringBuilder report)throws Exception{
        File apk=new File(context.getFilesDir(),"ghostshift-1.73-fixture.apk");
        if(!apk.exists())try(InputStream in=test.getAssets().open("ghostshift-1.73.apk");FileOutputStream out=new FileOutputStream(apk)){apk.setReadOnly();byte[] buffer=new byte[65536];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);}
        var info=context.getPackageManager().getPackageArchiveInfo(apk.getPath(),0);
        check(info!=null&&info.packageName.equals("com.phantom.ghostshift")&&info.versionName.equals("1.73"),"Actual GhostShift 1.73 fixture");
        info.applicationInfo.sourceDir=apk.getPath();check(DexCaptureScanner.find(info.applicationInfo).contains("y.j0"),"Actual capture discovery");
        ClassLoader loader=new DexClassLoader(apk.getPath(),context.getCodeCacheDir().getPath(),null,context.getClassLoader());
        Class<?> captureType=loader.loadClass("y.j0"),optionType=loader.loadClass("y.f0"),callbackType=loader.loadClass("q6.x"),errorType=loader.loadClass("y.k0");
        File destination=new File(context.getCacheDir(),"ghost173-result.jpg"),source=new File(context.getCacheDir(),"ghost173-source.jpg");
        AtomicInteger success=new AtomicInteger(),failure=new AtomicInteger();
        Object callback=allocate(callbackType),options=allocate(optionType),capture=allocate(captureType);
        put(options,"a",destination);put(callback,"a",destination);put(callback,"d",true);
        Object onSaved=Proxy.newProxyInstance(loader,new Class<?>[]{loader.loadClass("f7.e")},(proxy,method,args)->{
            if(method.getName().equals("m0")){check(Uri.fromFile(destination).equals(args[0])&&Boolean.TRUE.equals(args[1]),"URI and mirror preserved");check(destination.length()>0,"Image exists before callback");success.incrementAndGet();}return null;
        });
        Object onFailed=Proxy.newProxyInstance(loader,new Class<?>[]{loader.loadClass("f7.c")},(proxy,method,args)->{
            if(method.getName().equals("t0")){check(errorType.isInstance(args[0]),"Actual error type");check(!destination.exists(),"Cancellation removes temporary image");failure.incrementAndGet();}return null;
        });
        put(callback,"b",onFailed);put(callback,"c",onSaved);
        Method method=captureType.getDeclaredMethod("G",optionType,Executor.class,callbackType);Object[] args={options,(Executor)Runnable::run,callback};
        var plan=CaptureRouter.prepare(method,capture,args,info.packageName,info.versionName,apk.getPath());
        check(plan.status==CaptureRouter.Status.READY&&plan.id.equals("verified-r8-file"),"GhostShift 1.73 contract ready: "+plan.reason);
        check(RouteProfiles.matches("camerax-file",false,plan.output.destinationKind())&&!RouteProfiles.matches("camerax-jpeg-memory",false,plan.output.destinationKind()),"Manual file method only");
        check(CaptureRouter.prepare(method,capture,args,info.packageName,"1.74",apk.getPath()).status==CaptureRouter.Status.UNSUPPORTED,"Unknown version rejected");
        check(CaptureRouter.prepare(method,capture,args,"com.example.other",info.versionName,apk.getPath()).status==CaptureRouter.Status.UNSUPPORTED,"Other package rejected");
        File wrong=new File(context.getCacheDir(),"different-result.jpg");put(callback,"a",wrong);
        check(CaptureRouter.prepare(method,capture,args,info.packageName,info.versionName,apk.getPath()).status==CaptureRouter.Status.UNSUPPORTED,"Wrong destination rejected");put(callback,"a",destination);
        try{
            Bitmap image=Bitmap.createBitmap(40,30,Bitmap.Config.ARGB_8888);image.eraseColor(0xff33aabb);try(FileOutputStream out=new FileOutputStream(source)){Images.jpeg(image,out);}image.recycle();
            plan.callback.success(plan.output.write(context,Uri.fromFile(source)));
            check(success.get()==1,"Success delivered once");plan.callback.failure("Selection cancelled");check(failure.get()==1,"Cancellation delivered once");
        }finally{source.delete();destination.delete();}
        report.append("Actual GhostShift 1.73 DEX: capture discovery, package/version/output validation, selected JPEG file delivery, URI/mirror preservation and typed cancellation callback passed.\n");
    }
}

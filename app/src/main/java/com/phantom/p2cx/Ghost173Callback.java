package com.phantom.p2cx;

import android.net.Uri;
import java.io.File;
import java.lang.reflect.*;

/** GhostShift 1.73's verified R8 on-disk callback; only selected by its version gate. */
final class Ghost173Callback {
    static CaptureCallback create(Object callback,CaptureOutput output)throws Exception{
        Class<?> type=callback.getClass();ClassLoader loader=type.getClassLoader();
        if(!type.getName().equals("q6.x")||!output.destinationKind().equals("file"))throw new IllegalArgumentException("Wrong GhostShift contract");
        File file=(File)read(callback,"a",File.class);
        if(!file.equals(output.file()))throw new IllegalArgumentException("GhostShift output mismatch");
        Class<?> errorFunction=loader.loadClass("f7.c"),successFunction=loader.loadClass("f7.e"),errorClass=loader.loadClass("y.k0");
        if(!errorFunction.isInterface()||!successFunction.isInterface()||!Exception.class.isAssignableFrom(errorClass))throw new IllegalArgumentException("Wrong GhostShift callback types");
        Object failed=read(callback,"b",errorFunction),saved=read(callback,"c",successFunction),mirror=read(callback,"d",boolean.class);
        Method success=successFunction.getMethod("m0",Object.class,Object.class),failure=errorFunction.getMethod("t0",Object.class);
        if(success.getReturnType()!=Object.class||failure.getReturnType()!=Object.class)throw new IllegalArgumentException("Wrong GhostShift function signature");
        Constructor<?> constructor;
        try{constructor=errorClass.getDeclaredConstructor(String.class,Throwable.class);constructor.setAccessible(true);}catch(NoSuchMethodException removed){constructor=null;}
        Constructor<?> retained=constructor;
        // R8 can remove the constructor, as in earlier verified GhostShift builds.
        Class<?> unsafeType=retained==null?Class.forName("sun.misc.Unsafe"):null;
        Object unsafe;Method allocate;
        if(unsafeType!=null){Field singleton=unsafeType.getDeclaredField("theUnsafe");singleton.setAccessible(true);unsafe=singleton.get(null);allocate=unsafeType.getMethod("allocateInstance",Class.class);}else{unsafe=null;allocate=null;}
        Object allocator=unsafe;Method allocatorMethod=allocate;
        return new CaptureCallback(){
            @Override void success(Uri uri)throws Exception{
                if(!file.isFile()||file.length()==0)throw new java.io.IOException("Missing selected GhostShift image");
                success.invoke(saved,Uri.fromFile(file),mirror);
            }
            @Override void failure(String message)throws Exception{
                Object error=retained!=null?retained.newInstance(message,null):allocatorMethod.invoke(allocator,errorClass);
                file.delete();failure.invoke(failed,error);
            }
        };
    }
    private static Object read(Object receiver,String name,Class<?> expected)throws Exception{
        Field field=receiver.getClass().getDeclaredField(name);field.setAccessible(true);
        if(field.getType()!=expected)throw new IllegalArgumentException("Unexpected GhostShift field type");
        Object value=field.get(receiver);if(value==null)throw new IllegalArgumentException("Missing GhostShift callback value");return value;
    }
}

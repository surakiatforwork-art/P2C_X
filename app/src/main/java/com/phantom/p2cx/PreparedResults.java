package com.phantom.p2cx;

import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.IBinder;
import android.provider.MediaStore;
import org.json.*;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Explicit result builders for future/manual adapters. No JS injection, hook registration or routing. */
final class PreparedResults {
    private PreparedResults(){}
    static final class Once {
        private final AtomicBoolean completed=new AtomicBoolean();
        boolean complete(Executor executor,Runnable success,Runnable failure){
            if(!completed.compareAndSet(false,true))return false;
            AtomicBoolean started=new AtomicBoolean();
            try{executor.execute(()->{started.set(true);success.run();});}catch(RuntimeException rejected){if(started.get())throw rejected;failure.run();}return true;
        }
        boolean cancel(Executor executor,Runnable cancelled){return complete(executor,cancelled,cancelled);}
    }
    static void writeStream(PreparedFrame frame,OutputStream out,BooleanSupplier active)throws IOException{
        if(out==null)throw new IOException("Missing destination stream");
        byte[] bytes=frame.jpeg();
        for(int offset=0;offset<bytes.length;offset+=65536){if(!active.getAsBoolean())throw new IOException("Capture cancelled");out.write(bytes,offset,Math.min(65536,bytes.length-offset));}
        if(!active.getAsBoolean())throw new IOException("Capture cancelled");out.flush();
        // Caller owns the destination stream and its lifetime.
    }
    static Uri writeFile(PreparedFrame frame,File destination,BooleanSupplier active)throws IOException{
        File parent=destination.getAbsoluteFile().getParentFile();
        if(parent==null||(!parent.isDirectory()&&!parent.mkdirs()))throw new IOException("Missing output directory");
        File temporary=File.createTempFile("p2cx-prepared-",".jpg",parent);
        try{
            try(OutputStream out=new FileOutputStream(temporary)){writeStream(frame,out,active);}
            if(!active.getAsBoolean())throw new IOException("Capture cancelled");
            Files.move(temporary.toPath(),destination.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            return Uri.fromFile(destination);
        }finally{temporary.delete();}
    }
    static File cache(Context receivingContext,PreparedFrame frame)throws IOException{
        File file=File.createTempFile("p2cx-result-",".jpg",receivingContext.getCacheDir());
        try{writeFile(frame,file,()->true);return file;}catch(IOException|RuntimeException e){file.delete();throw e;}
    }
    static Uri writeCollection(PreparedFrame frame,ContentResolver resolver,Uri collection,ContentValues requested,BooleanSupplier active)throws IOException{
        if(!active.getAsBoolean())throw new IOException("Capture cancelled");
        ContentValues values=requested==null?new ContentValues():new ContentValues(requested);
        values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
        boolean mediaStore="media".equals(collection.getAuthority())&&android.os.Build.VERSION.SDK_INT>=29;
        if(mediaStore)values.put(MediaStore.Images.Media.IS_PENDING,1);
        Uri created=resolver.insert(collection,values);if(created==null)throw new IOException("Cannot insert output");
        try{
            try(OutputStream out=resolver.openOutputStream(created,"w")){writeStream(frame,out,active);}
            if(!active.getAsBoolean())throw new IOException("Capture cancelled");
            if(mediaStore){ContentValues publish=new ContentValues();publish.put(MediaStore.Images.Media.IS_PENDING,0);if(resolver.update(created,publish,null,null)<1)throw new IOException("Cannot publish image");}
            return created;
        }catch(IOException|RuntimeException e){try{resolver.delete(created,null,null);}catch(RuntimeException ignored){}throw e;}
    }
    static Intent cameraIntent(PreparedFrame frame,Context receiver,Uri output,BooleanSupplier active)throws IOException{
        if(!active.getAsBoolean())throw new IOException("Capture cancelled");Intent result=new Intent();
        if(output==null){Bitmap thumbnail=frame.thumbnail(256);result.putExtra("data",thumbnail);}
        else{try(OutputStream out=receiver.getContentResolver().openOutputStream(output,"wt")){writeStream(frame,out,active);}}
        return result;
    }
    static boolean webFileChooser(Uri readableUri,android.webkit.ValueCallback<Uri[]> callback,Executor executor,Runnable failure,Once once){
        if(callback==null)throw new IllegalArgumentException("Missing WebView chooser callback");
        if(readableUri!=null&&!"content".equals(readableUri.getScheme())&&!"file".equals(readableUri.getScheme()))throw new IllegalArgumentException("Expected a locally readable image URI");
        // The owning app must supply a readable URI/grant. null is the standard cancellation result.
        return once.complete(executor,()->callback.onReceiveValue(readableUri==null?null:new Uri[]{readableUri}),failure);
    }
    @SuppressWarnings("deprecation")
    static boolean legacyJpeg(PreparedFrame frame,android.hardware.Camera camera,android.hardware.Camera.PictureCallback callback,Executor executor,Runnable failure,Once once)throws IOException{
        if(callback==null)throw new IllegalArgumentException("Missing JPEG callback");byte[] bytes=frame.jpeg();
        return once.complete(executor,()->callback.onPictureTaken(bytes,camera),failure);
    }
    static JSONObject expo(PreparedFrame frame,File local,boolean includeBase64)throws Exception{
        JSONObject result=fileMetadata(frame,local).put("uri",Uri.fromFile(local).toString());
        if(includeBase64)result.put("base64",frame.base64());return result;
    }
    static JSONObject reactNativePicker(PreparedFrame frame,File local,boolean includeBase64)throws Exception{
        JSONObject asset=fileMetadata(frame,local).put("uri",Uri.fromFile(local).toString()).put("originalPath",local.getAbsolutePath()).put("fileName",local.getName()).put("fileSize",local.length()).put("type","image/jpeg");
        if(includeBase64)asset.put("base64",frame.base64());return new JSONObject().put("assets",new JSONArray().put(asset));
    }
    enum CapacitorResult { URI, BASE64, DATA_URL }
    static JSONObject capacitor(PreparedFrame frame,File local,CapacitorResult type,String convertedWebPath)throws Exception{
        JSONObject result=new JSONObject().put("format","jpeg").put("saved",false);
        switch(type){
            case BASE64:result.put("base64String",frame.base64());break;
            case DATA_URL:result.put("dataUrl",frame.dataUrl());break;
            case URI:
                requireFile(local);
                if(convertedWebPath==null||convertedWebPath.isBlank())throw new IllegalArgumentException("Supply the owning Capacitor runtime's converted webPath");
                result.put("path",Uri.fromFile(local).toString()).put("webPath",convertedWebPath);break;
        }return result;
    }
    enum CordovaResult { FILE_URI, DATA_URL }
    static String cordova(PreparedFrame frame,File local,CordovaResult type,int pluginMajor)throws IOException{
        if(pluginMajor<1)throw new IllegalArgumentException("Specify Cordova camera plugin version");
        if(type==CordovaResult.DATA_URL)return pluginMajor>=8?frame.dataUrl():frame.base64();
        requireFile(local);return pluginMajor>=8?Uri.fromFile(local).toString():local.getAbsolutePath();
    }
    static String flutterPath(File local)throws IOException{requireFile(local);return local.getAbsolutePath();}
    private static JSONObject fileMetadata(PreparedFrame frame,File local)throws Exception{
        requireFile(local);return new JSONObject().put("width",frame.width).put("height",frame.height);
    }
    private static void requireFile(File local)throws IOException{if(local==null||!local.isFile()||local.length()==0)throw new IOException("Receiving app's local image is missing");}
}

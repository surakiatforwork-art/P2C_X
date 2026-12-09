package com.phantom.p2cx;

import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/** Runtime-validated Expo JPEG result contract; no application source is inspected. */
final class ExpoPictureCallback extends CaptureCallback {
    final File file;
    private final Object view, promise;
    private final Method resolve, reject, saved;
    private final boolean fast, base64, exif;
    private final Integer id;

    ExpoPictureCallback(Object view, Object options, Object promise, File cache) throws Exception {
        this.view=view;this.promise=promise;
        Class<?> type=options.getClass();
        if ((Boolean)type.getMethod("getPictureRef").invoke(options)) throw new IllegalArgumentException("PictureRef is not a JPEG file result");
        Object format=type.getMethod("getImageType").invoke(options);
        if (format == null || !format.toString().toLowerCase(java.util.Locale.ROOT).contains("jpg") && !format.toString().toLowerCase(java.util.Locale.ROOT).contains("jpeg"))
            throw new IllegalArgumentException("Only JPEG picture results are supported");
        fast=(Boolean)type.getMethod("getFastMode").invoke(options);
        base64=(Boolean)type.getMethod("getBase64").invoke(options);
        exif=(Boolean)type.getMethod("getExif").invoke(options);
        id=(Integer)type.getMethod("getId").invoke(options);
        if(fast && id==null)throw new IllegalArgumentException("Fast result requires callback id");
        resolve=promise.getClass().getMethod("resolve",Object.class);
        reject=promise.getClass().getMethod("reject",String.class,String.class,Throwable.class);
        saved=view.getClass().getMethod("onPictureSaved",Bundle.class);
        resolve.setAccessible(true);reject.setAccessible(true);saved.setAccessible(true);
        file=File.createTempFile("p2cx-expo-", ".jpg", cache);
    }
    @Override void success(Uri uri) throws Exception {
        try { complete(uri); }
        catch(Exception error) { failure("Cannot return selected image"); throw error; }
    }
    private void complete(Uri uri) throws Exception {
        BitmapFactory.Options size=new BitmapFactory.Options();size.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(file.getAbsolutePath(),size);
        if(size.outWidth<=0||size.outHeight<=0)throw new IllegalArgumentException("Invalid selected JPEG");
        Map<String,Object> data=new HashMap<>();
        data.put("uri",uri.toString());data.put("width",size.outWidth);data.put("height",size.outHeight);
        if(base64){if(file.length()>8*1024*1024)throw new IllegalArgumentException("Base64 result exceeds limit");data.put("base64",Base64.encodeToString(Files.readAllBytes(file.toPath()),Base64.NO_WRAP));}
        if(exif)data.put("exif",new HashMap<String,Object>());
        if(fast){
            Bundle image=new Bundle();image.putString("uri",uri.toString());image.putInt("width",size.outWidth);image.putInt("height",size.outHeight);
            if(base64)image.putString("base64",(String)data.get("base64"));
            if(exif)image.putBundle("exif",new Bundle());
            Bundle event=new Bundle();event.putInt("id",id);event.putBundle("data",image);
            resolve.invoke(promise,new Object[]{null});saved.invoke(view,event);
        }else resolve.invoke(promise,data);
        Hooks.log("P2C_X Expo JPEG result delivered; fast="+fast);
    }
    @Override void failure(String message) throws Exception {
        file.delete();reject.invoke(promise,"E_P2CX_CANCELLED",message,null);
    }
    static final class Output { final File file; Output(File file){this.file=file;} }
}

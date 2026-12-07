package com.phantom.p2cx;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.os.IBinder;
import android.util.Base64;
import java.io.*;

/** Standby still-image source. Explicit use only; never installs hooks or chooses a route. */
final class PreparedFrame implements AutoCloseable {
    static final int MAX_ENCODED=64*1024*1024, MAX_PIXELS=24_000_000;
    private byte[] jpeg;
    final int width,height;
    enum Encoding { JPEG, PNG, WEBP }
    private PreparedFrame(byte[] bytes) throws IOException {
        if(bytes==null||bytes.length<3||bytes.length>MAX_ENCODED||(bytes[0]&255)!=255||(bytes[1]&255)!=216)throw new IOException("Expected JPEG");
        BitmapFactory.Options info=new BitmapFactory.Options();info.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,info);
        if(info.outWidth<=0||info.outHeight<=0||info.outWidth>8192||info.outHeight>8192||(long)info.outWidth*info.outHeight>MAX_PIXELS)throw new IOException("Unsupported image dimensions");
        width=info.outWidth;height=info.outHeight;jpeg=bytes;
    }
    static PreparedFrame jpeg(byte[] bytes)throws IOException{if(bytes==null||bytes.length>MAX_ENCODED)throw new IOException("Invalid JPEG size");return new PreparedFrame(bytes.clone());}
    static PreparedFrame read(Context context,Uri uri,IBinder transfer)throws IOException{
        try(InputStream input=ImageTransfer.open(context,uri,transfer);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(input==null)throw new IOException("Selected image unavailable");
            byte[] buffer=new byte[65536];int count;
            while((count=input.read(buffer))!=-1){if(out.size()+count>MAX_ENCODED)throw new IOException("Image exceeds memory limit");out.write(buffer,0,count);}
            return new PreparedFrame(out.toByteArray());
        }
    }
    synchronized byte[] jpeg()throws IOException{ensureOpen();return jpeg.clone();}
    synchronized Bitmap bitmap()throws IOException{
        ensureOpen();BitmapFactory.Options options=new BitmapFactory.Options();options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap result=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,options);
        if(result==null)throw new IOException("Cannot decode JPEG");return result;
    }
    byte[] encode(Encoding format,int quality)throws IOException{
        if(format==null||quality<0||quality>100)throw new IllegalArgumentException("Invalid encoding options");
        Bitmap bitmap=bitmap();
        try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
            Bitmap.CompressFormat target=format==Encoding.PNG?Bitmap.CompressFormat.PNG:format==Encoding.WEBP?Bitmap.CompressFormat.WEBP:Bitmap.CompressFormat.JPEG;
            if(!bitmap.compress(target,quality,out))throw new IOException("Encoding failed");
            if(out.size()>MAX_ENCODED)throw new IOException("Encoded image exceeds limit");return out.toByteArray();
        }finally{bitmap.recycle();}
    }
    synchronized String base64()throws IOException{ensureOpen();if(jpeg.length>8*1024*1024)throw new IOException("Base64 result exceeds 8 MiB input limit; use a file result");return Base64.encodeToString(jpeg,Base64.NO_WRAP);}
    String dataUrl()throws IOException{return "data:image/jpeg;base64,"+base64();}
    Bitmap thumbnail(int maxEdge)throws IOException{
        if(maxEdge<1||maxEdge>256)throw new IllegalArgumentException("Intent thumbnail must be at most 256 pixels");
        Bitmap bitmap=bitmap();double scale=Math.min(1d,maxEdge/(double)Math.max(width,height));
        Bitmap resized=Bitmap.createScaledBitmap(bitmap,Math.max(1,(int)(width*scale)),Math.max(1,(int)(height*scale)),true);
        if(resized!=bitmap)bitmap.recycle();return resized;
    }
    private void ensureOpen()throws IOException{if(jpeg==null)throw new IOException("Selected frame closed");}
    @Override public synchronized void close(){jpeg=null;}
}

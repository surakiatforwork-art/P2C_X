package com.phantom.p2cx;

import android.graphics.ImageFormat;
import android.graphics.PixelFormat;
import android.media.Image;
import android.media.ImageWriter;
import android.os.Looper;
import java.io.IOException;
import java.nio.ByteBuffer;

/** Standby Camera2/ImageReader buffer producer, not a CameraCaptureSession replacement. */
final class PreparedImageWriter {
    private PreparedImageWriter(){}
    static void queue(ImageWriter writer,PreparedFrame selected,int format)throws IOException{
        if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException("ImageWriter dequeue may block; use a dedicated worker");
        if(format!=ImageFormat.YUV_420_888&&format!=PixelFormat.RGBA_8888)throw new IOException("Only writable YUV420/RGBA still buffers are supported");
        FramePixels pixels=FramePixels.from(selected,format);Image image=null;
        try{
            image=writer.dequeueInputImage();
            if(image.getFormat()!=format||image.getWidth()!=pixels.width||image.getHeight()!=pixels.height)throw new IOException("ImageWriter size/format does not match prepared frame");
            Image.Plane[] planes=image.getPlanes();if(planes.length!=pixels.planes.length)throw new IOException("Unsupported native plane layout");
            // Validate every destination before writing any plane. Padding/stride are device-specific.
            for(int i=0;i<planes.length;i++)validate(planes[i].getBuffer(),planes[i].getRowStride(),planes[i].getPixelStride(),pixels.planes[i]);
            for(int i=0;i<planes.length;i++)writePlane(planes[i].getBuffer(),planes[i].getRowStride(),planes[i].getPixelStride(),pixels.planes[i]);
            image.setTimestamp(android.os.SystemClock.elapsedRealtimeNanos());
            writer.queueInputImage(image);image=null; // Ownership transferred to writer/consumer.
        }catch(IllegalArgumentException|IllegalStateException e){throw new IOException("Native ImageWriter buffer unavailable",e);}
        finally{if(image!=null)image.close();}
    }
    private static void validate(ByteBuffer destination,int rowStride,int pixelStride,FramePixels.Plane source)throws IOException{
        int sample=source.pixelStride==4?4:1;
        long rowBytes=(long)(source.width-1)*pixelStride+sample;
        long bytes=(long)(source.height-1)*rowStride+rowBytes;
        if(destination.isReadOnly()||pixelStride<sample||rowStride<rowBytes||bytes>destination.remaining())throw new IOException("Destination plane is too small or has invalid stride");
    }
    static void writePlane(ByteBuffer destination,int rowStride,int pixelStride,FramePixels.Plane source)throws IOException{
        validate(destination,rowStride,pixelStride,source);ByteBuffer target=destination.duplicate();int start=target.position(),sample=source.pixelStride==4?4:1;
        for(int y=0;y<source.height;y++)for(int x=0;x<source.width;x++)for(int c=0;c<sample;c++)target.put(start+y*rowStride+x*pixelStride+c,source.bytes[y*source.rowStride+x*source.pixelStride+c]);
    }
}

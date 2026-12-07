package com.phantom.p2cx;

import android.graphics.*;
import java.lang.reflect.*;
import java.util.concurrent.atomic.AtomicReference;

/** Explicit CameraX still ImageProxy builder. getImage() is null: no hardware Image is invented. */
final class PreparedImageProxy implements AutoCloseable {
    final Object proxy;
    private final AtomicReference<FramePixels> pixels;
    private final AtomicReference<byte[]> jpeg;
    private Rect crop;
    PreparedImageProxy(Class<?> imageInterface,PreparedFrame source,int format)throws Exception{
        FramePixels frame=FramePixels.from(source,format);pixels=new AtomicReference<>(frame);jpeg=new AtomicReference<>(source.jpeg());crop=new Rect(0,0,frame.width,frame.height);
        int width=frame.width,height=frame.height;
        ClassLoader loader=imageInterface.getClassLoader();Class<?> planeType=imageInterface.getMethod("getPlanes").getReturnType().getComponentType(),infoType=imageInterface.getMethod("getImageInfo").getReturnType();
        if(!imageInterface.isInterface()||!planeType.isInterface()||!infoType.isInterface())throw new IllegalArgumentException("Expected CameraX image interfaces");
        Object planes=Array.newInstance(planeType,frame.planes.length);
        for(int i=0;i<frame.planes.length;i++){
            int index=i;
            Array.set(planes,i,Proxy.newProxyInstance(loader,new Class<?>[]{planeType},(object,method,args)->{
                FramePixels.Plane plane=data().planes[index];
                switch(method.getName()){
                    case "getBuffer":return plane.buffer();case "getRowStride":return plane.rowStride;case "getPixelStride":return plane.pixelStride;default:return objectMethod(object,method,args);
                }
            }));
        }
        long timestamp=android.os.SystemClock.elapsedRealtimeNanos();
        Object info=Proxy.newProxyInstance(loader,new Class<?>[]{infoType},(object,method,args)->{
            switch(method.getName()){
                case "getRotationDegrees":return 0;case "getTimestamp":return timestamp;case "getSensorToBufferTransformMatrix":return new Matrix();
                case "getTagBundle":return method.getReturnType().getMethod("emptyBundle").invoke(null);
                case "populateExifData":return null;default:return objectMethod(object,method,args);
            }
        });
        proxy=Proxy.newProxyInstance(loader,new Class<?>[]{imageInterface},(object,method,args)->{
            switch(method.getName()){
                case "close":close();return null;
                case "getWidth":return width;case "getHeight":return height;case "getFormat":return format;
                case "getPlanes":data();return planes;
                case "getImageInfo":data();return info;
                case "getImage":return null;
                case "getCropRect":data();return new Rect(crop);
                case "setCropRect":
                    data();Rect selected=args[0]==null?new Rect(0,0,width,height):new Rect((Rect)args[0]);
                    if(selected.isEmpty()||!new Rect(0,0,width,height).contains(selected))throw new IllegalArgumentException("Crop outside frame");crop=selected;return null;
                case "toBitmap":data();byte[] encoded=jpeg.get();return BitmapFactory.decodeByteArray(encoded,0,encoded.length);
                default:return objectMethod(object,method,args);
            }
        });
    }
    private FramePixels data(){FramePixels value=pixels.get();if(value==null)throw new IllegalStateException("ImageProxy closed");return value;}
    @Override public void close(){pixels.set(null);jpeg.set(null);}
    private static Object objectMethod(Object object,Method method,Object[] args){switch(method.getName()){case "toString":return "P2C_X prepared still image";case "hashCode":return System.identityHashCode(object);case "equals":return args!=null&&args.length==1&&object==args[0];default:throw new UnsupportedOperationException("Unverified ImageProxy member: "+method.getName());}}
}

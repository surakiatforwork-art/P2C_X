package com.phantom.p2cx;

import android.graphics.*;
import java.nio.ByteBuffer;
import java.io.IOException;

/** SDR pixel layouts for an explicitly selected still image; never sensor RAW. */
final class FramePixels {
    static final class Plane {
        final byte[] bytes;final int rowStride,pixelStride,width,height;
        Plane(byte[] bytes,int rowStride,int pixelStride,int width,int height){this.bytes=bytes;this.rowStride=rowStride;this.pixelStride=pixelStride;this.width=width;this.height=height;}
        ByteBuffer buffer(){return ByteBuffer.wrap(bytes).asReadOnlyBuffer();}
    }
    final int format,width,height;final Plane[] planes;
    private FramePixels(int format,int width,int height,Plane... planes){this.format=format;this.width=width;this.height=height;this.planes=planes;}
    static FramePixels from(PreparedFrame frame,int format)throws IOException{
        if(format==ImageFormat.JPEG)return new FramePixels(format,frame.width,frame.height,new Plane(frame.jpeg(),frame.width,1,frame.width,frame.height));
        if(format!=ImageFormat.YUV_420_888&&format!=PixelFormat.RGBA_8888)throw new IOException("Unsupported pixel format; RAW, PRIVATE and HDR require native contracts");
        Bitmap bitmap=frame.bitmap();
        try{return fromBitmap(bitmap,format);}finally{bitmap.recycle();}
    }
    static FramePixels fromBitmap(Bitmap bitmap,int format)throws IOException{
        int w=bitmap.getWidth(),h=bitmap.getHeight();
        if((long)w*h>PreparedFrame.MAX_PIXELS)throw new IOException("Pixel limit exceeded");
        int[] pixels=new int[w*h];bitmap.getPixels(pixels,0,w,0,0,w,h);
        if(format==PixelFormat.RGBA_8888){
            byte[] rgba=new byte[w*h*4];
            for(int i=0;i<pixels.length;i++){int color=pixels[i];rgba[4*i]=(byte)Color.red(color);rgba[4*i+1]=(byte)Color.green(color);rgba[4*i+2]=(byte)Color.blue(color);rgba[4*i+3]=(byte)Color.alpha(color);}
            return new FramePixels(format,w,h,new Plane(rgba,w*4,4,w,h));
        }
        if(format!=ImageFormat.YUV_420_888)throw new IOException("Unsupported pixel format");
        int cw=(w+1)/2,ch=(h+1)/2;byte[] y=new byte[w*h],u=new byte[cw*ch],v=new byte[cw*ch];
        // BT.601 limited-range SDR. Chroma is averaged over each actual 2x2 block.
        for(int row=0;row<h;row++)for(int col=0;col<w;col++){
            int c=pixels[row*w+col],r=Color.red(c),g=Color.green(c),b=Color.blue(c);
            y[row*w+col]=(byte)clamp(((66*r+129*g+25*b+128)>>8)+16);
        }
        for(int row=0;row<h;row+=2)for(int col=0;col<w;col+=2){
            int rr=0,gg=0,bb=0,n=0;
            for(int dy=0;dy<2&&row+dy<h;dy++)for(int dx=0;dx<2&&col+dx<w;dx++){int c=pixels[(row+dy)*w+col+dx];rr+=Color.red(c);gg+=Color.green(c);bb+=Color.blue(c);n++;}
            rr=(rr+n/2)/n;gg=(gg+n/2)/n;bb=(bb+n/2)/n;int i=(row/2)*cw+col/2;
            u[i]=(byte)clamp(((-38*rr-74*gg+112*bb+128)>>8)+128);v[i]=(byte)clamp(((112*rr-94*gg-18*bb+128)>>8)+128);
        }
        return new FramePixels(format,w,h,new Plane(y,w,1,w,h),new Plane(u,cw,1,cw,ch),new Plane(v,cw,1,cw,ch));
    }
    byte[] i420(){requireYuv();byte[] out=new byte[planes[0].bytes.length+2*planes[1].bytes.length];int offset=0;for(Plane plane:planes){System.arraycopy(plane.bytes,0,out,offset,plane.bytes.length);offset+=plane.bytes.length;}return out;}
    byte[] nv21(){
        requireYuv();if((width&1)!=0||(height&1)!=0)throw new IllegalArgumentException("NV21 requires even dimensions");
        byte[] out=new byte[width*height*3/2];System.arraycopy(planes[0].bytes,0,out,0,width*height);
        for(int i=0;i<planes[1].bytes.length;i++){out[width*height+2*i]=planes[2].bytes[i];out[width*height+2*i+1]=planes[1].bytes[i];}return out;
    }
    private void requireYuv(){if(format!=ImageFormat.YUV_420_888)throw new IllegalStateException("Expected YUV420");}
    private static int clamp(int value){return Math.max(0,Math.min(255,value));}
}

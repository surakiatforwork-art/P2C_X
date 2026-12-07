package com.phantom.p2cx;

import android.content.*;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Isolated prepared-adapter contracts, never installs hooks or calls a target's camera. */
final class PreparedCaptureChecks {
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    static void run(Context context,StringBuilder report)throws Exception{
        Bitmap original=Bitmap.createBitmap(40,30,Bitmap.Config.ARGB_8888);original.eraseColor(Color.RED);
        ByteArrayOutputStream encoded=new ByteArrayOutputStream();Images.jpeg(original,encoded);original.recycle();
        byte[] jpeg=encoded.toByteArray();
        try(PreparedFrame frame=PreparedFrame.jpeg(jpeg)){
            File transportFile=new File(context.getCacheDir(),UUID.randomUUID()+".jpg");
            try{
                Files.write(transportFile.toPath(),jpeg);Uri uri=Uri.parse("content://"+ModuleIdentity.IMAGE_AUTHORITY+"/"+transportFile.getName());
                Context noProvider=new ContextWrapper(context){@Override public ContentResolver getContentResolver(){throw new AssertionError("Prepared source must use its supplied transfer");}};
                try(PreparedFrame transported=PreparedFrame.read(noProvider,uri,ImageTransfer.token(context,uri,android.os.Process.myUid()))){check(Arrays.equals(jpeg,transported.jpeg()),"Prepared source uses caller-bound transport");}
            }finally{transportFile.delete();}
            check(frame.width==40&&frame.height==30,"Frame dimensions");
            byte[] copy=frame.jpeg();copy[0]=0;check((frame.jpeg()[0]&255)==255,"Encoded frame immutable");
            check(Arrays.equals(jpeg,android.util.Base64.decode(frame.base64(),android.util.Base64.DEFAULT)),"Base64 exact bytes");
            check(frame.dataUrl().startsWith("data:image/jpeg;base64,"),"Data URL prefix");
            byte[] large=Arrays.copyOf(jpeg,9*1024*1024);try(PreparedFrame oversized=PreparedFrame.jpeg(large)){boolean rejected=false;try{oversized.base64();}catch(IOException expected){rejected=true;}check(rejected,"Oversized Base64 fails without truncation");}
            for(PreparedFrame.Encoding format:PreparedFrame.Encoding.values()){
                byte[] bytes=frame.encode(format,90);Bitmap decoded=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                check(decoded!=null&&decoded.getWidth()==40&&decoded.getHeight()==30,"Encoding round trip "+format);decoded.recycle();
            }
            Bitmap thumbnail=frame.thumbnail(16);check(thumbnail.getWidth()==16&&thumbnail.getHeight()==12,"Intent thumbnail bounded");thumbnail.recycle();
            outputContracts(context,frame,jpeg);
            callbackContracts(frame);
            pixels(frame);
            imageProxy(context,frame);
            if(Build.VERSION.SDK_INT>=29)collectionContracts(context,frame,jpeg);
            nativeImageReader(frame,ImageFormat.YUV_420_888);
            nativeImageReader(frame,PixelFormat.RGBA_8888);
        }
        PreparedFrame closed=PreparedFrame.jpeg(jpeg);closed.close();boolean denied=false;try{closed.jpeg();}catch(IOException expected){denied=true;}check(denied,"Closed source rejects reads");
        denied=false;try{PreparedFrame.jpeg(new byte[]{1,2,3});}catch(IOException expected){denied=true;}check(denied,"Invalid input rejected");
        HashSet<String> ids=new HashSet<>();for(CaptureMethods.Method method:CaptureMethods.inventory())check(ids.add(method.id),"Unique method id");
        report.append("Prepared still adapters: JPEG/PNG/WebP, bitmap/base64/data URL, file/stream/Intent, framework result schemas, one-shot legacy callback, YUV/NV21/I420/RGBA, actual ImageProxy and native YUV/RGBA ImageWriter→ImageReader passed. No new runtime hook enabled.\n");
    }
    private static void outputContracts(Context context,PreparedFrame frame,byte[] jpeg)throws Exception{
        File local=PreparedResults.cache(context,frame);
        try{
            check(Arrays.equals(jpeg,Files.readAllBytes(local.toPath())),"Atomic file exact bytes");
            boolean denied=false;try{PreparedResults.writeFile(frame,local,()->false);}catch(IOException expected){denied=true;}
            check(denied&&Arrays.equals(jpeg,Files.readAllBytes(local.toPath())),"Cancelled file preserves previous content");
            class OwnedStream extends ByteArrayOutputStream{boolean closed;@Override public void close(){closed=true;}}
            OwnedStream stream=new OwnedStream();PreparedResults.writeStream(frame,stream,()->true);check(!stream.closed&&Arrays.equals(jpeg,stream.toByteArray()),"Destination stream remains caller-owned");
            File uriOutput=new File(context.getCacheDir(),"prepared-intent-output.jpg");
            try{PreparedResults.cameraIntent(frame,context,Uri.fromFile(uriOutput),()->true);check(Arrays.equals(jpeg,Files.readAllBytes(uriOutput.toPath())),"Intent EXTRA_OUTPUT bytes");}finally{uriOutput.delete();}
            Intent result=PreparedResults.cameraIntent(frame,context,null,()->true);Bitmap bitmap=result.getParcelableExtra("data");check(bitmap!=null&&bitmap.getWidth()==40,"Intent thumbnail result");bitmap.recycle();
            var expo=PreparedResults.expo(frame,local,true);check(expo.getInt("width")==40&&expo.getString("uri").startsWith("file:"),"Expo result schema");
            var rn=PreparedResults.reactNativePicker(frame,local,true).getJSONArray("assets").getJSONObject(0);check(rn.getLong("fileSize")==jpeg.length&&rn.getString("type").equals("image/jpeg"),"RN picker result schema");
            String webPath="https://localhost/_capacitor_file_/prepared.jpg";
            var cap=PreparedResults.capacitor(frame,local,PreparedResults.CapacitorResult.URI,webPath);check(cap.getString("webPath").equals(webPath)&&!cap.getBoolean("saved"),"Capacitor URI result uses supplied owning bridge URL");
            check(PreparedResults.capacitor(frame,null,PreparedResults.CapacitorResult.DATA_URL,null).getString("dataUrl").equals(frame.dataUrl()),"Capacitor data URL result");
            check(PreparedResults.capacitor(frame,null,PreparedResults.CapacitorResult.BASE64,null).getString("base64String").equals(frame.base64()),"Capacitor base64 result");
            check(PreparedResults.cordova(frame,local,PreparedResults.CordovaResult.FILE_URI,7).equals(local.getAbsolutePath()),"Cordova legacy raw path");
            check(PreparedResults.cordova(frame,local,PreparedResults.CordovaResult.FILE_URI,8).startsWith("file:"),"Cordova v8 URI");
            check(PreparedResults.cordova(frame,null,PreparedResults.CordovaResult.DATA_URL,7).equals(frame.base64()),"Cordova legacy base64");
            check(PreparedResults.cordova(frame,null,PreparedResults.CordovaResult.DATA_URL,8).equals(frame.dataUrl()),"Cordova v8 data URL");
            check(PreparedResults.flutterPath(local).equals(local.getAbsolutePath()),"Flutter native path");
        }finally{local.delete();}
    }
    @SuppressWarnings("deprecation")
    private static void callbackContracts(PreparedFrame frame)throws Exception{
        AtomicInteger success=new AtomicInteger(),failure=new AtomicInteger();PreparedResults.Once once=new PreparedResults.Once();
        android.hardware.Camera.PictureCallback callback=(bytes,camera)->{check(bytes.length>0,"Legacy callback JPEG");success.incrementAndGet();};
        check(PreparedResults.legacyJpeg(frame,null,callback,Runnable::run,failure::incrementAndGet,once),"First callback accepted");
        check(!PreparedResults.legacyJpeg(frame,null,callback,Runnable::run,failure::incrementAndGet,once)&&success.get()==1,"Duplicate callback suppressed");
        new PreparedResults.Once().complete(command->{throw new java.util.concurrent.RejectedExecutionException();},success::incrementAndGet,failure::incrementAndGet);check(failure.get()==1,"Executor rejection invokes one failure");
        try{new PreparedResults.Once().complete(Runnable::run,()->{throw new IllegalStateException("consumer failure");},failure::incrementAndGet);}catch(IllegalStateException expected){}
        check(failure.get()==1,"Consumer failure is not a second completion");
        PreparedResults.Once cancelled=new PreparedResults.Once();cancelled.cancel(Runnable::run,failure::incrementAndGet);check(!cancelled.complete(Runnable::run,success::incrementAndGet,failure::incrementAndGet),"Cancelled request cannot succeed");
        AtomicInteger received=new AtomicInteger();Uri local=Uri.parse("content://prepared-test/image.jpg");
        PreparedResults.webFileChooser(local,uris->{check(uris.length==1&&uris[0].equals(local),"WebView URI result");received.incrementAndGet();},Runnable::run,failure::incrementAndGet,new PreparedResults.Once());
        PreparedResults.webFileChooser(null,uris->{check(uris==null,"WebView cancellation result");received.incrementAndGet();},Runnable::run,failure::incrementAndGet,new PreparedResults.Once());check(received.get()==2,"WebView success and cancellation callbacks");
    }
    private static void pixels(PreparedFrame frame)throws Exception{
        FramePixels yuv=FramePixels.from(frame,ImageFormat.YUV_420_888);check(yuv.planes.length==3&&yuv.i420().length==40*30*3/2,"YUV420/I420 layout");
        byte[] nv=yuv.nv21();check(nv[1200]==yuv.planes[2].bytes[0]&&nv[1201]==yuv.planes[1].bytes[0],"NV21 VU order");
        int yy=yuv.planes[0].bytes[0]&255,uu=yuv.planes[1].bytes[0]&255,vv=yuv.planes[2].bytes[0]&255;
        check(Math.abs(yy-82)<=2&&Math.abs(uu-90)<=2&&Math.abs(vv-240)<=2,"BT601 red pixel values");
        FramePixels rgba=FramePixels.from(frame,PixelFormat.RGBA_8888);check(rgba.planes[0].rowStride==160&&(rgba.planes[0].bytes[0]&255)>245&&(rgba.planes[0].bytes[3]&255)==255,"RGBA byte order");
        ByteBuffer padded=ByteBuffer.allocate(90);padded.position(3);FramePixels.Plane source=new FramePixels.Plane(new byte[]{1,2,3,4},2,1,2,2);PreparedImageWriter.writePlane(padded,8,2,source);
        check(padded.position()==3&&padded.get(3)==1&&padded.get(5)==2&&padded.get(11)==3&&padded.get(13)==4,"Padded/interleaved plane and buffer position");
        boolean rejected=false;try{PreparedImageWriter.writePlane(ByteBuffer.allocate(2),2,1,source);}catch(IOException expected){rejected=true;}check(rejected,"Too-small native plane rejected");
        Bitmap odd=Bitmap.createBitmap(3,3,Bitmap.Config.ARGB_8888);odd.eraseColor(Color.BLUE);FramePixels oddYuv=FramePixels.fromBitmap(odd,ImageFormat.YUV_420_888);odd.recycle();check(oddYuv.planes[1].bytes.length==4,"Odd YUV chroma dimensions");
        rejected=false;try{oddYuv.nv21();}catch(IllegalArgumentException expected){rejected=true;}check(rejected,"Odd NV21 rejected");
        rejected=false;try{FramePixels.from(frame,ImageFormat.RAW_SENSOR);}catch(IOException expected){rejected=true;}check(rejected,"No fabricated sensor RAW");
    }
    private static void imageProxy(Context context,PreparedFrame frame)throws Exception{
        File apk=new File(context.getFilesDir(),"salemate-base.apk");check(apk.isFile(),"Actual CameraX fixture present");
        ClassLoader loader=new dalvik.system.DexClassLoader(apk.getPath(),context.getCodeCacheDir().getPath(),null,context.getClassLoader());
        Class<?> image=loader.loadClass("androidx.camera.core.ImageProxy"),plane=loader.loadClass("androidx.camera.core.ImageProxy$PlaneProxy");
        for(int format:new int[]{ImageFormat.JPEG,ImageFormat.YUV_420_888,PixelFormat.RGBA_8888}){
            PreparedImageProxy selected=new PreparedImageProxy(image,frame,format);Object proxy=selected.proxy;
            check((Integer)image.getMethod("getWidth").invoke(proxy)==40,"Proxy width");Object array=image.getMethod("getPlanes").invoke(proxy);check(Array.getLength(array)==(format==ImageFormat.YUV_420_888?3:1),"Proxy plane count");
            check(image.getMethod("getImage").invoke(proxy)==null,"No invented hardware Image");
            ByteBuffer data=(ByteBuffer)plane.getMethod("getBuffer").invoke(Array.get(array,0));check(data.isReadOnly()&&data.remaining()>0,"Proxy read-only planes");
            selected.close();boolean rejected=false;try{image.getMethod("getPlanes").invoke(proxy);}catch(InvocationTargetException expected){rejected=true;}check(rejected,"Closed proxy rejects plane reads");
        }
    }
    private static void nativeImageReader(PreparedFrame frame,int format)throws Exception{
        try(ImageReader reader=ImageReader.newInstance(frame.width,frame.height,format,2);ImageWriter writer=ImageWriter.newInstance(reader.getSurface(),2)){
            java.util.concurrent.CountDownLatch available=new java.util.concurrent.CountDownLatch(1);
            reader.setOnImageAvailableListener(imageReader->available.countDown(),new Handler(Looper.getMainLooper()));
            PreparedImageWriter.queue(writer,frame,format);Image received=null;
            check(available.await(3,java.util.concurrent.TimeUnit.SECONDS),"Real ImageReader availability callback");
            long deadline=SystemClock.elapsedRealtime()+3000;
            while(received==null&&SystemClock.elapsedRealtime()<deadline){received=reader.acquireNextImage();if(received==null)Thread.sleep(10);}
            check(received!=null,"Real ImageReader receives prepared frame format "+format);
            try{check(received.getWidth()==40&&received.getHeight()==30&&received.getTimestamp()>0,"Native frame metadata");
                FramePixels expected=FramePixels.from(frame,format);Image.Plane[] actual=received.getPlanes();
                for(int i=0;i<actual.length;i++){ByteBuffer bytes=actual[i].getBuffer();FramePixels.Plane p=expected.planes[i];int start=bytes.position(),sample=p.pixelStride==4?4:1;for(int y=0;y<p.height;y++)for(int x=0;x<p.width;x++)for(int c=0;c<sample;c++)check(bytes.get(start+y*actual[i].getRowStride()+x*actual[i].getPixelStride()+c)==p.bytes[y*p.rowStride+x*p.pixelStride+c],"Real native plane pixel");}
            }finally{if(received!=null)received.close();}
        }
    }
    private static void collectionContracts(Context context,PreparedFrame frame,byte[] jpeg)throws Exception{
        class Sink extends ContentProvider{
            final File file=new File(context.getCacheDir(),"prepared-collection.jpg");ContentValues inserted;boolean published,deleted;
            @Override public boolean onCreate(){return true;}
            @Override public Uri insert(Uri uri,ContentValues values){inserted=new ContentValues(values);return Uri.parse("content://media/prepared/1");}
            @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_CREATE|ParcelFileDescriptor.MODE_TRUNCATE|ParcelFileDescriptor.MODE_WRITE_ONLY);}
            @Override public int update(Uri uri,ContentValues values,String where,String[] args){published=values.getAsInteger("is_pending")==0;return 1;}
            @Override public int delete(Uri uri,String where,String[] args){deleted=true;file.delete();return 1;}
            @Override public android.database.Cursor query(Uri uri,String[] projection,String where,String[] args,String order){return null;}
            @Override public String getType(Uri uri){return "image/jpeg";}
        }
        Sink sink=new Sink();android.content.pm.ProviderInfo info=new android.content.pm.ProviderInfo();info.authority="media";sink.attachInfo(context,info);ContentResolver resolver=ContentResolver.wrap(sink);
        try{
            PreparedResults.writeCollection(frame,resolver,Uri.parse("content://media/prepared"),null,()->true);
            check(sink.inserted.getAsInteger("is_pending")==1&&sink.published&&Arrays.equals(jpeg,Files.readAllBytes(sink.file.toPath())),"MediaStore pending/write/publish");
            AtomicInteger checks=new AtomicInteger();boolean rejected=false;try{PreparedResults.writeCollection(frame,resolver,Uri.parse("content://media/prepared"),null,()->checks.incrementAndGet()<2);}catch(IOException expected){rejected=true;}
            check(rejected&&sink.deleted&&!sink.file.exists(),"Failed collection write rolls back inserted row");
        }finally{sink.file.delete();}
    }
}

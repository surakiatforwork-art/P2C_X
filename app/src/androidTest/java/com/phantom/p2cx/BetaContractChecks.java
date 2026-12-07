package com.phantom.p2cx;

import android.content.*;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executor;

final class BetaContractChecks {
    static class Result {public Result(Uri uri){}}
    static class Error extends Exception {public Error(int code,String message,Throwable cause){super(message,cause);}}
    public static class Callback {public void saved(Result result){}public void failed(Error error){}}
    public static class Ambiguous extends Callback {public void alsoSaved(Result result){}}
    public static class Options {File file;OutputStream stream;Options(File f,OutputStream s){file=f;stream=s;}}
    public static class Capture {public void takePicture(Options options,Executor executor,Callback callback){}public void unrelated(){}}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void run(Context context,StringBuilder report)throws Exception{
        check(BuildConfig.CAPTURE_CONTRACTS,"Capture contracts enabled");
        check(ModuleIdentity.APP_ID.equals(BuildConfig.BETA_CHANNEL?"com.phantom.p2cx.beta":"com.phantom.p2cx"),"Channel package identity");
        Intent picker=ActivityResults.picker();check(picker.getComponent().getPackageName().equals(ModuleIdentity.APP_ID),"Beta picker package");
        check(context.getPackageManager().resolveContentProvider(ModuleIdentity.IMAGE_AUTHORITY,0).packageName.equals(ModuleIdentity.APP_ID),"Beta provider authority");
        check(ModuleIdentity.IMAGE_AUTHORITY.equals(ModuleIdentity.APP_ID+".images"),"Provider stays in the selected package namespace");
        Method method=Capture.class.getMethod("takePicture",Options.class,Executor.class,Callback.class);Capture capture=new Capture();Executor direct=Runnable::run;
        Options file=new Options(new File(context.getCacheDir(),"beta-router.jpg"),null);
        var plan=CaptureRouter.prepare(context,method,capture,new Object[]{file,direct,new Callback()});check(plan.status==CaptureRouter.Status.READY&&plan.id.equals("camerax-file"),"File route selected");
        CaptureRouter.succeeded(plan);var cached=CaptureRouter.prepare(context,method,capture,new Object[]{file,direct,new Callback()});check(cached.reason.contains("revalidated"),"Success hint is revalidated");
        var stream=CaptureRouter.prepare(context,method,capture,new Object[]{new Options(null,new ByteArrayOutputStream()),direct,new Callback()});check(stream.id.equals("camerax-stream"),"Stream route follows actual request in same app");
        var ambiguous=CaptureRouter.prepare(context,method,capture,new Object[]{file,direct,new Ambiguous()});check(ambiguous.status==CaptureRouter.Status.AMBIGUOUS,"Ambiguous callbacks rejected");
        var destinations=CaptureRouter.prepare(context,method,capture,new Object[]{new Options(file.file,new ByteArrayOutputStream()),direct,new Callback()});check(destinations.status==CaptureRouter.Status.UNSUPPORTED,"Ambiguous destinations rejected");
        check(CaptureRouter.prepare(context,method,capture,new Object[]{file,null,new Callback()}).status==CaptureRouter.Status.UNSUPPORTED,"Missing executor rejected");
        check(CaptureRouter.prepare(context,Capture.class.getMethod("unrelated"),capture,new Object[0]).status==CaptureRouter.Status.NO_MATCH,"Unknown call left untouched");
        check(CaptureRouter.prepare(context,method,new Object(),new Object[]{file,direct,new Callback()}).status==CaptureRouter.Status.UNSUPPORTED,"Wrong receiver rejected");
        check(CaptureRouter.verifiedR8("com.phantom.ghostshift","1.64","l6.s")&&CaptureRouter.verifiedR8("com.phantom.ghostshift","1.65","l6.s")&&!CaptureRouter.verifiedR8("another.app","1.64","l6.s"),"R8 adapter accepts future versions but remains app constrained");
        check(CaptureRouter.verifiedR8("com.mca.neraapp","2691.1.2","A4.M")&&CaptureRouter.verifiedR8("com.mca.neraapp","future","A4.M")&&!CaptureRouter.verifiedR8("another.app","2691.1.2","A4.M"),"Nera versions are not gated; app identity remains required");
        CaptureLease first=CaptureLease.acquire();check(first!=null&&CaptureLease.acquire()==null,"Only one adapter owns pending capture");first.close();CaptureLease second=CaptureLease.acquire();check(second!=null,"Lease released");first.close();check(CaptureLease.acquire()==null,"Stale lease cannot release new owner");second.close();
        backup(context);
        report.append("Beta package/provider isolation, request-based file/stream routing, revalidated hints, unknown/ambiguous rejection, cross-adapter ownership and settings backup/restore protection passed\n");
    }
    private static void backup(Context context)throws Exception{
        File fixture=new File(context.getCacheDir(),"beta-backup-contract");File prefsFolder=new File(fixture,"shared_prefs");prefsFolder.mkdirs();new File(prefsFolder,"gallery.demo.xml").createNewFile();new File(prefsFolder,"access.xml").createNewFile();
        Context sandbox=new ContextWrapper(context){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){return context.getSharedPreferences("beta-contract."+name,mode);}
            @Override public android.content.pm.ApplicationInfo getApplicationInfo(){var info=new android.content.pm.ApplicationInfo(context.getApplicationInfo());info.dataDir=fixture.getPath();return info;}
            @Override public File getFilesDir(){return fixture;}
        };
        try{
            sandbox.getSharedPreferences("state",0).edit().putBoolean("enabled",true).putBoolean("start_on_boot",false).commit();
            EditorState state=new EditorState();state.rotation=90;state.ratio="3:4";state.save(sandbox.getSharedPreferences("editor",0));
            sandbox.getSharedPreferences("gallery.demo",0).edit().putString("album","demo").putInt("position.demo",8).commit();
            sandbox.getSharedPreferences("access",0).edit().putString("token","secret-not-exported").putString("decision","blocked").commit();
            byte[] bytes=SettingsBackup.export(sandbox);String text=new String(bytes,StandardCharsets.UTF_8);check(!text.contains("secret-not-exported")&&!text.contains("decision"),"No license data exported");
            sandbox.getSharedPreferences("editor",0).edit().putInt("rotation",180).commit();SettingsBackup.restore(sandbox,bytes);check(sandbox.getSharedPreferences("editor",0).getInt("rotation",0)==90,"Editor restored");
            check(sandbox.getSharedPreferences("access",0).getString("decision","").equals("blocked"),"Restore cannot grant license");check(new File(fixture,"settings-before-import.json").isFile(),"Pre-import safety copy exists");
            JSONObject root=new JSONObject(text);root.put("schema",2);boolean rejected=false;try{SettingsBackup.restore(sandbox,root.toString().getBytes(StandardCharsets.UTF_8));}catch(Exception expected){rejected=true;}check(rejected&&sandbox.getSharedPreferences("editor",0).getInt("rotation",0)==90,"Future schema rejected without mutation");
            root=new JSONObject(text);root.getJSONObject("preferences").put("access",new JSONObject());rejected=false;try{SettingsBackup.restore(sandbox,root.toString().getBytes(StandardCharsets.UTF_8));}catch(Exception expected){rejected=true;}check(rejected,"Protected settings rejected");
            root=new JSONObject(text);root.getJSONObject("preferences").getJSONObject("editor").getJSONObject("rotation").put("value","wrong");rejected=false;try{SettingsBackup.restore(sandbox,root.toString().getBytes(StandardCharsets.UTF_8));}catch(Exception expected){rejected=true;}check(rejected&&sandbox.getSharedPreferences("editor",0).getInt("rotation",0)==90,"Malformed settings validated before writing");
        }finally{for(String name:new String[]{"state","editor","gallery.demo","access"})context.deleteSharedPreferences("beta-contract."+name);for(File file:fixture.listFiles()){if(file.isFile())file.delete();}for(File file:prefsFolder.listFiles())file.delete();prefsFolder.delete();fixture.delete();}
    }
}

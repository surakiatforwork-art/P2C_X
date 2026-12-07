package com.phantom.p2cx;

import android.content.*;
import org.json.JSONObject;

/** Identity restoration uses isolated preferences and never registers a test device. */
final class GreetingChecks {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void run(Context base,StringBuilder report)throws Exception{
        String file="greeting-fixture-"+java.util.UUID.randomUUID();
        Context context=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(name.equals("access")?file:name,mode);}
            @Override public Context getApplicationContext(){return this;}
        };
        SharedPreferences prefs=RemoteAccess.prefs(context);
        try{
            check(!RemoteAccess.applyResponse(context,null)&&!RemoteAccess.needsName(context),"Network failure must not imply new user");
            check(RemoteAccess.applyResponse(context,new JSONObject().put("found",false)),"Definitive missing device lookup");
            check(RemoteAccess.needsName(context)&&!RemoteAccess.named(context)&&!RemoteAccess.allowed(context),"Missing name blocks usage");
            JSONObject known=new JSONObject().put("found",true).put("token","a".repeat(64)).put("nickname","เพื่อนเก่า").put("enabled",true).put("allowed",true).put("deviceStatus","approved");
            check(RemoteAccess.applyResponse(context,known),"Known device restores identity");
            check(RemoteAccess.named(context)&&RemoteAccess.nickname(context).equals("เพื่อนเก่า")&&!RemoteAccess.needsName(context),"Recovered name replaces prompt");
            check(prefs.getString("token","").equals("a".repeat(64))&&prefs.getBoolean("restored_name_notice",false),"Recovered token and welcome notice");
            check(RemoteAccess.allowed(context),"Only approved named identity allowed");
            JSONObject blocked=new JSONObject(known.toString()).put("allowed",false).put("deviceStatus","blocked");
            check(RemoteAccess.applyResponse(context,blocked)&&RemoteAccess.named(context)&&!RemoteAccess.allowed(context)&&!RemoteAccess.connected(context),"Restoring name preserves block");
            JSONObject pending=new JSONObject(known.toString()).put("allowed",false).put("deviceStatus","pending");
            check(RemoteAccess.applyResponse(context,pending)&&!RemoteAccess.allowed(context),"Pending is not displayed as connected");
            JSONObject outdated=new JSONObject(blocked.toString()).put("updateRequired",true).put("minimumVersion","0.9.8");
            check(RemoteAccess.applyResponse(context,outdated)&&RemoteAccess.updateRequired(context)&&!RemoteAccess.allowed(context),"Recovery preserves minimum version");
            var before=prefs.getAll();
            check(!RemoteAccess.applyResponse(context,new JSONObject(known.toString()).put("token","bad")),"Malformed token rejected");
            check(!RemoteAccess.applyResponse(context,new JSONObject(known.toString()).put("nickname","")),"Blank recovered name rejected");
            check(!RemoteAccess.applyResponse(context,new JSONObject().put("found",false).put("allowed",true)),"Missing lookup cannot grant access");
            check(before.equals(prefs.getAll()),"Invalid responses must not partially change identity");
            prefs.edit().putBoolean("nickname_set",false).putString("decision","approved").putBoolean("update_required",false).commit();
            check(!RemoteAccess.allowed(context),"Cached approval alone cannot bypass naming");
            report.append("Unknown lookup vs network error, mandatory naming, existing name/token recovery, welcome flag, pending/block/minimum-version retention and malformed-response atomicity passed; no live test registration.\n");
        }finally{prefs.edit().clear().commit();base.deleteSharedPreferences(file);}
    }
    private static Object field(Object target,String key)throws Exception{var f=target.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(target);}
    private static int count(android.view.View view,Class<?> type){int n=type.isInstance(view)?1:0;if(view instanceof android.view.ViewGroup group)for(int i=0;i<group.getChildCount();i++)n+=count(group.getChildAt(i),type);return n;}
    private static void snapshot(android.app.Instrumentation runner,Context context,String name)throws Exception{
        android.graphics.Bitmap image=runner.getUiAutomation().takeScreenshot();check(image!=null,"Screenshot available");
        java.io.File dir=context.getExternalFilesDir("greeting-checks");dir.mkdirs();try(var out=new java.io.FileOutputStream(new java.io.File(dir,name+".png"))){image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}image.recycle();
    }
    static void ui(android.app.Instrumentation runner,Context context,StringBuilder report)throws Exception{
        long until=android.os.SystemClock.uptimeMillis()+35000;
        java.util.concurrent.atomic.AtomicBoolean busy=new java.util.concurrent.atomic.AtomicBoolean();
        do{runner.runOnMainSync(()->busy.set(RemoteAccess.checking()));if(!busy.get())break;Thread.sleep(50);}while(android.os.SystemClock.uptimeMillis()<until);
        check(!busy.get(),"Initial lookup completed before isolated UI checks");
        var handlerField=RemoteAccess.class.getDeclaredField("main");handlerField.setAccessible(true);var handler=(android.os.Handler)handlerField.get(null);
        var taskField=RemoteAccess.class.getDeclaredField("task");taskField.setAccessible(true);Runnable scheduled=(Runnable)taskField.get(null);
        runner.runOnMainSync(()->{if(scheduled!=null)handler.removeCallbacks(scheduled);});
        SharedPreferences prefs=RemoteAccess.prefs(context);var previous=prefs.getAll();android.app.Activity activity=null;
        try{
            prefs.edit().putBoolean("nickname_set",false).putString("nickname","").putBoolean("lookup_not_found",true).putString("last_error","").putString("decision","pending").putBoolean("update_required",false).putBoolean("restored_name_notice",false).commit();
            activity=runner.startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));runner.waitForIdleSync();var screen=activity;
            var nameDialog=(android.app.Dialog)field(screen,"onboardingDialog");check(nameDialog!=null&&nameDialog.isShowing(),"Mandatory new-friend dialog visible");
            check((Boolean)field(screen,"namingDialog"),"Definitive new device uses naming form");
            check(count(nameDialog.findViewById(android.R.id.content),android.widget.EditText.class)==1,"One nickname field");
            check(count(nameDialog.findViewById(android.R.id.content),android.widget.Button.class)==1,"No postpone/skip button");
            check(!((android.widget.Button)field(screen,"galleryButton")).isEnabled()&&!((android.widget.Button)field(screen,"scopesButton")).isEnabled(),"Unnamed user cannot enter gallery or app management");
            snapshot(runner,context,"new-friend");
            var render=MainActivity.class.getDeclaredMethod("renderAccess");render.setAccessible(true);
            JSONObject restored=new JSONObject().put("found",true).put("token","a".repeat(64)).put("nickname","เพื่อนเดิม").put("enabled",true).put("allowed",true).put("deviceStatus","approved");
            runner.runOnMainSync(()->{check(RemoteAccess.applyResponse(context,restored),"Simulated known device response");try{render.invoke(screen);}catch(Exception e){throw new AssertionError(e);}});runner.waitForIdleSync();
            check(field(screen,"onboardingDialog")==null,"Recovery removes naming form");
            var welcome=(android.app.Dialog)field(screen,"welcomeDialog");check(welcome!=null&&welcome.isShowing(),"Recovered-name welcome visible");
            check(count(welcome.findViewById(android.R.id.content),android.widget.EditText.class)==0,"Recovery never asks for a name again");snapshot(runner,context,"welcome-back");
            runner.runOnMainSync(welcome::dismiss);runner.waitForIdleSync();
            check(((android.view.View)field(screen,"connectionMark")).getVisibility()==android.view.View.VISIBLE,"Green connection check visible only after accepted response");
            snapshot(runner,context,"connected-home");
            prefs.edit().putBoolean("nickname_set",false).putString("nickname","").putBoolean("lookup_not_found",false).putString("last_error","network failure").commit();
            runner.runOnMainSync(()->{try{render.invoke(screen);}catch(Exception e){throw new AssertionError(e);}});runner.waitForIdleSync();
            check(!(Boolean)field(screen,"namingDialog"),"Network failure shows retry dialog, not a new-name form");
            report.append("Greeting UI: mandatory naming with no skip, disabled entry points, recovered-name popup without input, green connected state and network-error distinction passed; original preferences restored.\n");
        }finally{
            if(activity!=null){var screen=activity;runner.runOnMainSync(screen::finish);runner.waitForIdleSync();}
            var edit=prefs.edit().clear();for(var e:previous.entrySet()){Object v=e.getValue();String k=e.getKey();if(v instanceof String)edit.putString(k,(String)v);else if(v instanceof Boolean)edit.putBoolean(k,(Boolean)v);else if(v instanceof Long)edit.putLong(k,(Long)v);else if(v instanceof Integer)edit.putInt(k,(Integer)v);else if(v instanceof Float)edit.putFloat(k,(Float)v);else if(v instanceof java.util.Set)edit.putStringSet(k,(java.util.Set<String>)v);}edit.commit();ModuleSettings.accessChanged(context);
            runner.runOnMainSync(()->{if(scheduled!=null)handler.postDelayed(scheduled,Math.max(1000,prefs.getLong("next",0)-System.currentTimeMillis()));});
        }
    }
}

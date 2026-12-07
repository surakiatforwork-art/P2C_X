package com.phantom.p2cx;

import android.content.*;
import android.os.*;
import org.json.*;

/** Beta-only bounded diagnostics. No image bytes, paths, tokens or personal image metadata are logged. */
final class RouteDiagnostics {
    static final String ROUTE="p2cx.route",REASON="p2cx.routeReason";
    private static final String EXTRA=ModuleIdentity.APP_ID+".routeReport",DESCRIPTOR=ModuleIdentity.APP_ID+".RouteReport";
    private static final int REPORT=IBinder.FIRST_CALL_TRANSACTION;
    private static synchronized void record(Context context,String target,String route,String stage,String reason){
        if(!BuildConfig.CAPTURE_CONTRACTS)return;
        try{var prefs=context.getSharedPreferences("routing_diagnostics",0);JSONArray prior=new JSONArray(prefs.getString("events","[]")),next=new JSONArray();
            next.put(new JSONObject().put("time",System.currentTimeMillis()).put("app",shortText(target)).put("route",shortText(route)).put("stage",shortText(stage)).put("reason",shortText(reason)));
            for(int i=0;i<Math.min(29,prior.length());i++)next.put(prior.get(i));prefs.edit().putString("events",next.toString()).apply();
        }catch(Exception ignored){}
    }
    static void opened(android.app.Activity activity){if(BuildConfig.CAPTURE_CONTRACTS)record(activity,TargetProfile.target(activity),activity.getIntent().getStringExtra(ROUTE),"เปิดแกลเลอรี่",activity.getIntent().getStringExtra(REASON));}
    static void attach(android.app.Activity activity,Intent result){
        if(!BuildConfig.CAPTURE_CONTRACTS)return;
        try{
            String caller=activity.getCallingPackage();if(caller==null)return;
            int uid=activity.getPackageManager().getPackageUid(caller,0);String route=shortText(activity.getIntent().getStringExtra(ROUTE));Context app=activity.getApplicationContext();
            Bundle data=new Bundle();data.putBinder("report",new Binder(){boolean used;final long expires=SystemClock.elapsedRealtime()+600000;
                @Override protected synchronized boolean onTransact(int code,Parcel input,Parcel reply,int flags)throws RemoteException{
                    if(code!=REPORT)return super.onTransact(code,input,reply,flags);input.enforceInterface(DESCRIPTOR);
                    if(Binder.getCallingUid()!=uid||used||SystemClock.elapsedRealtime()>expires)throw new SecurityException("Invalid route report caller");
                    String stage=input.readString();if(!"delivered".equals(stage)&&!"failed".equals(stage))throw new IllegalArgumentException("Unknown delivery stage");
                    used=true;record(app,caller,route,stage.equals("delivered")?"ส่งผลกลับสำเร็จ":"ส่งผลกลับไม่สำเร็จ","");reply.writeNoException();return true;
                }
            });result.putExtra(EXTRA,data);record(app,caller,route,"ยืนยันภาพแล้ว","");
        }catch(Exception ignored){}
    }
    static void report(Intent result,boolean delivered){
        if(!BuildConfig.CAPTURE_CONTRACTS||result==null)return;
        Bundle bundle=result.getBundleExtra(EXTRA);IBinder token=bundle==null?null:bundle.getBinder("report");if(token==null)return;
        Parcel request=Parcel.obtain(),reply=Parcel.obtain();try{request.writeInterfaceToken(DESCRIPTOR);request.writeString(delivered?"delivered":"failed");if(token.transact(REPORT,request,reply,0))reply.readException();}catch(Exception ignored){}finally{request.recycle();reply.recycle();}
    }
    static String display(Context context){
        try{JSONArray events=new JSONArray(context.getSharedPreferences("routing_diagnostics",0).getString("events","[]"));StringBuilder out=new StringBuilder();
            for(int i=0;i<Math.min(12,events.length());i++){JSONObject e=events.getJSONObject(i);out.append(e.optString("app")).append("\n").append(e.optString("route")).append(" · ").append(e.optString("stage")).append("\n").append(e.optString("reason")).append("\n\n");}
            return out.length()==0?"ยังไม่มีประวัติการส่งภาพ\nเลือกแอปและวิธีส่งภาพในหน้าจัดการแอป แล้วเปิดแอปนั้นใหม่":out.toString();
        }catch(Exception e){return "ยังไม่มีข้อมูล";}
    }
    private static String shortText(String text){if(text==null)return "unknown";return text.replaceAll("[\\p{Cntrl}]"," ").substring(0,Math.min(text.replaceAll("[\\p{Cntrl}]"," ").length(),180));}
}

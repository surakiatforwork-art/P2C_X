package com.phantom.p2cx;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;

final class ManualRouteChecks {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void run(Context context,StringBuilder report)throws Exception{
        check(RouteProfiles.defaultRoute("com.anonymous.salemate").equals("camerax-jpeg-memory"),"SaleMate memory preset");
        check(RouteProfiles.defaultRoute("com.branchphotovault").equals("camerax-file"),"Keeper file preset");
        check(RouteProfiles.defaultRoute("unlisted.example").equals("off"),"Unknown apps require explicit selection");
        for(String selected:RouteProfiles.IDS){
            for(String destination:new String[]{"file","stream","mediastore"})
                check(RouteProfiles.matches(selected,false,destination)==selected.equals("camerax-"+destination),"No automatic destination fallback");
            check(RouteProfiles.matches(selected,true,null)==selected.equals("camerax-jpeg-memory"),"Memory does not switch to another method");
        }
        SharedPreferences prefs=context.getSharedPreferences("state",0);
        String app="com.example.p2cx_manual_check",other="com.example.p2cx_manual_other",key=RouteProfiles.PREFIX+app,otherKey=RouteProfiles.PREFIX+other;
        boolean existed=prefs.contains(key),otherExisted=prefs.contains(otherKey);String old=prefs.getString(key,null),oldOther=prefs.getString(otherKey,null);
        try{
            check(RouteProfiles.save(context,app,"camerax-stream"),"Save explicit method");
            check(RouteProfiles.save(context,other,"off"),"Save other app independently");
            check(RouteProfiles.read(context,app).equals("camerax-stream")&&RouteProfiles.read(context,other).equals("off"),"Per-app isolation");
            byte[] backup=SettingsBackup.export(context);
            check(SettingsBackup.validate(backup).get("state").get(key).equals("camerax-stream"),"Backup contains explicit methods");
            JSONObject bad=new JSONObject(new String(backup,java.nio.charset.StandardCharsets.UTF_8));
            bad.getJSONObject("preferences").getJSONObject("state").getJSONObject(key).put("value","webview-not-implemented");
            try{SettingsBackup.validate(bad.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));throw new AssertionError("Unknown method imported");}catch(java.io.IOException expected){}
            try{RouteProfiles.save(context,app,"auto");throw new AssertionError("Automatic mode accepted");}catch(IllegalArgumentException expected){}
        }finally{
            SharedPreferences.Editor edit=prefs.edit();if(existed)edit.putString(key,old);else edit.remove(key);if(otherExisted)edit.putString(otherKey,oldOther);else edit.remove(otherKey);edit.commit();ModuleSettings.accessChanged(context);
        }
        report.append("Explicit method persistence, per-app isolation, known presets, no automatic fallback across destinations/memory, backup allowlist and unsupported-method rejection passed.\n");
    }
}

package com.phantom.p2cx;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.List;

/** Explicit per-package preferences. No runtime route search or fallback selection. */
final class RouteProfiles {
    static final String PREFIX="route.";
    static final List<String> IDS=List.of("off","camera-intent","camerax-file","camerax-stream","camerax-mediastore","camerax-jpeg-memory","timestamp-native");
    static final List<String> LABELS=List.of("ปิดการแทนภาพ / ใช้กล้องเดิม","Camera Intent — แอปเรียกกล้องภายนอก","CameraX — บันทึกลงไฟล์","CameraX — ส่งผ่าน OutputStream","CameraX — บันทึกผ่าน MediaStore","CameraX — ส่ง JPEG ผ่านหน่วยความจำ","Timestamp — Native Camera bridge");
    static boolean valid(String id){return IDS.contains(id);}
    static boolean key(String key){return key.startsWith(PREFIX)&&AppRestart.validPackage(key.substring(PREFIX.length()));}
    static String defaultRoute(String pkg){
        switch(pkg){
            case "com.phantom.ghostshift":case "com.branchphotovault":case "com.mca.neraapp":return "camerax-file";
            case "com.anonymous.salemate":return "camerax-jpeg-memory";
            case "com.example.timestamp":return "timestamp-native";
            default:return "off";
        }
    }
    static String read(SharedPreferences prefs,String pkg){
        String route=prefs.getString(PREFIX+pkg,defaultRoute(pkg));return valid(route)?route:"off";
    }
    static String read(Context context,String pkg){return read(context.getSharedPreferences("state",0),pkg);}
    static String label(String route){int i=IDS.indexOf(route);return i<0?LABELS.get(0):LABELS.get(i);}
    static String help(String route){
        switch(route){
            case "camera-intent":return "ใช้เมื่อแอปส่งคำขอเปิดแอปกล้องภายนอก รองรับไฟล์ปลายทางและภาพ thumbnail";
            case "camerax-file":return "ใช้เมื่อ CameraX ขอรับภาพเป็นไฟล์ รวม callback ที่ถูกย่อชื่อของ GhostShift 1.29 / 1.64 / 1.73 และ Nera รุ่นที่ตรวจสอบแล้ว";
            case "camerax-stream":return "ใช้เมื่อ CameraX รับข้อมูลผ่าน OutputStream ไม่ใช่ตัวเลือกแทนการบันทึกเป็นไฟล์";
            case "camerax-mediastore":return "ใช้เมื่อ CameraX ขอเพิ่มภาพผ่าน MediaStore";
            case "camerax-jpeg-memory":return "ใช้กับ CameraX ImageProxy แบบ JPEG หรือ Expo Camera ของ SaleMate ที่ตรวจสอบรูปแบบรับส่งได้ ไม่รองรับ RAW/HDR หรือ PictureRef ผ่านวิธีนี้";
            case "timestamp-native":return "ใช้กับ NativeCameraPlugin ของ Timestamp เท่านั้น โหมด WebView ใช้คนละเส้นทางและยังไม่รองรับ";
            default:return "ปล่อยให้แอปใช้กล้องเดิม ไม่แทนภาพจากแกลเลอรี่";
        }
    }
    static boolean save(Context context,String pkg,String route){
        if(!AppRestart.validPackage(pkg)||!valid(route))throw new IllegalArgumentException("Unknown app/method");
        boolean saved=context.getSharedPreferences("state",0).edit().putString(PREFIX+pkg,route).commit();
        if(saved)ModuleSettings.accessChanged(context);return saved;
    }
    static boolean matches(String selected,boolean memory,String destination){
        return memory?selected.equals("camerax-jpeg-memory"):selected.equals("camerax-"+destination);
    }
}

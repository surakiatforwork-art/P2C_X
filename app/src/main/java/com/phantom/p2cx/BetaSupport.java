package com.phantom.p2cx;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

final class BetaSupport {
    static void rollback(Activity activity){
        Dialogs.notice(activity,"กลับไปใช้ตัวเดิม","ข้อมูลของตัวเดิมยังอยู่ครบ\n\n1. ปิดโมดูล P2C_X Beta ใน LSPosed\n2. เปิดโมดูลตัวเดิมและเลือก scope ที่ต้องใช้\n3. ปิด–เปิดแอปเป้าหมายใหม่ หรือรีเครื่อง\n\nอย่าเปิดสองโมดูลพร้อมกันกับแอปเดียว ไม่ต้องถอนแอปหรือล้างข้อมูล",android.R.drawable.ic_menu_revert,"ปิด","เปิดแอปตัวเดิม",()->{
            Intent intent=activity.getPackageManager().getLaunchIntentForPackage("com.phantom.p2cx");
            if(intent==null)Toast.makeText(activity,"ไม่พบตัวเดิมในเครื่อง ยังไม่ได้ติดตั้งทับหรือลบข้อมูลใด ๆ",Toast.LENGTH_LONG).show();else activity.startActivity(intent);
        });
    }
}

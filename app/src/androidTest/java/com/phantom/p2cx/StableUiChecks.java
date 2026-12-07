package com.phantom.p2cx;

import android.app.*;
import android.content.*;

final class StableUiChecks {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void run(Instrumentation runner,Context context,StringBuilder report)throws Exception{
        check(!BuildConfig.BETA_CHANNEL&&BuildConfig.CAPTURE_CONTRACTS,"Stable includes capture features independently of Beta channel");
        check(ModuleIdentity.APP_ID.equals("com.phantom.p2cx")&&ModuleIdentity.label().equals("P2C_X"),"Original stable identity and label");
        check(BuildConfig.VERSION_NAME.equals("0.9.8")&&BuildConfig.VERSION_CODE==31,"Production version");
        Activity activity=runner.startActivitySync(new Intent(context,UpdateActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            runner.waitForIdleSync();
            for(String field:new String[]{"status","check","download","install"}){var f=UpdateActivity.class.getDeclaredField(field);f.setAccessible(true);check(f.get(activity)!=null,"Stable updater control: "+field);}
            report.append("Stable label/package/version and full optional update screen verified; no update check, download or installation triggered.\n");
        }finally{runner.runOnMainSync(activity::finish);}
    }
}

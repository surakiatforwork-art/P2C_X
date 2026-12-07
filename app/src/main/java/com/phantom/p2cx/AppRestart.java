package com.phantom.p2cx;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.TimeUnit;

/** User-initiated root access only; never clears data, changes permissions or reboots. */
final class AppRestart {
    private AppRestart() {}
    static boolean validPackage(String name) {
        return name != null && name.length() <= 255 && name.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+");
    }
    static String command(String name, int user) {
        if (!validPackage(name) || user < 0) throw new IllegalArgumentException("Invalid app identity");
        return "if [ \"$(id -u)\" != 0 ]; then exit 77; fi; /system/bin/am force-stop --user " + user + " " + name;
    }
    static String eligibility(Activity activity, String name) {
        if (!validPackage(name) || ModuleIdentity.modulePackage(name)) return "ไม่สามารถบังคับหยุดแอปนี้ได้";
        try {
            ApplicationInfo app = activity.getPackageManager().getApplicationInfo(name, 0);
            if ((app.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || app.uid % 100000 < 10000)
                return "ไม่รองรับการบังคับหยุดแอประบบจากหน้านี้";
            String[] peers = activity.getPackageManager().getPackagesForUid(app.uid);
            if (peers != null && peers.length > 1) return "แอปนี้ใช้ UID ร่วมกับแอปอื่น กรุณาจัดการจากการตั้งค่าเครื่อง";
            return null;
        } catch (PackageManager.NameNotFoundException e) { return "ไม่พบแอปนี้ในผู้ใช้ปัจจุบัน"; }
    }
    static void requestRoot(Activity activity, android.widget.TextView status) {
        status.setText("กำลังขอสิทธิ์ root…");
        new Thread(() -> {
            Result result = run("id -u");
            boolean granted = result.code == 0 && result.output.trim().equals("0");
            activity.runOnUiThread(() -> {
                if (activity.isDestroyed() || activity.isFinishing()) return;
                status.setText(granted ? "ได้รับสิทธิ์ root แล้ว • ตรวจสอบซ้ำทุกครั้งที่บังคับหยุด" : "ไม่ได้รับสิทธิ์ root • ใช้หน้าตั้งค่าแอปแทนได้");
                if (!granted) Dialogs.notice(activity,"ไม่ได้รับสิทธิ์ root","ยังใช้งานการเพิ่ม scope ได้ตามปกติ\nเมื่อเลือกบังคับหยุดแอป จะแสดงปุ่มพาไปหน้าข้อมูลแอปให้กดบังคับหยุดเอง",android.R.drawable.ic_menu_info_details,"ปิด",null,null);
            });
        }, "P2CX-root-request").start();
    }
    static void confirm(Activity activity, String name, String label) {
        String denied = eligibility(activity, name);
        if (denied != null) { fallback(activity, name, denied); return; }
        Dialogs.notice(activity, "บังคับหยุดแอป", "หยุด " + label + " เพื่อโหลดโมดูลในการเปิดครั้งถัดไป\n\nงานที่ยังไม่ได้บันทึกอาจสูญหาย แต่จะไม่ล้างข้อมูลแอป", android.R.drawable.ic_dialog_alert,
            "ยกเลิก", "บังคับหยุด", () -> stop(activity, name));
    }
    private static void stop(Activity activity, String name) {
        Toast.makeText(activity, "กำลังขอสิทธิ์ root และบังคับหยุดแอป…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            // Re-check immediately before executing; the user may have uninstalled the app.
            String denied = eligibility(activity, name);
            Result result = denied == null ? run(command(name, android.os.Process.myUid() / 100000)) : new Result(-1, "");
            activity.runOnUiThread(() -> {
                if (activity.isDestroyed() || activity.isFinishing()) return;
                if (result.code == 0) Dialogs.notice(activity, "บังคับหยุดสำเร็จ", "เปิดแอปอีกครั้งเพื่อโหลดโมดูลตาม scope ที่อนุมัติแล้ว", android.R.drawable.ic_menu_info_details, "ปิด", "เปิดแอป", () -> {
                    Intent launch = activity.getPackageManager().getLaunchIntentForPackage(name);
                    if (launch != null) try { activity.startActivity(launch); } catch (RuntimeException e) { fallback(activity, name, "ไม่สามารถเปิดแอปได้"); }
                });
                else fallback(activity, name, denied == null ? "ไม่ได้รับสิทธิ์ root หรือไม่สามารถบังคับหยุดผ่าน root ได้" : denied);
            });
        }, "P2CX-force-stop").start();
    }
    static void fallback(Activity activity, String name, String reason) {
        Dialogs.notice(activity, "บังคับหยุดผ่านการตั้งค่า", reason + "\n\nกดเปิดการตั้งค่า แล้วเลือก ‘บังคับหยุด’ จากนั้นเปิดแอปใหม่ ไม่ต้องล้างข้อมูล", android.R.drawable.ic_menu_manage,
            "ไว้ภายหลัง", validPackage(name) ? "เปิดการตั้งค่า" : null, () -> {
                try { activity.startActivity(details(name)); }
                catch (RuntimeException e) { Toast.makeText(activity, "กรุณาเปิดหน้าข้อมูลแอปจากการตั้งค่าเครื่อง", Toast.LENGTH_LONG).show(); }
            });
    }
    static Intent details(String name) {
        if (!validPackage(name)) throw new IllegalArgumentException("Invalid package");
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + name));
    }
    static final class Result { final int code; final String output; Result(int code, String output) { this.code=code; this.output=output; } }
    static Result run(String command) {
        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
            process.getOutputStream().close();
            Process child = process;
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> {
                try (java.io.InputStream input = child.getInputStream()) {
                    byte[] buffer = new byte[512]; int count;
                    while ((count=input.read(buffer)) != -1) synchronized(bytes) {
                        if (bytes.size() < 1024) bytes.write(buffer, 0, Math.min(count, 1024-bytes.size()));
                    }
                } catch (java.io.IOException ignored) {}
            }, "P2CX-root-output");
            reader.setDaemon(true); reader.start();
            if (!process.waitFor(30, TimeUnit.SECONDS)) return new Result(-1, "");
            reader.join(500);
            synchronized(bytes) { return new Result(process.exitValue(), bytes.toString("UTF-8")); }
        } catch (Exception e) { if (e instanceof InterruptedException) Thread.currentThread().interrupt(); return new Result(-1, ""); }
        finally { if (process != null) { process.destroyForcibly(); try { process.getInputStream().close(); } catch (java.io.IOException ignored) {} } }
    }
}

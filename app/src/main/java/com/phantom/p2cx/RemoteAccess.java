package com.phantom.p2cx;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.*;
import android.provider.Settings;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CopyOnWriteArraySet;

/** All network activity belongs to the module app, never the injected target process. */
final class RemoteAccess {
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Set<Runnable> observers = new CopyOnWriteArraySet<>();
    private static final List<java.util.function.Consumer<Boolean>> callbacks = new ArrayList<>();
    private static boolean checking;
    private static Runnable task;
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("access", 0); }
    static boolean configured() { return !BuildConfig.CONTROL_URL.isEmpty(); }
    static String nickname(Context c) { return prefs(c).getString("nickname", ""); }
    static boolean named(Context c) { return prefs(c).getBoolean("nickname_set", false) && !nickname(c).isBlank(); }
    static boolean needsName(Context c) { return !named(c) && prefs(c).getBoolean("lookup_not_found",false); }
    static boolean connected(Context c) { return configured() && named(c) && allowed(c) && !checking && prefs(c).getLong("last_success",0)>0 && prefs(c).getString("last_error","").isEmpty(); }
    static boolean updateRequired(Context c) { return prefs(c).getBoolean("update_required", false); }
    static String minimumVersion(Context c) { return prefs(c).getString("minimum_version", ""); }
    static boolean checking() { return checking; }
    static long retryDelay(Context c) { return prefs(c).getString("token", "").isEmpty() ? 15000 : interval(); }
    private static String failure(Exception error) {
        if(error instanceof UnknownHostException)return "ยังเชื่อมต่อไม่ได้ ลองตรวจอินเทอร์เน็ตอีกนิดนะ";
        if(error instanceof SocketTimeoutException)return "ระบบตอบกลับช้าหน่อย ลองเชื่อมต่ออีกครั้งนะ";
        return "ยังเชื่อมต่อระบบไม่ได้ ลองอีกครั้งนะ";
    }
    private static final class ServiceError extends IOException {
        final int code;
        ServiceError(int code) { super("HTTP " + code); this.code = code; }
    }
    static boolean allowed(Context c) { return named(c) && (!configured() || !updateRequired(c) && "approved".equals(prefs(c).getString("decision", "pending"))); }
    static String status(Context c) {
        if(updateRequired(c))return "อัปเดตแอปก่อนเริ่มใช้งานกันนะ";
        if(checking)return "กำลังเชื่อมต่อระบบ…";
        if(!prefs(c).getString("last_error","").isEmpty())return "ยังเชื่อมต่อระบบไม่ได้ ลองอีกครั้งนะ";
        if(!configured())return "ยังเชื่อมต่อระบบไม่ได้";
        if(!named(c))return needsName(c)?"มาทำความรู้จักกันก่อน":"กำลังค้นหาชื่อของคุณ…";
        return switch(prefs(c).getString("decision","pending")){
            case "approved" -> "เชื่อมต่อระบบแล้ว";
            case "blocked" -> "เครื่องนี้ยังเชื่อมต่อไม่ได้ ติดต่อผู้ดูแลได้เลยนะ";
            case "global" -> "ระบบพักให้บริการชั่วคราว";
            default -> "กำลังเตรียมการเชื่อมต่อให้คุณ";
        };
    }
    static void observe(Runnable callback) { observers.add(callback); main.post(callback); }
    static void unobserve(Runnable callback) { observers.remove(callback); }
    private static long interval() { return java.util.concurrent.ThreadLocalRandom.current().nextLong(720000, 1080001); }
    static void start(Context context) {
        if (!configured() || task != null) return;
        Context app = context.getApplicationContext();
        if(!named(app))prefs(app).edit().remove("lookup_not_found").apply();
        task = () -> check(app, null);
        main.post(task);
    }
    static void submit(Context c, String name, java.util.function.Consumer<Boolean> done) {
        name = name.trim();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 40 || name.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("กรอกชื่อเล่น 1–40 ตัวอักษร");
        if (named(c)) throw new IllegalStateException("มีชื่อของคุณแล้ว");
        prefs(c).edit().putString("nickname", name).putBoolean("nickname_set", true).remove("lookup_not_found").commit();
        check(c, done);
    }
    static void check(Context context, java.util.function.Consumer<Boolean> done) {
        if (Looper.myLooper() != Looper.getMainLooper()) { main.post(() -> check(context, done)); return; }
        if (!configured()) { if (done != null) done.accept(false); return; }
        if(needsName(context)&&done==null)return;
        long now = System.currentTimeMillis(), next = prefs(context).getLong("next", 0);
        if (named(context) && done == null && !checking && BuildConfig.VERSION_NAME.equals(prefs(context).getString("checked_version", "")) && next > now && next - now <= 1080000) { schedule(context); return; }
        if (done != null) callbacks.add(done);
        if (checking) return;
        checking = true;
        for (Runnable observer : observers) main.post(observer);
        Context app = context.getApplicationContext();
        prefs(app).edit().putLong("next", now + retryDelay(app)).apply();
        new Thread(() -> {
            JSONObject result = null;
            String problem = "";
            try { result = fetch(app); } catch (Exception error) { problem = failure(error); }
            JSONObject response = result;
            String errorMessage = problem;
            main.post(() -> {
                checking = false;
                boolean accepted = applyResponse(app, response);
                prefs(app).edit().putString("last_error", accepted ? "" : errorMessage.isEmpty() ? "ยังเชื่อมต่อระบบไม่ได้ ลองอีกครั้งนะ" : errorMessage)
                    .putLong("next", System.currentTimeMillis() + retryDelay(app)).apply();
                for (Runnable observer : observers) main.post(observer);
                List<java.util.function.Consumer<Boolean>> waiting = List.copyOf(callbacks); callbacks.clear();
                for (var callback : waiting) callback.accept(accepted);
                if(!needsName(app))schedule(app);
                if(accepted&&response!=null&&response.optBoolean("found",false))main.post(()->check(app,ignored->{}));
            });
        }, "P2CX-access").start();
    }
    static boolean applyResponse(Context app,JSONObject response){
        if(response==null)return false;
        if(response.has("found")){
            if(!(response.opt("found") instanceof Boolean found))return false;
            if(!found){
                if(named(app)||response.has("nickname")||response.has("token")||response.has("allowed"))return false;
                prefs(app).edit().putBoolean("lookup_not_found",true).putString("decision","pending").apply();ModuleSettings.accessChanged(app);return true;
            }
            String token=response.optString("token");if(!token.matches("[a-f0-9]{64}")||!validDecision(response))return false;
            boolean recovered=!named(app);
            if(!applyDecision(app,response))return false;
            prefs(app).edit().putString("token",token).putBoolean("restored_name_notice",recovered).remove("lookup_not_found").apply();return true;
        }
        return applyDecision(app,response);
    }
    private static boolean validDecision(JSONObject response){
        if(response==null)return false;
        String status=response.optString("deviceStatus"),nickname=response.optString("nickname");
        if(!(response.opt("enabled") instanceof Boolean enabled)||!(response.opt("allowed") instanceof Boolean allowed)
            ||!List.of("approved","pending","blocked").contains(status)||nickname.isBlank()||nickname.codePointCount(0,nickname.length())>40||nickname.codePoints().anyMatch(Character::isISOControl)
            ||allowed!=(enabled&&"approved".equals(status)))return false;
        if(response.has("updateRequired")&&!(response.opt("updateRequired") instanceof Boolean))return false;
        return !response.optBoolean("updateRequired",false)||"blocked".equals(status)&&response.optString("minimumVersion").matches("\\d+\\.\\d+\\.\\d+");
    }
    static boolean applyDecision(Context app, JSONObject response) {
        if(!validDecision(response))return false;
        String status=response.optString("deviceStatus"),nickname=response.optString("nickname");boolean enabled=response.optBoolean("enabled");
        prefs(app).edit().putString("decision", enabled ? status : "global").putString("nickname", nickname).putBoolean("nickname_set",true).remove("lookup_not_found")
            .putBoolean("update_required", response.optBoolean("updateRequired", false)).putString("minimum_version", response.optString("minimumVersion"))
            .putString("checked_version", BuildConfig.VERSION_NAME).putLong("last_success", System.currentTimeMillis()).apply();
        ModuleSettings.accessChanged(app); return true;
    }

    private static void schedule(Context c) {
        if (task == null) return;
        main.removeCallbacks(task);
        long remaining = prefs(c).getLong("next", 0) - System.currentTimeMillis();
        main.postDelayed(task, Math.max(1000, Math.min(1080000, remaining)));
    }
    static String deviceCode(Context context) throws Exception {
        String id = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ANDROID_ID);
        if (id == null || id.isBlank()) throw new IOException("Device ID unavailable");
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(("P2C_X:" + id).getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        for (byte b : hash) result.append(String.format(Locale.ROOT, "%02x", b & 255));
        return result.toString();
    }
    private static JSONObject fetch(Context c) throws Exception {
        String token = prefs(c).getString("token", "");
        for (int attempt = 0; attempt < 2; attempt++) {
            boolean lookup=!named(c),register=!lookup&&token.isEmpty();
            JSONObject request=new JSONObject().put("type",lookup?"lookup":register?"register":"checkin").put("deviceId",deviceCode(c)).put("version",BuildConfig.VERSION_NAME);
            if(!lookup)request.put("nickname",nickname(c)).put("model",Build.MODEL).put("usage",UsageCounters.snapshot(c));
            byte[] body = request.toString().getBytes(StandardCharsets.UTF_8);
            HttpURLConnection connection = (HttpURLConnection) new URL(BuildConfig.CONTROL_URL).openConnection();
            connection.setInstanceFollowRedirects(false); connection.setConnectTimeout(8000); connection.setReadTimeout(22000);
            connection.setRequestMethod("POST"); connection.setDoOutput(true); connection.setRequestProperty("Content-Type", "application/json");
            if (!lookup && !register) connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setFixedLengthStreamingMode(body.length);
            try {
                try (OutputStream out = connection.getOutputStream()) { out.write(body); }
                int code = connection.getResponseCode();
                if (code == 401 && !lookup && !register) { token = ""; prefs(c).edit().remove("token").apply(); continue; }
                if (code != 200) throw new ServiceError(code);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = connection.getInputStream()) {
                    byte[] buffer = new byte[1024]; int read;
                    while ((read = in.read(buffer)) != -1) { if (out.size() + read > 16384) throw new IOException("Response too large"); out.write(buffer, 0, read); }
                }
                JSONObject response = new JSONObject(out.toString("UTF-8"));
                if(!Boolean.TRUE.equals(response.opt("ok")))throw new IOException("Invalid response");
                if(lookup){
                    if(!(response.opt("found") instanceof Boolean found))throw new IOException("Invalid lookup");
                    if(!found){if(response.has("nickname")||response.has("token")||response.has("allowed"))throw new IOException("Inconsistent lookup");return response;}
                    if(!response.optString("token").matches("[a-f0-9]{64}")||!validDecision(response))throw new IOException("Invalid restored identity");
                }else{
                    if(!validDecision(response))throw new IOException("Invalid decision");
                    if(register){token=response.optString("token");if(!token.matches("[a-f0-9]{64}"))throw new IOException("Invalid token");prefs(c).edit().putString("token",token).apply();}
                }
                return response;
            } finally { connection.disconnect(); }
        }
        throw new IOException("Register again later");
    }
}

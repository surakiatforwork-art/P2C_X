package com.phantom.p2cx;

import android.content.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Versioned, allowlisted settings backup. Never exports/imports access tokens or license decisions. */
final class SettingsBackup {
    static final int LIMIT=256*1024;
    private static List<String> keys(JSONObject object){List<String> keys=new ArrayList<>();for(var iterator=object.keys();iterator.hasNext();)keys.add(iterator.next());return keys;}
    private static final Set<String> editorBooleans=Set.of("flipX","flipY","locked","customSize");
    private static final Set<String> editorInts=Set.of("rotation","width","height");
    private static final Set<String> editorFloats=Set.of("left","top","right","bottom");
    private static String type(String file,String key){
        if(file.equals("state"))return Set.of("enabled","start_on_boot").contains(key)?"boolean":RouteProfiles.key(key)?"string":null;
        if(file.equals("editor")||file.startsWith("editor.")){if(editorBooleans.contains(key))return "boolean";if(editorInts.contains(key))return "int";if(editorFloats.contains(key))return "float";return key.equals("ratio")?"string":null;}
        if(file.startsWith("gallery.")){if(key.equals("album")||key.startsWith("anchor."))return "string";if(key.startsWith("position.")||key.startsWith("offset."))return "int";}
        return null;
    }
    private static boolean allowedFile(String file){return file.equals("state")||file.equals("editor")||file.matches("(?:editor|gallery)\\.[A-Za-z0-9_.-]{1,200}");}
    static synchronized byte[] export(Context context)throws Exception{
        JSONObject files=new JSONObject();Set<String> names=new TreeSet<>(List.of("state","editor"));
        File folder=new File(context.getApplicationInfo().dataDir,"shared_prefs");String[] listed=folder.list();if(listed!=null)for(String entry:listed)if(entry.endsWith(".xml"))names.add(entry.substring(0,entry.length()-4));
        for(String file:names){if(!allowedFile(file))continue;JSONObject values=new JSONObject();for(var entry:context.getSharedPreferences(file,0).getAll().entrySet()){
            String type=type(file,entry.getKey());if(type==null)continue;Object value=entry.getValue();
            values.put(entry.getKey(),new JSONObject().put("type",type).put("value",value));
        }if(values.length()>0)files.put(file,values);}
        byte[] bytes=new JSONObject().put("format","P2C_X settings").put("schema",1).put("app",ModuleIdentity.APP_ID).put("version",BuildConfig.VERSION_NAME).put("preferences",files).toString(2).getBytes(StandardCharsets.UTF_8);
        if(bytes.length>LIMIT)throw new IOException("Settings backup exceeds limit");return bytes;
    }
    static byte[] read(InputStream input)throws IOException{if(input==null)throw new IOException("Cannot open backup");try(input;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[4096];int count;while((count=input.read(buffer))!=-1){if(out.size()+count>LIMIT)throw new IOException("Backup is too large");out.write(buffer,0,count);}return out.toByteArray();}}
    static synchronized int restore(Context context,byte[] bytes)throws Exception{
        Map<String,Map<String,Object>> changes=validate(bytes);Map<String,Map<String,?>> previous=new LinkedHashMap<>();
        for(String file:changes.keySet())previous.put(file,new HashMap<>(context.getSharedPreferences(file,0).getAll()));
        File safety=new File(context.getFilesDir(),"settings-before-import.json"),temporary=new File(context.getFilesDir(),"settings-before-import.tmp");
        try(FileOutputStream out=new FileOutputStream(temporary)){out.write(export(context));out.getFD().sync();}
        java.nio.file.Files.move(temporary.toPath(),safety.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        try{for(var file:changes.entrySet()){var editor=context.getSharedPreferences(file.getKey(),0).edit();put(editor,file.getValue());if(!editor.commit())throw new IOException("Settings commit failed");}}
        catch(Exception error){for(var file:previous.entrySet()){var editor=context.getSharedPreferences(file.getKey(),0).edit().clear();put(editor,file.getValue());editor.commit();}throw error;}
        ModuleSettings.accessChanged(context);return changes.size();
    }
    static Map<String,Map<String,Object>> validate(byte[] bytes)throws Exception{
        if(bytes==null||bytes.length>LIMIT)throw new IOException("Invalid backup size");JSONObject root=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
        if(!root.getString("format").equals("P2C_X settings")||root.getInt("schema")!=1||!ModuleIdentity.modulePackage(root.getString("app")))throw new IOException("Unsupported backup format/version");
        JSONObject files=root.getJSONObject("preferences");if(files.length()>64)throw new IOException("Too many settings files");Map<String,Map<String,Object>> result=new LinkedHashMap<>();
        for(String file:keys(files)){
            if(!allowedFile(file))throw new IOException("Backup contains protected settings");JSONObject values=files.getJSONObject(file);if(values.length()>256)throw new IOException("Too many settings entries");Map<String,Object> entries=new LinkedHashMap<>();
            for(String key:keys(values)){
                String expected=type(file,key);JSONObject entry=values.getJSONObject(key);if(expected==null||!expected.equals(entry.getString("type")))throw new IOException("Unknown settings entry/type");Object value=entry.get("value");
                switch(expected){
                    case "boolean":if(!(value instanceof Boolean))throw new IOException("Expected boolean");break;
                    case "string":if(!(value instanceof String)||((String)value).length()>2048)throw new IOException("Invalid string");break;
                    case "int":if(!(value instanceof Integer)||Math.abs((long)(Integer)value)>1_000_000)throw new IOException("Invalid integer");break;
                    case "float":if(!(value instanceof Number)||!Double.isFinite(((Number)value).doubleValue())||((Number)value).doubleValue()<0||((Number)value).doubleValue()>1)throw new IOException("Invalid crop coordinate");value=((Number)value).floatValue();break;
                }
                if(file.equals("state")&&RouteProfiles.key(key)&&!RouteProfiles.valid((String)value))throw new IOException("Unknown capture method");
                entries.put(key,value);
            }
            if(file.equals("editor")||file.startsWith("editor.")){
                long cropFields=editorFloats.stream().filter(entries::containsKey).count();if(cropFields!=0&&cropFields!=4)throw new IOException("Incomplete crop rectangle");
                if(entries.containsKey("ratio")&&!((String)entries.get("ratio")).matches("original|free|[1-9][0-9]{0,5}:[1-9][0-9]{0,5}"))throw new IOException("Invalid crop ratio");
                int rotation=(Integer)entries.getOrDefault("rotation",0),width=(Integer)entries.getOrDefault("width",0),height=(Integer)entries.getOrDefault("height",0);
                if(rotation<0||rotation>270||rotation%90!=0||width<0||height<0||width>8192||height>8192||(long)width*height>24_000_000)throw new IOException("Invalid editor geometry");
                if((Float)entries.getOrDefault("left",0f)>=(Float)entries.getOrDefault("right",1f)||(Float)entries.getOrDefault("top",0f)>=(Float)entries.getOrDefault("bottom",1f))throw new IOException("Invalid crop rectangle");
            }result.put(file,entries);
        }return result;
    }
    private static void put(SharedPreferences.Editor edit,Map<String,?> values){for(var e:values.entrySet()){Object v=e.getValue();if(v instanceof Boolean)edit.putBoolean(e.getKey(),(Boolean)v);else if(v instanceof Integer)edit.putInt(e.getKey(),(Integer)v);else if(v instanceof Float)edit.putFloat(e.getKey(),(Float)v);else if(v instanceof String)edit.putString(e.getKey(),(String)v);else if(v instanceof Long)edit.putLong(e.getKey(),(Long)v);else if(v instanceof Set)edit.putStringSet(e.getKey(),(Set<String>)v);}}
}

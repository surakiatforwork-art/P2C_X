package com.phantom.p2cx;

import android.content.Context;
import android.content.Intent;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.Executor;

/** Beta routing: real call contracts decide, package names only constrain verified R8 exceptions. */
final class CaptureRouter {
    enum Status { READY, NO_MATCH, UNSUPPORTED, AMBIGUOUS }
    static final class Plan {
        final Status status;final String id,reason,key;final Executor executor;
        final CaptureOutput output;final CaptureCallback callback;final MemoryCapture memory;
        Plan(Status status,String id,String reason,String key,Executor executor,CaptureOutput output,CaptureCallback callback,MemoryCapture memory){this.status=status;this.id=id;this.reason=reason;this.key=key;this.executor=executor;this.output=output;this.callback=callback;this.memory=memory;}
    }
    private static final Map<String,String> successes=Collections.synchronizedMap(new LinkedHashMap<String,String>(32,.75f,true){@Override protected boolean removeEldestEntry(Map.Entry<String,String> entry){return size()>64;}});
    static Plan prepare(Context context,Method method,Object capture,Object[] args){
        return prepare(method,capture,args,context.getPackageName(),version(context),fingerprint(context));
    }
    static Plan prepare(Method method,Object capture,Object[] args,String pkg,String version,String identity){
        String key=identity+"|"+method.toGenericString();
        try{
            Class<?>[] types=method.getParameterTypes();
            if(capture==null||!method.getDeclaringClass().isInstance(capture))return reject(Status.UNSUPPORTED,"Capture receiver does not match method",key);
            if(method.getReturnType()!=void.class)return reject(Status.NO_MATCH,"Not a capture callback method",key);
            if(types.length==2&&types[0]==Executor.class&&MemoryCapture.supports(method)){
                if(args.length!=2||!(args[0] instanceof Executor)||args[1]==null)return reject(Status.UNSUPPORTED,"Missing memory capture arguments",key);
                try{Method format=capture.getClass().getMethod("getOutputFormat");if(format.getReturnType()==int.class&&(Integer)format.invoke(capture)!=0)return reject(Status.UNSUPPORTED,"Only verified JPEG ImageCapture output is enabled",key);}catch(NoSuchMethodException ignored){}
                MemoryCapture memory=new MemoryCapture(args[1]);
                return ready("camerax-jpeg-memory","Executor + ImageProxy success/error contracts",key,(Executor)args[0],null,null,memory);
            }
            if(types.length!=3||types[1]!=Executor.class)return reject(Status.NO_MATCH,"Not a known file capture signature",key);
            if(args.length!=3||args[0]==null||!(args[1] instanceof Executor)||args[2]==null)return reject(Status.UNSUPPORTED,"Missing file capture arguments",key);
            String special=args[2].getClass().getName();
            boolean verified=special.equals("j6.f")||special.equals("l6.s")||special.equals("q6.x")||special.equals("A4.M");
            if(verified){
                boolean match=verifiedR8(pkg,version,special);
                if(!match)return reject(Status.UNSUPPORTED,"R8 callback requires its verified app version",key);
            }else if(!standardCallback(args[2]))return reject(Status.AMBIGUOUS,"Saved/error callback contract is incomplete or ambiguous",key);
            CaptureOutput output=new CaptureOutput(args[0]);String kind=output.destinationKind();
            CaptureCallback callback=special.equals("q6.x")?Ghost173Callback.create(args[2],output):CaptureCallback.create(args[2],output);
            return ready((verified?"verified-r8-":"camerax-")+kind,verified?pkg+" "+version+" verified callback":"Unique saved/error callback + "+kind+" destination",key,(Executor)args[1],output,callback,null);
        }catch(Exception|LinkageError error){return reject(Status.UNSUPPORTED,error.getClass().getSimpleName()+": contract validation failed",key);}
    }
    private static Plan ready(String id,String reason,String key,Executor executor,CaptureOutput output,CaptureCallback callback,MemoryCapture memory){return new Plan(Status.READY,id,reason+(id.equals(successes.get(key))?"; previous success revalidated":""),key,executor,output,callback,memory);}
    private static Plan reject(Status status,String reason,String key){return new Plan(status,"original-camera",reason,key,null,null,null,null);}
    static void succeeded(Plan plan){if(plan!=null&&plan.status==Status.READY)successes.put(plan.key,plan.id);}
    static boolean verifiedR8(String pkg,String version,String callback){return callback.equals("j6.f")&&pkg.equals("com.phantom.ghostshift")&&version.equals("1.29")||callback.equals("l6.s")&&pkg.equals("com.phantom.ghostshift")&&version.equals("1.64")||callback.equals("q6.x")&&pkg.equals("com.phantom.ghostshift")&&version.equals("1.73")||callback.equals("A4.M")&&pkg.equals("com.mca.neraapp")&&version.equals("2691.1.0");}
    static void annotate(Intent picker,String id,String reason){picker.putExtra(RouteDiagnostics.ROUTE,id);picker.putExtra(RouteDiagnostics.REASON,reason);}
    static boolean standardCallback(Object callback){
        Set<String> saved=new HashSet<>(),errors=new HashSet<>();
        for(Method m:callback.getClass().getMethods()){
            Class<?>[] p=m.getParameterTypes();if(m.getReturnType()!=void.class||p.length!=1)continue;
            try{
                if(Throwable.class.isAssignableFrom(p[0])){p[0].getDeclaredConstructor(int.class,String.class,Throwable.class);errors.add(m.getName()+p[0].getName());}
                else{p[0].getDeclaredConstructor(android.net.Uri.class);saved.add(m.getName()+p[0].getName());}
            }catch(NoSuchMethodException ignored){}
        }
        return saved.size()==1&&errors.size()==1;
    }
    private static String version(Context context){try{return context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName;}catch(Exception e){return "unknown";}}
    static String fingerprint(Context context){
        try{var p=context.getPackageManager().getPackageInfo(context.getPackageName(),0);var a=context.getApplicationInfo();long version=android.os.Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;StringBuilder s=new StringBuilder(context.getPackageName()).append('|').append(version).append('|').append(p.lastUpdateTime);for(String path:paths(a)){java.io.File f=new java.io.File(path);s.append('|').append(path).append(':').append(f.length()).append(':').append(f.lastModified());}return s.toString();}catch(Exception e){return context.getPackageName()+"|uncached";}
    }
    private static List<String> paths(android.content.pm.ApplicationInfo app){List<String> paths=new ArrayList<>();paths.add(app.sourceDir);if(app.splitSourceDirs!=null)Collections.addAll(paths,app.splitSourceDirs);return paths;}
}

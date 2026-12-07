package com.phantom.p2cx;

final class RestartChecks {
    static void run(StringBuilder report) {
        for(String bad:new String[]{null,"","android","system","com.a;reboot","com.a\nreboot","com.a$(id)","com.a --user 0","com.a'","../com.a"}){
            if(AppRestart.validPackage(bad))throw new AssertionError("Unsafe identity accepted");
            try{AppRestart.command(bad,0);throw new AssertionError("Unsafe command accepted");}catch(IllegalArgumentException expected){}
        }
        String command=AppRestart.command("com.example.demo",10);
        if(!command.endsWith("am force-stop --user 10 com.example.demo")||!command.contains("$(id -u)"))throw new AssertionError("Wrong user/root guard");
        if(!AppRestart.details("com.example.demo").getDataString().equals("package:com.example.demo"))throw new AssertionError("Wrong settings destination");
        try{AppRestart.command("com.example.demo",-1);throw new AssertionError("Negative user");}catch(IllegalArgumentException expected){}
        report.append("Force-stop package validation, shell metacharacter rejection, current-user command, root UID guard and settings destination passed; no real apps stopped.\n");
    }
}

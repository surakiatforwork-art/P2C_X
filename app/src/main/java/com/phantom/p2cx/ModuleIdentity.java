package com.phantom.p2cx;

/** Namespace of this build, including its isolated Beta installation. */
final class ModuleIdentity {
    static final String APP_ID=BuildConfig.APPLICATION_ID;
    static final String IMAGE_AUTHORITY=APP_ID+".images";
    static String label(){return BuildConfig.BETA_CHANNEL?"P2C_X Beta":"P2C_X";}
    static boolean modulePackage(String name){return "com.phantom.p2cx".equals(name)||"com.phantom.p2cx.beta".equals(name);}
}

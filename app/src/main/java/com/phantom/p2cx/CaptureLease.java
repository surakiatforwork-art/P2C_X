package com.phantom.p2cx;

import android.os.SystemClock;

/** A single pending selection per target process across all enabled adapters. */
final class CaptureLease implements AutoCloseable {
    private static CaptureLease owner;
    private final long expires=SystemClock.elapsedRealtime()+600000;
    static synchronized CaptureLease acquire(){if(owner!=null&&SystemClock.elapsedRealtime()<owner.expires)return null;return owner=new CaptureLease();}
    boolean valid(){synchronized(CaptureLease.class){return owner==this&&SystemClock.elapsedRealtime()<expires;}}
    @Override public void close(){synchronized(CaptureLease.class){if(owner==this)owner=null;}}
}

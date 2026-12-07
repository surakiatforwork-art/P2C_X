package com.phantom.p2cx;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/** A result-scoped, UID-bound read capability for one confirmed JPEG. */
final class ImageTransfer {
    private static final String EXTRA = ModuleIdentity.APP_ID+".imageTransfer";
    private static final String DESCRIPTOR = ModuleIdentity.APP_ID+".SelectedImage";
    private static final int OPEN = IBinder.FIRST_CALL_TRANSACTION;

    static void attach(Context context, Intent result, String caller) throws Exception {
        if (caller == null || caller.isEmpty()) return;
        int uid = context.getPackageManager().getPackageUid(caller, 0);
        Bundle transport = new Bundle();
        transport.putBinder("read", token(context, result.getData(), uid));
        result.putExtra(EXTRA, transport);
    }

    static IBinder from(Intent result) {
        Bundle bundle = result == null ? null : result.getBundleExtra(EXTRA);
        return bundle == null ? null : bundle.getBinder("read");
    }

    static IBinder token(Context context, Uri uri, int uid) throws IOException {
        if (uri == null || !ModuleIdentity.IMAGE_AUTHORITY.equals(uri.getAuthority()) || uri.getPathSegments().size() != 1
            || !uri.getLastPathSegment().matches("[0-9a-fA-F-]{36}\\.jpg")) throw new IOException("Invalid selected image");
        File file = new File(context.getCacheDir(), uri.getLastPathSegment()).getCanonicalFile();
        if (!context.getCacheDir().getCanonicalFile().equals(file.getParentFile()) || !file.isFile()) throw new IOException("Selected image unavailable");
        return new Binder() {
            final long expires = SystemClock.elapsedRealtime() + 600000;
            boolean opened;
            @Override protected synchronized boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws android.os.RemoteException {
                if (code != OPEN) return super.onTransact(code, data, reply, flags);
                data.enforceInterface(DESCRIPTOR);
                if (Binder.getCallingUid() != uid) throw new SecurityException("Selected image belongs to a different caller");
                if (opened || SystemClock.elapsedRealtime() > expires) throw new SecurityException("Selected image capability expired or already used");
                try (ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) {
                    opened = true;
                    reply.writeNoException(); descriptor.writeToParcel(reply, 0);
                    return true;
                } catch (IOException e) { throw new IllegalStateException("Selected image unavailable", e); }
            }
        };
    }

    static InputStream open(Context context, Uri uri, IBinder token) throws IOException {
        if (token == null) return context.getContentResolver().openInputStream(uri);
        // Only a read descriptor crosses Binder; JPEG bytes never enter an Intent/transaction.
        Parcel request = Parcel.obtain(), response = Parcel.obtain();
        try {
            request.writeInterfaceToken(DESCRIPTOR);
            if (!token.transact(OPEN, request, response, 0)) throw new IOException("Selected image transfer unsupported");
            response.readException();
            return new ParcelFileDescriptor.AutoCloseInputStream(ParcelFileDescriptor.CREATOR.createFromParcel(response));
        } catch (android.os.RemoteException | RuntimeException e) { throw new IOException("Cannot open selected image transfer", e); }
        finally { request.recycle(); response.recycle(); }
    }
}

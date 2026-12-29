package com.mowtiie.dearest.backup;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * One file, opened exactly as asked. Like some storage apps, and unlike a plain file address, it
 * keeps the old content when asked only to write.
 */
public class KeepingProvider extends ContentProvider {

    public static final Uri URI = Uri.parse("content://com.mowtiie.dearest.test.keeping/file");

    @Override
    public ParcelFileDescriptor openFile(@NonNull Uri uri, @NonNull String mode)
            throws FileNotFoundException {
        File file = new File(getContext().getCacheDir(), "kept");
        return ParcelFileDescriptor.open(file,
                ParcelFileDescriptor.parseMode(mode) | ParcelFileDescriptor.MODE_CREATE);
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(@NonNull Uri uri) { return null; }
    @Override public Cursor query(@NonNull Uri uri, String[] projection, String selection,
                                  String[] args, String order) { return null; }
    @Override public Uri insert(@NonNull Uri uri, ContentValues values) { return null; }
    @Override public int delete(@NonNull Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(@NonNull Uri uri, ContentValues values, String selection,
                                String[] args) { return 0; }
}

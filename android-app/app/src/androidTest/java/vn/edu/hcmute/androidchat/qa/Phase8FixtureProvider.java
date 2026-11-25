package vn.edu.hcmute.androidchat.qa;

import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;

/** Test APK only: four exact synthetic assets, no storage permissions or path traversal. */
public final class Phase8FixtureProvider extends ContentProvider {
    public static final String AUTHORITY = "vn.edu.hcmute.androidchat.test.phase8.fixtures";
    public static final Map<String,String> TYPES;
    static {
        Map<String,String> types = new LinkedHashMap<>();
        types.put("QA7_test_image.jpg", "image/jpeg"); types.put("QA7_test_image.png", "image/png");
        types.put("QA7_test_document.pdf", "application/pdf"); types.put("QA7_test_document.txt", "text/plain");
        TYPES = Collections.unmodifiableMap(types);
    }
    public static Uri uri(String name) { return Uri.parse("content://"+AUTHORITY+"/fixture/"+name); }
    public boolean onCreate() { return true; }
    private String name(Uri uri) {
        if (!AUTHORITY.equals(uri.getAuthority()) || uri.getPathSegments().size()!=2 ||
            !"fixture".equals(uri.getPathSegments().get(0)) || !TYPES.containsKey(uri.getLastPathSegment()) ||
            uri.getQuery()!=null || uri.getFragment()!=null) throw new IllegalArgumentException("Not a QA fixture");
        return uri.getLastPathSegment();
    }
    public String getType(Uri uri) { return TYPES.get(name(uri)); }
    public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order) {
        if(selection!=null || args!=null || order!=null) throw new IllegalArgumentException("No query arguments");
        String filename=name(uri);
        String[] columns=projection!=null?projection:new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        long size;
        try(InputStream input=getContext().getAssets().open("phase8/"+filename)) {
            size=0; byte[] buffer=new byte[4096]; int count;
            while((count=input.read(buffer))!=-1) size+=count;
        } catch(IOException e) { throw new IllegalStateException("Missing QA asset",e); }
        Object[] row=new Object[columns.length];
        for(int i=0;i<columns.length;i++) {
            if(OpenableColumns.DISPLAY_NAME.equals(columns[i])) row[i]=filename;
            if(OpenableColumns.SIZE.equals(columns[i])) row[i]=size;
        }
        MatrixCursor cursor=new MatrixCursor(columns); cursor.addRow(row); return cursor;
    }
    public AssetFileDescriptor openAssetFile(Uri uri,String mode) throws FileNotFoundException {
        if(!"r".equals(mode)) throw new SecurityException("Read only");
        String filename=name(uri);
        try {
            ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();
            new Thread(() -> {
                try(OutputStream output=new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]);
                    InputStream input=getContext().getAssets().open("phase8/"+filename)) {
                    byte[] buffer=new byte[4096]; int count;
                    while((count=input.read(buffer))!=-1) output.write(buffer,0,count);
                } catch(IOException expectedEarlyClose) { /* inspect() closes without consuming. */ }
            },"QA-fixture-pipe").start();
            return new AssetFileDescriptor(pipe[0],0,AssetFileDescriptor.UNKNOWN_LENGTH);
        } catch(IOException e) { throw new FileNotFoundException("QA pipe unavailable"); }
    }
    public Uri insert(Uri uri,ContentValues values) { throw new SecurityException("Read only"); }
    public int delete(Uri uri,String where,String[] args) { throw new SecurityException("Read only"); }
    public int update(Uri uri,ContentValues values,String where,String[] args) { throw new SecurityException("Read only"); }
}

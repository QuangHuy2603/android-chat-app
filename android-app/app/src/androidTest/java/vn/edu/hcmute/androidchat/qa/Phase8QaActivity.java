package vn.edu.hcmute.androidchat.qa;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

/** Independent QA test-APK caller; no personal app contents are accessed. */
public final class Phase8QaActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        TextView text=new TextView(this); text.setText("Phase 8 - synthetic QA fixtures only"); setContentView(text);
        String operation=getIntent().getStringExtra("operation");
        if("grant".equals(operation) || "cleanup".equals(operation)) {
            for(String name:Phase8FixtureProvider.TYPES.keySet()) {
                Uri uri=Phase8FixtureProvider.uri(name);
                if("grant".equals(operation)) grantUriPermission("vn.edu.hcmute.androidchat",uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                else revokeUriPermission("vn.edu.hcmute.androidchat",uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            Log.i("Phase8QA","Four exact temporary QA URI grants: "+operation); finish();
        } else if("picker".equals(operation) && state==null) {
            Intent request=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            request.addCategory(Intent.CATEGORY_OPENABLE); request.setType("*/*");
            request.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","text/plain"});
            request.putExtra("android.provider.extra.INITIAL_URI",Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload%2FAndroidChat_QA_Phase7_20261116"));
            Log.i("Phase8QA","Independent caller="+getPackageName()+" action="+request.getAction()+" mime="+request.getType()+" categories="+request.getCategories());
            startActivityForResult(request,8);
        }
    }
    @Override public void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        Log.i("Phase8QA","Independent picker result="+result+" uriReturned="+(data!=null && data.getData()!=null)); finish();
    }
}

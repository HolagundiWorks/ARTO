package local.dashboard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.FutureTask;

/**
 * Takes the notes, plans and site measurements that ARLU held until it became only a launcher. What is here already is
 * never changed: only what is missing is added. Only apps signed with the same key are answered.
 */
public final class HandoverProvider extends ContentProvider {
    /** `method` is the store and `key` what is in it: a text or a yes-or-no under "value". */
    @Override public Bundle call(String method,String key,Bundle extras) {
        Context context=getContext();
        if(context.getPackageManager().checkSignatures(Binder.getCallingUid(),Process.myUid())!=PackageManager.SIGNATURE_MATCH) throw new SecurityException("Not ARLU");
        if(!java.util.Arrays.asList("notes",SiteStore.NAME,"personal-dashboard").contains(method) || key==null || extras==null) throw new IllegalArgumentException("Unknown store");
        Object value=extras.get("value");
        // On the main thread, where the screens write to the same stores.
        FutureTask<Boolean> task=new FutureTask<>(()->{ boolean done=add(Vault.open(context,method),key,value); Host host=App.host; if(done && host!=null) { host.noteChanged(""); host.planChanged(); } return done; });
        new Handler(Looper.getMainLooper()).post(task); Bundle answer=new Bundle();
        try { answer.putBoolean("done",task.get()); } catch(java.util.concurrent.ExecutionException | InterruptedException error) { android.util.Log.w(App.NAME,"Could not take "+method,error); answer.putBoolean("done",false); }
        return answer;
    }

    private static boolean add(SharedPreferences store,String key,Object value) throws JSONException {
        if(value instanceof Boolean) return store.contains(key) || store.edit().putBoolean(key,(Boolean)value).commit();
        if(!(value instanceof String)) return false;
        if(!store.contains(key)) return store.edit().putString(key,(String)value).commit();
        // The lists are joined; anything else that is here already stays.
        return !((String)value).startsWith("[") || store.edit().putString(key,join(store.getString(key,"[]"),(String)value)).commit();
    }
    /** The list as it is, followed by those of the others that it does not have. */
    static String join(String here,String others) throws JSONException {
        JSONArray all=new JSONArray(here),more=new JSONArray(others); Set<String> known=new HashSet<>();
        for(int i=0;i<all.length();i++) { JSONObject one=all.optJSONObject(i); if(one!=null) known.add(one.optString("id")); }
        for(int i=0;i<more.length();i++) { JSONObject one=more.optJSONObject(i); if(one!=null && known.add(one.optString("id"))) all.put(one); }
        return all.toString();
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri,String[] columns,String where,String[] values,String order) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri,ContentValues values) { return null; }
    @Override public int delete(Uri uri,String where,String[] values) { return 0; }
    @Override public int update(Uri uri,ContentValues values,String where,String[] args) { return 0; }
}

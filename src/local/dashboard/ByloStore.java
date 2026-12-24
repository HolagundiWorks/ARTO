package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Bye-law projects, each as what was typed into it. Answers are never stored: they are worked out again by the rules of the version in use. */
final class ByloStore {
    /** Its name, for the backup too. */
    static final String NAME="bylo";
    private static final String PROJECT="project-";
    /** Longest text a field takes. */
    static final int MOST=120;

    static final class Project {
        final String id; long changed; final Map<String,String> values=new TreeMap<>();
        Project(String id) { this.id=id; }
        String name() { String name=values.get("name"); return name==null || name.trim().isEmpty()?"Untitled project":name.trim(); }
        /** Nothing but the authority, which a new project takes from the last one. */
        boolean blank() { for(Map.Entry<String,String> one:values.entrySet()) if(!one.getKey().equals("authority") && !one.getValue().trim().isEmpty()) return false; return true; }
    }

    private final SharedPreferences data;
    ByloStore(Context context) { data=Vault.open(context,NAME); }

    /** Last changed first. One that is damaged is passed over, kept, and hides no other. */
    List<Project> all() {
        List<Project> all=new ArrayList<>();
        for(Map.Entry<String,?> one:data.getAll().entrySet()) if(one.getKey().startsWith(PROJECT)) try {
            JSONObject from=new JSONObject((String)one.getValue()),values=from.getJSONObject("values"); Project project=new Project(one.getKey().substring(PROJECT.length())); project.changed=from.getLong("changed");
            for(Iterator<String> keys=values.keys();keys.hasNext();) { String key=keys.next(); project.values.put(key,values.getString(key)); }
            all.add(project);
        } catch(JSONException | ClassCastException error) { Log.w(App.NAME,"Could not read a bye-law project",error); }
        all.sort((a,b)->Long.compare(b.changed,a.changed)); return all;
    }
    Project begin() { Project made=new Project(UUID.randomUUID().toString()); String last=data.getString("authority",""); if(ByloForm.authority(last)!=null) made.values.put("authority",last); return made; }
    Project copy(Project from) { Project made=new Project(UUID.randomUUID().toString()); made.values.putAll(from.values); String name=from.name()+" copy"; made.values.put("name",name.length()>MOST?name.substring(0,MOST):name); save(made); return made; }

    void save(Project project) {
        project.changed=System.currentTimeMillis(); SharedPreferences.Editor edit=data.edit(); String authority=project.values.get("authority"); if(authority!=null) edit.putString("authority",authority);
        if(project.blank()) { edit.remove(PROJECT+project.id).apply(); return; }
        try { edit.putString(PROJECT+project.id,new JSONObject().put("changed",project.changed).put("values",new JSONObject(project.values)).toString()).apply(); }
        catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    void delete(Project project) { data.edit().remove(PROJECT+project.id).apply(); }
}

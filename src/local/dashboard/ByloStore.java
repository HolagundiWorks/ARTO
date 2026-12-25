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
        final String id; long changed; /** The project of the practice it is kept in, by its id in the Directory; empty if in none. */ String of=""; final Map<String,String> values=new TreeMap<>();
        Project(String id) { this.id=id; }
        String name() { String name=values.get("name"); return name==null || name.trim().isEmpty()?"Untitled project":name.trim(); }
        /** Nothing but the authority, which a new project takes from the last one. */
        boolean blank() { for(Map.Entry<String,String> one:values.entrySet()) if(!one.getKey().equals("authority") && !one.getValue().trim().isEmpty()) return false; return true; }
    }

    /** What is being tried in Tools. It is remembered, and is not among the saved ones until it is saved by a name. */
    private static final String DRAFT="draft";
    static final String UNNAMED="Bye-laws check";
    static boolean draft(Project project) { return project.id.equals(DRAFT); }
    Project draft() {
        Project draft=new Project(DRAFT); try { JSONObject values=new JSONObject(data.getString(DRAFT,"{}")); for(Iterator<String> keys=values.keys();keys.hasNext();) { String key=keys.next(); draft.values.put(key,values.getString(key)); } }
        catch(JSONException | ClassCastException error) { Log.w(App.NAME,"Could not read the bye-laws on trial",error); }
        if(draft.values.isEmpty()) draft.values.putAll(begin().values); draft.values.put("name",UNNAMED); return draft;
    }
    /** Keeps what was tried by a name, and leaves Tools with an empty form. */
    Project keep(Project draft,String name,String of) { Project made=new Project(UUID.randomUUID().toString()); made.values.putAll(draft.values); made.values.put("name",name); made.of=of; save(made); data.edit().remove(DRAFT).apply(); return made; }
    /** Those of a project of the practice. */
    List<Project> of(String project) { List<Project> found=all(); found.removeIf(one->!one.of.equals(project)); return found; }

    private final SharedPreferences data;
    ByloStore(Context context) { data=Vault.open(context,NAME); }

    /** Last changed first. One that is damaged is passed over, kept, and hides no other. */
    List<Project> all() {
        List<Project> all=new ArrayList<>();
        for(Map.Entry<String,?> one:data.getAll().entrySet()) if(one.getKey().startsWith(PROJECT)) try {
            JSONObject from=new JSONObject((String)one.getValue()),values=from.getJSONObject("values"); Project project=new Project(one.getKey().substring(PROJECT.length())); project.changed=from.getLong("changed"); project.of=from.optString("of");
            for(Iterator<String> keys=values.keys();keys.hasNext();) { String key=keys.next(); project.values.put(key,values.getString(key)); }
            all.add(project);
        } catch(JSONException | ClassCastException error) { Log.w(App.NAME,"Could not read a bye-law project",error); }
        all.sort((a,b)->Long.compare(b.changed,a.changed)); return all;
    }
    Project begin() { Project made=new Project(UUID.randomUUID().toString()); String last=data.getString("authority",""); if(ByloForm.authority(last)!=null) made.values.put("authority",last); return made; }
    Project copy(Project from) { Project made=new Project(UUID.randomUUID().toString()); made.values.putAll(from.values); made.of=from.of; String name=from.name()+" copy"; made.values.put("name",name.length()>MOST?name.substring(0,MOST):name); save(made); return made; }

    void save(Project project) {
        project.changed=System.currentTimeMillis(); SharedPreferences.Editor edit=data.edit(); String authority=project.values.get("authority"); if(authority!=null) edit.putString("authority",authority);
        if(draft(project)) { edit.putString(DRAFT,new JSONObject(project.values).toString()).apply(); return; }
        if(project.blank()) { edit.remove(PROJECT+project.id).apply(); return; }
        try { edit.putString(PROJECT+project.id,new JSONObject().put("changed",project.changed).put("of",project.of).put("values",new JSONObject(project.values)).toString()).apply(); }
        catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    void delete(Project project) { data.edit().remove(PROJECT+project.id).apply(); }
}

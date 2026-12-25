package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The minutes, site visits and snag lists of every project. Their photos are files of their own: see Photos. */
final class ReportStore {
    /** Its name, for the backup too. */
    static final String NAME="reports";
    private static final String ONE="report-",SNAGS="snags-";
    private final Context context; private final SharedPreferences data;
    ReportStore(Context context) { this.context=context; data=Vault.open(context,NAME); }

    static String fresh() { return UUID.randomUUID().toString(); }
    /** Not stored until saved. */
    Report begin(String project,Report.Kind kind) { return new Report(kind==Report.Kind.SNAGS?SNAGS+project:fresh(),project,kind,System.currentTimeMillis()); }
    /** A project has one list of snags. */
    Report snags(String project) { Report found=find(SNAGS+project); return found==null?begin(project,Report.Kind.SNAGS):found; }

    /** Of a project, newest first. One that is damaged is passed over, kept, and hides no other. */
    List<Report> all(String project,Report.Kind kind) { List<Report> found=all(); found.removeIf(one->one.kind!=kind || !one.project.equals(project)); return found; }
    List<Report> all() {
        List<Report> all=new ArrayList<>();
        for(Map.Entry<String,?> one:data.getAll().entrySet()) if(one.getKey().startsWith(ONE)) { Report read=read(one.getKey().substring(ONE.length()),one.getValue()); if(read!=null) all.add(read); }
        all.sort((a,b)->Long.compare(b.at,a.at)); return all;
    }
    Report find(String id) { return read(id,data.getString(ONE+id,null)); }
    /** The minutes of a meeting in the schedule, or null. */
    Report minutes(String meeting) { for(Report one:all()) if(one.get("meeting").equals(meeting)) return one; return null; }

    private static Report read(String id,Object text) {
        if(text==null) return null;
        try {
            JSONObject from=new JSONObject((String)text),facts=from.getJSONObject("facts"); Report made=new Report(id,from.getString("project"),Report.Kind.valueOf(from.getString("kind")),from.getLong("at"));
            for(Iterator<String> keys=facts.keys();keys.hasNext();) { String key=keys.next(); made.facts.put(key,facts.getString(key)); }
            JSONArray people=from.getJSONArray("people"),items=from.getJSONArray("items"); for(int i=0;i<people.length();i++) made.people.add(people.getString(i));
            for(int i=0;i<items.length();i++) {
                JSONObject one=items.getJSONObject(i); Report.Item item=new Report.Item(one.getString("id"),Report.Part.valueOf(one.getString("part")),one.getLong("made"));
                item.text=one.optString("text"); item.who=one.optString("who"); item.room=one.optString("room"); item.due=one.optString("due"); item.task=one.optString("task"); item.grade=one.optString("grade"); item.office=one.optString("office"); item.closed=one.optLong("closed");
                JSONArray photos=one.optJSONArray("photos"); if(photos!=null) for(int p=0;p<photos.length();p++) { JSONObject photo=photos.getJSONObject(p); Report.Photo taken=new Report.Photo(photo.getString("id"),photo.optLong("at"),photo.optString("place"),photo.optInt("near")); taken.marks=photo.optString("marks"); item.photos.add(taken); }
                made.items.add(item);
            }
            return made;
        } catch(JSONException | ClassCastException | IllegalArgumentException error) { Log.w(App.NAME,"Could not read a report",error); return null; }
    }
    /** What was ticked among the tasks is finished in the minutes as well. One taken away there stays here as it was. */
    void settle(Report minutes,PersonalData tasks) {
        if(minutes.kind!=Report.Kind.MINUTES) return; java.util.Set<String> there=new java.util.HashSet<>(); for(PersonalData.Entry one:tasks.tasks()) there.add(one.id); for(PersonalData.Entry one:tasks.followUps()) there.add(one.id); boolean changed=false;
        for(Report.Item one:minutes.items) if(there.contains(one.task)) { boolean done=tasks.done(one.task); if(done!=(one.closed!=0)) { one.closed=done?System.currentTimeMillis():0; changed=true; } } if(changed) save(minutes);
    }
    void save(Report report) {
        try {
            JSONArray items=new JSONArray();
            for(Report.Item one:report.items) {
                JSONArray photos=new JSONArray(); for(Report.Photo photo:one.photos) photos.put(new JSONObject().put("id",photo.id).put("at",photo.at).put("place",photo.place).put("near",photo.near).put("marks",photo.marks));
                items.put(new JSONObject().put("id",one.id).put("part",one.part.name()).put("made",one.made).put("text",one.text).put("who",one.who).put("room",one.room).put("due",one.due).put("task",one.task).put("grade",one.grade).put("office",one.office).put("closed",one.closed).put("photos",photos));
            }
            data.edit().putString(ONE+report.id,new JSONObject().put("project",report.project).put("kind",report.kind.name()).put("at",report.at).put("facts",new JSONObject(report.facts)).put("people",new JSONArray(report.people)).put("items",items).toString()).apply();
        } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    void delete(Report report) { for(Report.Item one:report.items) for(Report.Photo photo:one.photos) Photos.delete(context,photo.id); data.edit().remove(ONE+report.id).apply(); }
    /** All that is kept of a project, photos too. */
    List<Report> of(String project) { List<Report> found=all(); found.removeIf(one->!one.project.equals(project)); return found; }
}

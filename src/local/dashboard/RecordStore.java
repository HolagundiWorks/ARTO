package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The records of every project, encrypted like the rest. A project's tasks stand among all tasks too. */
final class RecordStore {
    /** Its name, for the backup too. */
    static final String NAME="records";
    private static final String ONE="record-";
    private final SharedPreferences data; private final PersonalData tasks; private final Directory directory;
    RecordStore(Context context) { data=Vault.open(context,NAME); tasks=new PersonalData(context); directory=new Directory(context); }

    /** Not stored until saved. */
    Record begin(String project,Record.Kind kind) { return new Record(kind.single()?kind.name()+"-"+project:ReportStore.fresh(),project,kind,System.currentTimeMillis()); }
    /** The one of a kind that a project has one of. */
    Record single(String project,Record.Kind kind) { Record found=find(kind.name()+"-"+project); return found==null?begin(project,kind):found; }

    /** As the lists show them. One that is damaged is passed over, kept, and hides no other. */
    List<Record> all() { List<Record> all=new ArrayList<>(); for(Map.Entry<String,?> one:data.getAll().entrySet()) if(one.getKey().startsWith(ONE)) { Record read=read(one.getKey().substring(ONE.length()),one.getValue()); if(read!=null) all.add(read); } all.sort(RecordStore::order); return all; }
    List<Record> of(String project) { List<Record> found=all(); found.removeIf(one->!one.project.equals(project)); return found; }
    static List<Record> only(List<Record> from,Record.Kind kind) { List<Record> found=new ArrayList<>(from); found.removeIf(one->one.kind!=kind); return found; }
    Record find(String id) { return read(id,data.getString(ONE+id,null)); }
    /** What still has to be done first; among those by the number, the day it is due or was, and when it was made. */
    static int order(Record a,Record b) {
        if(a.kind!=b.kind) return a.kind.compareTo(b.kind); if(a.over()!=b.over() && a.kind!=Record.Kind.DRAWING && a.kind!=Record.Kind.LETTER) return a.over()?1:-1;
        if(a.kind==Record.Kind.DRAWING || a.kind==Record.Kind.LEVEL) { int by=(a.get("number")+a.title).compareToIgnoreCase(b.get("number")+b.title); return a.kind==Record.Kind.LEVEL || by==0?Long.compare(a.made,b.made):by; }
        if(a.kind==Record.Kind.DAILY || a.kind==Record.Kind.TIME || a.kind==Record.Kind.LETTER) { int by=b.get("date").compareTo(a.get("date")); return by!=0?by:Long.compare(b.made,a.made); }
        String one=a.get(a.kind==Record.Kind.ACTIVITY?"start":"due"),two=b.get(b.kind==Record.Kind.ACTIVITY?"start":"due"); int by=(one.isEmpty()?"9":one).compareTo(two.isEmpty()?"9":two); return by!=0?by:Long.compare(a.made,b.made);
    }

    private static Record read(String id,Object text) {
        if(text==null) return null;
        try {
            JSONObject from=new JSONObject((String)text); Record made=new Record(id,from.getString("project"),Record.Kind.valueOf(from.getString("kind")),from.getLong("made")); made.title=from.optString("title");
            // A step that is no longer known falls back to the first, rather than losing the record.
            String status=from.optString("status"); if(made.kind.statuses().contains(status)) made.status=status; facts(from.getJSONObject("facts"),made.facts); JSONArray lines=from.getJSONArray("lines"),steps=from.getJSONArray("history");
            for(int i=0;i<lines.length();i++) { Map<String,String> one=new LinkedHashMap<>(); facts(lines.getJSONObject(i),one); made.lines.add(one); } for(int i=0;i<steps.length();i++) made.history.add(new String[]{steps.getJSONArray(i).getString(0),steps.getJSONArray(i).getString(1)}); return made;
        } catch(JSONException | ClassCastException | IllegalArgumentException error) { Log.w(App.NAME,"Could not read a record",error); return null; }
    }
    private static void facts(JSONObject from,Map<String,String> into) throws JSONException { for(Iterator<String> keys=from.keys();keys.hasNext();) { String key=keys.next(); into.put(key,from.getString(key)); } }
    void save(Record one) {
        try {
            JSONArray lines=new JSONArray(),steps=new JSONArray(); for(Map<String,String> line:one.lines) lines.put(new JSONObject(line)); for(String[] step:one.history) steps.put(new JSONArray().put(step[0]).put(step[1]));
            data.edit().putString(ONE+one.id,new JSONObject().put("project",one.project).put("kind",one.kind.name()).put("made",one.made).put("title",one.title).put("status",one.status).put("facts",new JSONObject(one.facts)).put("lines",lines).put("history",steps).toString()).apply();
        } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
        if(one.kind==Record.Kind.TASK) { Directory.Entry of=directory.find(Directory.Kind.PROJECT,one.project); String words=one.task(of==null?"":of.name()); if(one.mine()) { tasks.removeFollowUp(one.id); tasks.task(one.id,words); } else { tasks.removeTask(one.id); tasks.followUp(one.id,words); } tasks.done(one.id,one.over()); }
    }
    void delete(Record one) { if(one.kind==Record.Kind.TASK) { tasks.removeTask(one.id); tasks.removeFollowUp(one.id); } data.edit().remove(ONE+one.id).apply(); }
    /** What was ticked among all tasks is done in its project as well. One taken away there stays here as it was. */
    void settle(List<Record> all) {
        java.util.Set<String> there=new java.util.HashSet<>(); for(PersonalData.Entry one:tasks.tasks()) there.add(one.id); for(PersonalData.Entry one:tasks.followUps()) there.add(one.id);
        for(Record one:all) if(one.kind==Record.Kind.TASK && there.contains(one.id) && tasks.done(one.id)!=one.over()) { one.step(one.over()?"To do":"Done",System.currentTimeMillis(),LocalDate.now(PersonalData.HOSPET)); save(one); }
    }
    /** Every room of a project, for the snags. */
    List<String> rooms(String project) { List<String> found=new ArrayList<>(); for(Record one:only(of(project),Record.Kind.LEVEL)) for(Map<String,String> room:one.lines) { String name=room.getOrDefault("name",""); if(!name.isEmpty() && !found.contains(name)) found.add(name); } return found; }
}

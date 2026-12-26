package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** The projects of the practice, and the clients and contractors they are done for and with. */
final class Directory {
    /** Its name, for the backup too. */
    static final String NAME="directory";
    static final String[] STAGES={"Enquiry","Design","Approvals","Construction","Handover","Completed"};

    enum Kind {
        PROJECT("project","Projects"), CLIENT("client","Clients"), CONTRACTOR("contractor","Contractors"), CONSULTANT("consultant","Consultants");
        final String one,many;
        Kind(String one,String many) { this.one=one; this.many=many; }
    }
    /** One of any kind: its name and what else is known of it. A project's client is under "client"; its contractors and consultants are in `with`. */
    static final class Entry {
        final String id; final Kind kind; final Map<String,String> facts=new LinkedHashMap<>(); final List<String> with=new ArrayList<>();
        Entry(String id,Kind kind) { this.id=id; this.kind=kind; }
        String get(String fact) { return facts.getOrDefault(fact,""); }
        String name() { return get("name"); }
    }

    private final SharedPreferences data;
    Directory(Context context) { data=Vault.open(context,NAME); }

    Entry begin(Kind kind,String name) { Entry made=new Entry(UUID.randomUUID().toString(),kind); made.facts.put("name",name); if(kind==Kind.PROJECT) made.facts.put("stage",STAGES[0]); return made; }

    /** By name, finished projects after the others. One that is damaged is passed over, kept, and hides no other. */
    List<Entry> all(Kind kind) {
        List<Entry> all=new ArrayList<>();
        for(Map.Entry<String,?> one:data.getAll().entrySet()) if(one.getKey().startsWith(kind.one+"-")) try { all.add(read(one.getKey().substring(kind.one.length()+1),kind,(String)one.getValue())); }
        catch(JSONException | ClassCastException error) { Log.w(App.NAME,"Could not read a "+kind.one,error); }
        Collections.sort(all,(a,b)->{ int done=Boolean.compare(a.get("stage").equals("Completed"),b.get("stage").equals("Completed")); return done!=0?done:a.name().toLowerCase(Locale.ROOT).compareTo(b.name().toLowerCase(Locale.ROOT)); });
        return all;
    }
    private static Entry read(String id,Kind kind,String text) throws JSONException {
        JSONObject from=new JSONObject(text),facts=from.getJSONObject("facts"); Entry entry=new Entry(id,kind);
        for(java.util.Iterator<String> keys=facts.keys();keys.hasNext();) { String key=keys.next(); entry.facts.put(key,facts.getString(key)); }
        JSONArray with=from.optJSONArray("with"); if(with!=null) for(int i=0;i<with.length();i++) entry.with.add(with.getString(i)); return entry;
    }
    /** The one with this id, or null. */
    Entry find(Kind kind,String id) {
        String text=id.isEmpty()?null:data.getString(kind.one+"-"+id,null); if(text==null) return null;
        try { return read(id,kind,text); } catch(JSONException error) { Log.w(App.NAME,"Could not read a "+kind.one,error); return null; }
    }
    void save(Entry entry) { data.edit().putString(entry.kind.one+"-"+entry.id,write(entry)).apply(); }
    private static String write(Entry entry) {
        try { return new JSONObject().put("facts",new JSONObject(entry.facts)).put("with",new JSONArray(entry.with)).toString(); } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    /** Takes it away, out of the projects it is in too. */
    void delete(Entry entry) {
        SharedPreferences.Editor edit=data.edit().remove(entry.kind.one+"-"+entry.id);
        for(Entry project:projects(entry)) { if(entry.kind==Kind.CLIENT) project.facts.remove("client"); else project.with.remove(entry.id); edit.putString(project.kind.one+"-"+project.id,write(project)); }
        edit.apply();
    }
    /** The projects of a client or contractor. */
    List<Entry> projects(Entry of) {
        List<Entry> found=new ArrayList<>(); if(of.kind!=Kind.PROJECT) for(Entry project:all(Kind.PROJECT)) if(of.kind==Kind.CLIENT?project.get("client").equals(of.id):project.with.contains(of.id)) found.add(project); return found;
    }
    /** The contractors and consultants of a project. */
    List<Entry> with(Entry project) { List<Entry> found=new ArrayList<>(); for(Kind kind:new Kind[]{Kind.CONTRACTOR,Kind.CONSULTANT}) for(String id:project.with) { Entry one=find(kind,id); if(one!=null) found.add(one); } return found; }
    /** What is wrong with what was typed for a fact of the profile, or nothing. */
    static String wrong(String fact,String typed) {
        if(typed.isEmpty()) return ""; switch(fact) {
            case "phone": case "company-phone": return phone(typed);
            case "email": return typed.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")?"":"Enter an email address";
            case "website": return typed.matches("(?i)(https?://)?[^\\s/]+\\.[^\\s]{2,}")?"":"Enter a website such as example.com";
            case "gstin": return typed.matches("(?i)\\d{2}[A-Z]{5}\\d{4}[A-Z][A-Z\\d]Z[A-Z\\d]")?"":"A GSTIN has 15 letters and digits, such as 29ABCDE1234F1Z5";
            default: return ""; }
    }
    /** What is wrong with a phone number, or nothing. */
    static String phone(String typed) { String digits=typed.replaceAll("\\D",""); return typed.isEmpty() || typed.matches("\\+?[0-9 ()]+") && digits.length()>=6 && digits.length()<=15?"":"Enter a phone number, such as +91 98765 43210"; }
}

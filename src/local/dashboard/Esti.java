package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Keeps this phone and Esti, the office's desktop software, alike. Work on site goes up: tasks, drawings, snags, visits, the
 * daily log and the rest, and measured running bills. The frozen agreements, what was billed and the office's answers come
 * down. Only projects joined to one in Esti take part. Fees, contacts and photos stay on the phone.
 */
final class Esti {
    static final String BILL="BILL", SNAG="SNAG", /** The project in Esti, among the facts of one here. */ FACT="esti";
    private static final String NAME="esti", ONE="r-", OUT="bill-";
    private static final long OFTEN=60_000, PROJECTS=300_000;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static boolean busy; private static long last,read; private static EstiLink link;
    private Esti() { }

    static SharedPreferences store(Context context) { return Vault.open(context,NAME); }
    static boolean on(Context context) { return !store(context).getString("fingerprint","").isEmpty(); }
    static String about(Context context) { SharedPreferences data=store(context); if(!on(context)) return "Bills and site records, with the office"; String wrong=data.getString("wrong",""); long at=data.getLong("synced",0); return !wrong.isEmpty()?wrong:at==0?"Connected":"Synced "+java.time.format.DateTimeFormatter.ofPattern("d MMM, h:mm a",java.util.Locale.ENGLISH).format(java.time.Instant.ofEpochMilli(at).atZone(PersonalData.HOSPET)); }

    /** A server that was compared and signed in to. What was exchanged with another does not hold for it. */
    static void join(Context context,String host,int port,String user,String password,String fingerprint) {
        SharedPreferences data=store(context); SharedPreferences.Editor edit=data.edit(); if(!data.getString("known","").equals(fingerprint)) { for(String key:data.getAll().keySet()) if(key.startsWith(ONE) || key.startsWith(OUT)) edit.remove(key); edit.remove("since").remove("projects"); }
        edit.putString("host",host).putInt("port",port).putString("user",user).putString("password",password).putString("fingerprint",fingerprint).putString("known",fingerprint).remove("wrong").apply(); link=null; read=0;
    }
    static void leave(Context context) { store(context).edit().remove("fingerprint").remove("host").remove("port").remove("user").remove("password").remove("wrong").apply(); link=null; }

    // What the office has

    static List<JSONObject> projects(Context context) { return list(array(store(context).getString("projects","[]"))); }
    static JSONObject project(Context context,String id) { for(JSONObject one:projects(context)) if(one.optString("Id").equals(id)) return one; return null; }
    static String name(JSONObject project) { String number=text(project,"Number"); return (number.isEmpty()?"":number+" · ")+text(project,"Name"); }
    static List<JSONObject> list(JSONArray from) { List<JSONObject> all=new ArrayList<>(); if(from!=null) for(int i=0;i<from.length();i++) { JSONObject one=from.optJSONObject(i); if(one!=null) all.add(one); } return all; }
    private static JSONArray array(String text) { try { return new JSONArray(text); } catch(JSONException damaged) { return new JSONArray(); } }
    static String text(JSONObject from,String field) { return from.isNull(field)?"":from.optString(field); }
    static BigDecimal number(JSONObject from,String field) { try { return from.isNull(field)?null:new BigDecimal(from.optString(field)); } catch(NumberFormatException damaged) { return null; } }

    /** Whether a rate list or its measurements came from Esti. */
    static boolean of(SiteFile file) { return file.get("contract").startsWith("esti-"); }
    /** The agreement that is now in force for these measurements; null if there is none. */
    static JSONObject agreement(Context context,SiteFile file) { if(!of(file)) return null; JSONObject project=project(context,file.get("id").replaceFirst("^esti-","")); if(project!=null) for(JSONObject one:list(project.optJSONArray("Agreements"))) if(text(one,"Contractor").equalsIgnoreCase(file.get("contractor"))) return one; return null; }
    static Map<String,JSONObject> works(JSONObject agreement) { Map<String,JSONObject> all=new LinkedHashMap<>(); if(agreement!=null) for(JSONObject one:list(agreement.optJSONArray("Works"))) all.put(EstiBill.key(text(one,"SourceId")),one); return all; }

    /** The agreements of a project as rate lists to measure by. One that was replaced goes; measurements taken by it keep their copy. */
    private static void lists(Context context) {
        SiteStore site=new SiteStore(context); Map<String,SiteFile> had=new LinkedHashMap<>(); for(SiteFile one:site.lists()) if(of(one)) had.put(one.get("contract"),one); java.util.Set<String> joined=new java.util.HashSet<>(); for(Directory.Entry one:new Directory(context).all(Directory.Kind.PROJECT)) if(!one.get(FACT).isEmpty()) joined.add(one.get(FACT));
        for(JSONObject project:projects(context)) if(joined.contains(text(project,"Id"))) for(JSONObject agreement:list(project.optJSONArray("Agreements"))) try {
            JSONArray items=new JSONArray();
            for(Map.Entry<String,JSONObject> one:works(agreement).entrySet()) {
                JSONObject work=one.getValue(); String unit=EstiBill.unit(text(work,"Unit")),template=text(work,"Template"); if(unit==null) continue; BigDecimal rate=number(work,"Rate"); String called=(text(work,"Code")+" "+text(work,"Specification")).replaceAll("\\s+"," ").trim();
                items.put(new JSONObject().put("key",one.getKey()).put("name",called.length()>300?called.substring(0,299)+"…":called).put("unit",unit).put("rate",rate==null?"":rate.setScale(2,RoundingMode.HALF_UP).toPlainString()).put("form",EstiBill.form(template)));
            }
            if(items.length()==0) continue; String contract="esti-"+EstiBill.key(text(project,"Id"),text(agreement,"Contractor"),text(agreement,"Version")),code=SiteFile.plain(text(project,"Number"));
            SiteFile made=SiteFile.read(new JSONObject().put("site",2).put("made",System.currentTimeMillis()).put("items",items).put("project",new JSONObject().put("id","esti-"+text(project,"Id")).put("contract",contract).put("version",text(agreement,"Version")).put("code",code.isEmpty()?"ESTI":code)
                .put("number","").put("work",text(project,"Name")).put("client",text(project,"Client")).put("site",text(project,"Location")).put("contractor",text(agreement,"Contractor"))).toString());
            SiteFile before=had.remove(contract); if(before!=null) made.made=before.made; if(before==null || !before.text().equals(made.text())) site.save(made);
        } catch(JSONException | IOException odd) { Log.w(App.NAME,"Could not take an agreement from Esti",odd); }
        for(SiteFile gone:had.values()) site.delete(gone);
    }
    /** Asks for everything again, or answers given while it was not joined would be missed. */
    static void joined(Context context) { store(context).edit().remove("since").apply(); lists(context); last=0; }

    // Bills

    /** Hands the measurements to the office as the contractor's running bill. Says what is wrong, or nothing. */
    static String send(Context context,SiteFile file) {
        JSONObject agreement=agreement(context,file); if(agreement==null) return "The office has no agreement with "+file.get("contractor")+" now"; if(!state(context,file).isEmpty()) { if(locked(context,file)) return "The office has taken this bill. Start new measurements for the next one."; }
        if(file.rows.isEmpty()) return "Nothing is measured yet"; Map<String,JSONObject> works=works(agreement); BigDecimal all=BigDecimal.ZERO; int count=0;
        try {
            JSONArray items=new JSONArray();
            for(SiteFile.Item item:file.items) {
                JSONArray rows=new JSONArray(); JSONObject work=works.get(item.key); BigDecimal sum=BigDecimal.ZERO;
                for(SiteFile.Row one:file.rows(item.key)) {
                    if(one.mark.gone()) continue; if(work==null) return "This is not in the agreement now: "+item.name; String[] made;
                    try { made=EstiBill.row(text(work,"Template"),work.optJSONArray("Fields")==null?0:work.optJSONArray("Fields").length(),one.cells); sum=sum.add(java.util.Objects.requireNonNull(Units.quantity(one.cells,Units.of(item)))); } catch(IllegalArgumentException | ArithmeticException | NullPointerException no) { return "Correct the measurements marked Check first"; }
                    if(made==null) continue; String notes=Measurement.notes(one.cells[0]); if(one.mark.seal!=null) notes=(notes+" On site, "+one.mark.seal.about()).trim();
                    rows.put(new JSONObject().put("Id",one.id).put("Description",Measurement.plain(one.cells[0])).put("Deduct",!made[0].isEmpty()).put("Count",made[1]).put("A",made[2]).put("B",made[3]).put("C",made[4]).put("Formula","").put("Notes",notes)); count++;
                }
                if(rows.length()>0) { items.put(new JSONObject().put("SourceId",text(work,"SourceId")).put("Template",text(work,"Template")).put("Rows",rows)); all=all.add(EstiBill.amount(sum,item.rate)); }
            }
            if(count==0) return "Nothing is measured yet"; String today=LocalDate.now(PersonalData.HOSPET).toString();
            JSONArray details=new JSONArray(); detail(details,"Contractor",file.get("contractor")); detail(details,"Measurements",count+" in "+items.length()+(items.length()==1?" item":" items")); detail(details,"Amount on site",Record.Fees.money(all));
            JSONObject content=content(file.name.isEmpty()?"Running bill":file.name,"Sent",today,new ArrayList<>(),details,"",new JSONObject().put("Contractor",file.get("contractor")).put("AgreementVersion",text(agreement,"Version")).put("BillDate",today).put("Items",items));
            store(context).edit().putString(ONE+OUT+file.sheet,known(store(context),OUT+file.sheet).put("sent","").toString()).putString(OUT+file.sheet,new JSONObject().put("project",file.get("id").replaceFirst("^esti-","")).put("content",content).put("status","Waiting to be sent").toString()).apply(); return "";
        } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    private static JSONObject out(Context context,String sheet) { try { String text=store(context).getString(OUT+sheet,""); return text.isEmpty()?null:new JSONObject(text); } catch(JSONException damaged) { return null; } }
    /** How the office has it: empty if it was never sent. */
    static String state(Context context,SiteFile file) { JSONObject one=out(context,file.sheet); return one==null?"":one.optString("status")+(one.optString("reply").isEmpty()?"":". "+one.optString("reply")); }
    static boolean locked(Context context,SiteFile file) { JSONObject one=out(context,file.sheet); return one!=null && one.optBoolean("locked"); }

    // Both ways

    /** Now and then while ARTO is in front on Wi-Fi. */
    static void often(Context context,java.util.function.BooleanSupplier quiet,Runnable fresh) {
        long now=System.currentTimeMillis(); if(busy || now-last<OFTEN || !on(context) || !quiet.getAsBoolean()) return; last=now; if(!wifi(context)) return; run(context,quiet,fresh,(wrong,count)->{ });
    }
    private static boolean wifi(Context context) { ConnectivityManager net=context.getSystemService(ConnectivityManager.class); NetworkCapabilities now=net==null?null:net.getNetworkCapabilities(net.getActiveNetwork()); return now!=null && now.hasTransport(NetworkCapabilities.TRANSPORT_WIFI); }

    interface Done { /** @param wrong empty if it went well  @param changed how much the office had changed */ void done(String wrong,int changed); }
    static void now(Context context,Runnable fresh,Done done) { if(busy) { done.done("Already syncing",0); return; } read=0; run(context,()->true,fresh,done); }

    /** The office's changes are taken in before this phone's are sent, so that an answer given there is not lost. */
    private static void run(Context any,java.util.function.BooleanSupplier quiet,/** Shows again what is open, before anything can be entered into its old state. */ Runnable fresh,Done done) {
        Context context=any.getApplicationContext(); SharedPreferences data=store(context); busy=true; last=System.currentTimeMillis();
        worker.execute(()->{
            String wrong=""; int[] changed={0};
            try {
                if(link==null) link=new EstiLink(data.getString("host",""),data.getInt("port",EstiLink.PORT),data.getString("fingerprint",""));
                JSONObject got=exchange(context,data.getLong("since",0),new JSONArray());
                if(System.currentTimeMillis()-read>PROJECTS) { JSONArray projects=new JSONArray(new String(send(context,"site-projects",null),StandardCharsets.UTF_8)); front(()->{ data.edit().putString("projects",projects.toString()).apply(); lists(context); return null; }); read=System.currentTimeMillis(); }
                JSONArray mine=front(()->{ if(!quiet.getAsBoolean()) return null; changed[0]=take(context,got); if(changed[0]>0) fresh.run(); return trying(context,gather(context)); });
                if(mine!=null) { if(mine.length()>0) { JSONObject back=exchange(context,got.getLong("Since"),mine); front(()->{ int more=take(context,back); sent(context,mine,back); changed[0]+=more; if(more>0) fresh.run(); return null; }); } data.edit().putLong("synced",System.currentTimeMillis()).remove("wrong").apply(); }
            } catch(EstiLink.Refused no) { wrong=no.getMessage(); link=null; }
            catch(IOException | JSONException | RuntimeException error) { Log.w(App.NAME,"Could not sync with Esti",error); wrong="The sync with the office did not finish"; link=null; }
            catch(InterruptedException stopped) { wrong="Stopped"; }
            if(changed[0]>0) read=0; String no=wrong; if(!no.isEmpty()) data.edit().putString("wrong",no).apply(); Photos.back(()->{ busy=false; done.done(no,changed[0]); });
        });
    }
    /** On the main thread, where everything else is changed too. */
    private static <T> T front(java.util.concurrent.Callable<T> work) throws InterruptedException, IOException {
        java.util.concurrent.FutureTask<T> task=new java.util.concurrent.FutureTask<>(work); Photos.back(task); try { return task.get(); } catch(java.util.concurrent.ExecutionException error) { throw new IOException(error); }
    }
    private static byte[] send(Context context,String command,byte[] file) throws IOException {
        SharedPreferences data=store(context); if(!link.signedIn()) link.signIn(data.getString("user",""),data.getString("password",""));
        try { return link.send(command,file); } catch(EstiLink.Refused no) { if(!no.getMessage().startsWith("The sign-in has ended")) throw no; link.signIn(data.getString("user",""),data.getString("password","")); return link.send(command,file); }
    }
    private static JSONObject exchange(Context context,long since,JSONArray records) throws IOException, JSONException { return new JSONObject(new String(send(context,"site-sync",new JSONObject().put("Since",since).put("Records",records).toString().getBytes(StandardCharsets.UTF_8)),StandardCharsets.UTF_8)); }

    private static JSONObject known(SharedPreferences data,String id) { try { return new JSONObject(data.getString(ONE+id,"{}")); } catch(JSONException damaged) { return new JSONObject(); } }

    /** Everything of the joined projects that is new, changed or gone since it was last sent. */
    private static JSONArray gather(Context context) throws JSONException {
        SharedPreferences data=store(context); Map<String,JSONObject> all=new LinkedHashMap<>(); java.util.Set<String> there=new java.util.HashSet<>(); for(JSONObject one:projects(context)) there.add(text(one,"Id")); RecordStore records=new RecordStore(context); ReportStore reports=new ReportStore(context); PersonalData tasks=new PersonalData(context); LocalDate today=LocalDate.now(PersonalData.HOSPET); String me=Profile.me(context);
        for(Directory.Entry project:new Directory(context).all(Directory.Kind.PROJECT)) {
            String office=project.get(FACT); if(!there.contains(office)) continue; List<Record> kept=records.of(project.id); records.settle(kept);
            for(Record one:kept) if(one.kind.group==Record.Group.WORK || one.kind.group==Record.Group.SITE) put(all,one.id,office,one.kind.name(),record(one,today,me));
            for(Report one:reports.of(project.id)) { reports.settle(one,tasks); if(one.kind!=Report.Kind.SNAGS) put(all,one.id,office,one.kind.name(),report(one,me)); else for(Report.Item snag:one.items) put(all,snag.id,office,SNAG,snag(snag,me)); }
        }
        java.util.Set<String> sheets=new java.util.HashSet<>(); for(SiteFile one:new SiteStore(context).sheets()) sheets.add(one.sheet);
        // Without its measurements a bill is taken back, unless the office has it in its books.
        for(String key:data.getAll().keySet()) if(key.startsWith(OUT)) { JSONObject one=out(context,key.substring(OUT.length())); if(one!=null && !one.optBoolean("locked") && !sheets.contains(key.substring(OUT.length()))) { data.edit().remove(key).apply(); continue; } if(one!=null && there.contains(one.optString("project"))) put(all,key,one.getString("project"),BILL,one.getJSONObject("content")); }
        JSONArray send=new JSONArray(); long now=System.currentTimeMillis();
        for(Map.Entry<String,JSONObject> one:all.entrySet()) { JSONObject before=known(data,one.getKey()); if(!before.optBoolean("locked") && !EstiBill.key(one.getValue().getString("Payload")).equals(before.optString("sent"))) send.put(one.getValue().put("Revision",before.optLong("rev")).put("Changed",now)); }
        // Deleted here. What belongs to a project that is not joined now is left as it is.
        java.util.Set<String> joined=new java.util.HashSet<>(); for(Directory.Entry project:new Directory(context).all(Directory.Kind.PROJECT)) joined.add(project.get(FACT));
        for(String key:data.getAll().keySet()) if(key.startsWith(ONE) && !all.containsKey(key.substring(ONE.length()))) { JSONObject before=known(data,key.substring(ONE.length())); if(before.optBoolean("locked") || before.optString("sent").isEmpty() || !before.has("payload") || !there.contains(before.optString("project")) || !joined.contains(before.optString("project"))) continue;
            send.put(new JSONObject().put("Id",key.substring(ONE.length())).put("Project",before.getString("project")).put("Kind",before.getString("kind")).put("By","").put("Deleted",true).put("Locked",false).put("Payload",before.getString("payload")).put("Revision",before.optLong("rev")).put("Changed",now)); }
        return send;
    }
    private static void put(Map<String,JSONObject> all,String id,String project,String kind,JSONObject content) throws JSONException { all.put(id,new JSONObject().put("Id",id).put("Project",project).put("Kind",kind).put("By","").put("Deleted",false).put("Locked",false).put("Payload",content.toString())); }

    /** Kept until the office answers. If its answer is lost on the way, what it has is still known to be from here. */
    private static JSONArray trying(Context context,JSONArray mine) throws JSONException {
        SharedPreferences data=store(context); SharedPreferences.Editor edit=data.edit(); for(JSONObject one:list(mine)) if(!one.getBoolean("Deleted")) edit.putString(ONE+one.getString("Id"),known(data,one.getString("Id")).put("trying",one.getString("Payload")).toString()); edit.apply(); return mine;
    }
    /** The office has these now, but for those it answered with a change they had not seen: they go again, deletions too. */
    private static void sent(Context context,JSONArray mine,JSONObject back) throws JSONException {
        SharedPreferences data=store(context); SharedPreferences.Editor edit=data.edit(); Map<String,JSONObject> stands=new LinkedHashMap<>(); for(JSONObject one:list(back.getJSONArray("Records"))) stands.put(one.getString("Id"),one);
        for(JSONObject one:list(mine)) { String id=one.getString("Id"),payload=one.getString("Payload"); boolean gone=one.getBoolean("Deleted"); JSONObject there=stands.get(id); if(there!=null && EstiBill.again(gone,payload,there.optBoolean("Deleted"),there.getString("Payload"))) continue; if(gone) edit.remove(ONE+id); else sent(context,edit,id,known(data,id).put("project",one.getString("Project")).put("kind",one.getString("Kind")),payload); }
        edit.apply();
    }
    private static void sent(Context context,SharedPreferences.Editor edit,String id,JSONObject known,String payload) throws JSONException {
        known.remove("trying"); edit.putString(ONE+id,known.put("payload",payload).put("sent",EstiBill.key(payload)).toString());
        if(known.getString("kind").equals(BILL)) { JSONObject bill=out(context,id.substring(OUT.length())); if(bill!=null) edit.putString(id,bill.put("status","Sent to the office").toString()); }
    }

    /** Takes in what the office changed, and says how much that was. */
    private static int take(Context context,JSONObject got) throws JSONException {
        SharedPreferences data=store(context); SharedPreferences.Editor edit=data.edit(); int count=0; Map<String,String> here=new LinkedHashMap<>(); for(Directory.Entry one:new Directory(context).all(Directory.Kind.PROJECT)) if(!one.get(FACT).isEmpty()) here.put(one.get(FACT),one.id);
        for(JSONObject one:list(got.getJSONArray("Records"))) {
            String id=one.getString("Id"),payload=one.getString("Payload"),project=here.get(one.getString("Project")); if(project==null || one.optBoolean("Deleted")) continue; JSONObject before=known(data,id); boolean lock=one.optBoolean("Locked"); long at=one.getLong("Revision"),had=before.optLong("rev",-1); if(at==had) continue;
            // The office was put back to an older copy. What it has from before the last sync is no answer: this phone's goes there again.
            if(at<had) { before.put("sent","again"); if(one.optLong("Changed")<=data.getLong("synced",0)) { edit.putString(ONE+id,before.put("rev",at).put("locked",lock).toString()); JSONObject bill=one.getString("Kind").equals(BILL)?out(context,id.substring(OUT.length())):null; if(bill!=null) edit.putString(id,bill.put("locked",lock).toString()); continue; } }
            boolean same=lock==before.optBoolean("locked"),mine=same && payload.equals(before.optString("trying")); JSONObject now=before.put("rev",one.getLong("Revision")).put("locked",lock).put("project",one.getString("Project")).put("kind",one.getString("Kind"));
            if(mine) { sent(context,edit,id,now,payload); if(now.getString("kind").equals(BILL)) count++; continue; }
            if(!same || !EstiBill.key(payload).equals(before.optString("sent"))) { JSONObject content=new JSONObject(payload); if(answer(context,project,id,one.getString("Kind"),text(content,"Status"),text(content,"Reply"),lock,told(before,"Status"),told(before,"Reply"))) count++; now.put("payload",payload); }
            now.remove("trying"); edit.putString(ONE+id,now.toString());
        }
        edit.putLong("since",got.getLong("Since")).apply(); return count;
    }
    /** What the office was known to have in this field, and what was sent since without an answer. Only something else is a change made there. */
    private static List<String> told(JSONObject before,String field) throws JSONException { List<String> all=new ArrayList<>(); for(String one:new String[]{"payload","trying"}) if(before.has(one)) all.add(text(new JSONObject(before.getString(one)),field)); return all; }
    /** What the office made of one record. False if nothing changes here. */
    private static boolean answer(Context context,String project,String id,String kind,String status,String reply,boolean lock,List<String> statuses,List<String> replies) throws JSONException {
        if(kind.equals(BILL)) { JSONObject bill=out(context,id.replaceFirst("^"+OUT,"")); if(bill==null) return false; store(context).edit().putString(id,bill.put("status",status).put("reply",reply).put("locked",lock).toString()).apply(); return true; }
        if(kind.equals(SNAG)) {
            ReportStore reports=new ReportStore(context); Report list=reports.snags(project); Report.Item snag=list.find(id); if(snag==null) return false; boolean closed=EstiBill.merged(snag.closed==0?"Open":"Closed",status,statuses).equals("Closed"); reply=EstiBill.merged(snag.office,reply,replies); if(closed==(snag.closed!=0) && reply.equals(snag.office)) return false;
            if(closed!=(snag.closed!=0)) { snag.closed=closed?System.currentTimeMillis():0; if(!snag.task.isEmpty()) new PersonalData(context).done(snag.task,closed); } snag.office=reply; reports.save(list); return true;
        }
        for(Report.Kind one:Report.Kind.values()) if(one.name().equals(kind)) { ReportStore reports=new ReportStore(context); Report report=reports.find(id); if(report==null) return false; reply=EstiBill.merged(report.get("office"),reply,replies); if(report.get("office").equals(reply)) return false; report.set("office",reply); reports.save(report); return true; }
        RecordStore records=new RecordStore(context); Record record=records.find(id); if(record==null) return false; boolean changed=false; String field=record.kind.field("answer")!=null?"answer":"office";
        reply=EstiBill.written(record.get(field),reply,replies); status=EstiBill.merged(record.status,status,statuses);
        if(!record.get(field).equals(reply)) { record.set(field,reply); changed=true; } if(!status.equals(record.status) && record.kind.next(record.status).contains(status)) { record.step(status,System.currentTimeMillis(),LocalDate.now(PersonalData.HOSPET)); changed=true; }
        if(changed) records.save(record); return changed;
    }

    // How a record reads in the office

    private static JSONObject content(String title,String status,String date,List<String> steps,JSONArray details,String reply,JSONObject source) throws JSONException { return new JSONObject().put("Title",title).put("Status",status).put("Date",date).put("Steps",new JSONArray(steps)).put("Details",details).put("Reply",reply).put("Source",source); }
    private static void detail(JSONArray into,String name,String value) throws JSONException { if(!value.isEmpty()) into.put(new JSONObject().put("Name",name).put("Value",value)); }
    private static String day(long at) { return java.time.Instant.ofEpochMilli(at).atZone(PersonalData.HOSPET).toLocalDate().toString(); }

    private static JSONObject record(Record one,LocalDate today,String me) throws JSONException {
        JSONArray details=new JSONArray();
        for(Record.Field field:one.kind.fields) { String value=one.get(field.key); if(field.type==Record.Type.WHO && value.equals(Report.ME)) value=me; if(field.type==Record.Type.FILE) value=value.substring(value.indexOf('\n')+1); if(!field.key.equals("answer")) detail(details,field.name,value); }
        // The day it is written for, not the one it is sent on, or it would be sent again every new year.
        if(one.kind.lines!=null) for(int i=0;i<one.lines.size();i++) { StringBuilder all=new StringBuilder(); for(Record.Field field:one.kind.lines.fields) { String value=one.lines.get(i).getOrDefault(field.key,""); if(field.type==Record.Type.FILE) value=value.substring(value.indexOf('\n')+1); if(!value.isEmpty()) all.append(all.length()==0?"":" · ").append(value); } detail(details,Character.toUpperCase(one.kind.lines.one.charAt(0))+one.kind.lines.one.substring(1)+" "+(i+1),all.toString()); }
        String date=one.get("date"); return content(one.name(),one.status,date.isEmpty()?day(one.made):date,one.kind.next(one.status),details,one.get(one.kind.field("answer")!=null?"answer":"office"),new JSONObject());
    }
    private static JSONObject report(Report one,String me) throws JSONException {
        JSONArray details=new JSONArray(); detail(details,"Place",one.get("place")); List<String> people=new ArrayList<>(); for(String who:one.people) people.add(who.equals(Report.ME)?me:who); detail(details,"Present",String.join(", ",people));
        for(Report.Item item:one.items) { String owed=item.part.owed()?Record.join(item.owner(me),item.due.isEmpty()?"":"by "+item.due,item.closed==0?"":"done"):""; detail(details,Character.toUpperCase(item.part.one.charAt(0))+item.part.one.substring(1),item.name()+(owed.isEmpty()?"":" ("+owed+")")); }
        if(one.photos()>0) detail(details,"Photos",one.photos()+" on the phone"); return content(one.name(),one.open()==0?"":one.open()+" to do",day(one.at),new ArrayList<>(),details,one.get("office"),new JSONObject());
    }
    private static JSONObject snag(Report.Item one,String me) throws JSONException {
        JSONArray details=new JSONArray(); detail(details,"Room",one.room); detail(details,"Contractor",one.owner(me)); detail(details,"By when",one.due); detail(details,"Severity",one.grade.isEmpty()?"Normal":one.grade); if(!one.photos.isEmpty()) detail(details,"Photos",one.photos.size()+" on the phone");
        return content(one.name(),one.closed==0?"Open":"Closed",day(one.made),java.util.Collections.singletonList(one.closed==0?"Closed":"Open"),details,one.office,new JSONObject());
    }
}

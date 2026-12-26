package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** One record of a project, open: the step it is at, what it asks for, its list, and the steps it took. The same page for every kind. */
final class RecordView extends LinearLayout {
    private static final DateTimeFormatter DAY=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH);
    private final Activity activity; private final RecordStore store; private final Directory directory; private Record open; private Directory.Entry project; private ScrollView scroll;
    /** Leaves for the project. */
    Runnable leave=()->{ };
    /** Shows this page. */
    Runnable show=()->{ };
    /** The weather as Home has it, or nothing. */
    Supplier<String> weather=()->"";
    /** Starts the phone's picker, and hands over the file that was chosen. */
    Consumer<Consumer<Uri>> files=take->{ };

    /** What is in front, where a word to the user is seen. */
    private View front=this;

    RecordView(Activity activity) { super(activity); this.activity=activity; store=new RecordStore(activity); directory=new Directory(activity); setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),0); }

    String title() { return open==null?"":open.kind.title(); }
    String place() { return open==null || project==null?"":project.id+"|"+open.id; }
    /** Opens again what was open before Android put the app away. */
    boolean place(String text) { String[] parts=text.split("\\|"); if(parts.length!=2) return false; Directory.Entry of=directory.find(Directory.Kind.PROJECT,parts[0]); Record one=store.find(parts[1]); if(of==null || one==null) return false; open(of,one); return true; }

    void reload() { if(open!=null && project!=null) { Record now=store.find(open.id); if(now!=null) open=now; draw(); } }
    void open(Directory.Entry project,Record one) { this.project=project; Record now=store.find(one.id); open=now==null?one:now; scroll=null; draw(); show.run(); }

    /** Begins one of a kind in a project. */
    void begin(Directory.Entry project,Record.Kind kind) {
        List<Record> there=store.of(project.id); Record made=store.begin(project.id,kind); made.set("number",Record.next(kind,there)); String today=LocalDate.now(PersonalData.HOSPET).toString();
        if(kind.single()) { open(project,store.single(project.id,kind)); return; }
        if(kind==Record.Kind.DAILY) { for(Record one:RecordStore.only(there,kind)) if(one.get("date").equals(today)) { open(project,one); return; } made.set("date",today); made.set("weather",weather.get()); store.save(made); open(project,made); return; }
        if(kind==Record.Kind.TIME || kind==Record.Kind.LETTER) made.set("date",today); if(kind==Record.Kind.TIME) made.set("who",Report.ME); if(kind==Record.Kind.DRAWING) made.set("discipline","Architecture");
        if(kind==Record.Kind.PROPOSAL) { choose(activity,"Fee proposal for",ProposalText.SERVICES,"",at->{ made.title=at==ProposalText.SERVICES.length-1?"Services":ProposalText.SERVICES[at]; made.set("date",today); ProposalText.fill(made,at); store.save(made); open(project,made); }); return; }
        if(kind==Record.Kind.INVOICE) { bill(project,made,there); return; }
        name(project,made);
    }
    private void name(Directory.Entry project,Record made) { Popup.ask(activity,"New "+made.kind.one,made.kind==Record.Kind.TIME?"What was done":made.kind==Record.Kind.LETTER?"Subject":made.kind==Record.Kind.LEVEL?"Level, such as Ground floor":"Name of the "+made.kind.one,"","Save",160,typed->{ if(typed.isEmpty()) return "Enter a name"; made.title=typed; store.save(made); open(project,made); return null; }); }
    /** For a stage of an accepted proposal that no invoice was made for yet, or for something else. */
    private void bill(Directory.Entry project,Record made,List<Record> there) {
        LinearLayout list=column(activity); Dialog[] page={null}; Set<String> billed=new java.util.HashSet<>(); for(Record one:there) if(one.kind==Record.Kind.INVOICE && !one.status.equals("Cancelled")) billed.add(one.get("stage")); int found=0;
        for(Record one:RecordStore.only(there,Record.Kind.PROPOSAL)) if(one.status.equals("Accepted")) { List<BigDecimal> parts=Record.Fees.stages(one); for(int i=0;i<parts.size();i++) {
            String key=one.id+"/"+i,stage=one.lines.get(i).getOrDefault("name",""); if(billed.contains(key)) continue; BigDecimal part=parts.get(i); found++;
            line(activity,list,stage,one.title,Record.Fees.money(part),()->{ page[0].dismiss(); made.title=stage; made.set("stage",key); made.set("amount",part.toPlainString()); store.save(made); open(project,made); }); } }
        if(found==0) { name(project,made); return; } line(activity,list,"Something else","","",()->{ page[0].dismiss(); name(project,made); }); page[0]=Popup.page(activity,"Invoice for",scroll(activity,list),Popup.close("Cancel"));
    }

    private void keep() { store.save(open); draw(); }
    private void draw() {
        int at=scroll==null?0:scroll.getScrollY(); removeAllViews(); LocalDate today=LocalDate.now(PersonalData.HOSPET); Record.Kind kind=open.kind; LinearLayout body=column(activity),head=row(); head.setMinimumHeight(dp(Md.TOUCH));
        TextView name=Popup.text(activity,kind.single()?project.name():open.title.isEmpty()?open.name():open.title,Type.HEADLINE,Md.ON_SURFACE); Md.face(name,600); name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END); Md.heading(name); head.addView(name,new LayoutParams(0,-2,1));
        if(!kind.single() && !kind.dated()) tool(head,"ic_edit","Change the name",()->Popup.ask(activity,"Name","Name",open.title,"Save",160,typed->{ if(typed.isEmpty()) return "Enter a name"; open.title=typed; keep(); return null; }));
        if(!open.facts.isEmpty() || !open.lines.isEmpty()) tool(head,"ic_share","Share PDF",this::share); if(!kind.single()) tool(head,"ic_trash","Delete",()->Popup.confirm(activity,"Delete this "+kind.title().toLowerCase(Locale.ENGLISH).replace("(rfi)","").trim()+"?",kind==Record.Kind.TASK?"It goes out of Tasks too.":"It cannot be brought back. PDFs made of it stay.","Keep","Delete",()->{ store.delete(open); leave.run(); }));
        LayoutParams edge=new LayoutParams(-1,-2); edge.setMargins(0,0,-dp(Md.EDGE),0); addView(head,edge); body.addView(rule(activity),new LayoutParams(-1,dp(1)));
        if(!kind.statuses().isEmpty()) { TextView end=line(activity,body,"Status","",open.late(today)?open.state()+", late":open.state(),this::step); if(end!=null) end.setTextColor(open.late(today)?Md.ERROR:Md.PRIMARY); }
        for(Record.Field field:kind.fields) {
            if(kind==Record.Kind.PROPOSAL && (field.key.equals("quantity") && open.get("basis").equals(Record.Fees.LUMP) || field.key.equals("area") && !open.get("basis").equals(Record.Fees.AREA))) continue;
            fact(body,field,open.facts,this::keep);
            if(kind==Record.Kind.PROPOSAL && field.key.equals(open.get("basis").equals(Record.Fees.LUMP)?"rate":"quantity") && !open.get("basis").equals(Record.Fees.LUMP)) { BigDecimal fee=Record.Fees.amount(open); if(fee!=null) line(activity,body,"Fee","Before tax",Record.Fees.money(fee),null); }
        }
        if(kind==Record.Kind.INVOICE && !open.lines.isEmpty()) line(activity,body,"Still due","",Record.Fees.money(Record.Fees.due(open)),null);
        if(kind.lines!=null) {
            section(body,kind.lines.many,"Add to "+kind.lines.many.toLowerCase(Locale.ENGLISH),this::add); List<BigDecimal> parts=kind==Record.Kind.PROPOSAL?Record.Fees.stages(open):null;
            for(int i=0;i<open.lines.size();i++) { Map<String,String> one=open.lines.get(i); String[] said=Record.line(kind,one,today); int place=i; line(activity,body,said[0],said[1],parts!=null && i<parts.size()?Record.Fees.money(parts.get(i)):one.getOrDefault("file","").isEmpty()?"":"File",()->edit(one,place)); }
        }
        if(!open.get("office").isEmpty()) line(activity,body,"From the office",open.get("office"),"",null);
        if(!open.history.isEmpty()) { body.addView(Popup.section(activity,"History")); body.addView(rule(activity),new LayoutParams(-1,dp(1))); for(int i=open.history.size()-1;i>=0;i--) { String[] one=open.history.get(i); String when; try { when=DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a",Locale.ENGLISH).format(Instant.ofEpochMilli(Long.parseLong(one[0])).atZone(PersonalData.HOSPET)); } catch(NumberFormatException damaged) { when=""; } line(activity,body,one[1],"",when,null); } }
        scroll=scroll(activity,body); scroll.setClipToPadding(false); scroll.setPadding(0,0,0,dp(Md.below)); addView(scroll,new LayoutParams(-1,0,1)); ScrollView shown=scroll; if(at>0) shown.post(()->shown.scrollTo(0,at));
    }
    private void tool(LinearLayout head,String icon,String name,Runnable click) { head.addView(Popup.icon(activity,icon,name,click),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH))); }

    private void step() {
        List<String> next=open.kind.next(open.status); if(next.isEmpty()) { Md.toast(this,"Nothing more to do here"); return; }
        choose(activity,"Status",next.toArray(new String[0]),"",at->{ String to=next.get(at),missing=open.missing(to); if(!missing.isEmpty()) { Md.toast(this,missing); return; } open.step(to,System.currentTimeMillis(),LocalDate.now(PersonalData.HOSPET)); keep(); });
    }

    // What it asks for

    /** One fact, of the record or of a line in it, and how it is entered. */
    private void fact(LinearLayout body,Record.Field field,Map<String,String> facts,Runnable then) {
        String value=facts.getOrDefault(field.key,""),shown=shown(field,value); boolean tall=shown.length()>24 || shown.contains("\n"); Consumer<String> take=now->{ if(now.isEmpty()) facts.remove(field.key); else facts.put(field.key,now); then.run(); }; Runnable ask;
        switch(field.type) {
            case TEXT: ask=()->write(field.name,value,take); break;
            case DATE: { LocalDate day=Record.day(value); ask=()->DateTimePopup.date(activity,day==null?LocalDate.now(PersonalData.HOSPET):day,picked->take.accept(picked.toString())); break; }
            case CHOICE: ask=()->choose(activity,field.name,field.options,value,at->take.accept(field.options[at])); break;
            case WHO: ask=()->whom(field.name,value,take); break;
            case FILE: ask=()->{ if(value.isEmpty()) files.accept(uri->take.accept(uri+"\n"+named(uri))); else view(value); }; break;
            case NUMBER: case MONEY: ask=()->MeasureEditor.sizes(activity,field.name,false,new String[]{"",value,"","",""},null,field.name,cells->{ BigDecimal worked; try { worked=Measurement.count(cells[1]); } catch(IllegalArgumentException | ArithmeticException unfinished) { return; } if(worked!=null && worked.signum()<0) { Md.toast(front,"It cannot be less than nothing"); return; } take.accept(worked==null?"":plain(worked,field.type==Record.Type.MONEY?2:3)); }); break;
            default: ask=()->Popup.ask(activity,field.name,field.name,value,"Save",200,typed->{ take.accept(typed); return null; });
        }
        TextView end=line(activity,body,field.name,tall?shown:"",tall?"":shown.isEmpty()?"Add":shown,ask); if(end!=null && field.key.equals("priority") && value.equals("Critical")) end.setTextColor(Md.ERROR);
        // The start of a long text is enough to know it by; a tap shows all of it.
        if(field.type==Record.Type.TEXT && tall) { TextView words=(TextView)((LinearLayout)((LinearLayout)body.getChildAt(body.getChildCount()-2)).getChildAt(0)).getChildAt(1); words.setMaxLines(3); words.setEllipsize(android.text.TextUtils.TruncateAt.END); }
        // A day or a file has nothing to empty it with, so it is taken out here.
        if((field.type==Record.Type.DATE || field.type==Record.Type.FILE) && !value.isEmpty()) { LinearLayout whole=(LinearLayout)body.getChildAt(body.getChildCount()-2); LayoutParams size=new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); size.setMargins(0,-dp(4),-dp(Md.EDGE),-dp(4)); whole.addView(Popup.icon(activity,"ic_close","Take out "+field.name.toLowerCase(Locale.ENGLISH),()->take.accept("")),size); }
    }
    private static String plain(BigDecimal value,int places) { BigDecimal cut=value.setScale(places,java.math.RoundingMode.HALF_UP).stripTrailingZeros(); return (cut.scale()<0?cut.setScale(0):cut).toPlainString(); }
    private String shown(Record.Field field,String value) { return shown(field,value,"Me"); }
    /** As it is read, on the screen and on paper. */
    static String shown(Record.Field field,String value,String me) {
        if(value.isEmpty()) return ""; switch(field.type) {
            case DATE: { LocalDate day=Record.day(value); return day==null?value:DAY.format(day); }
            case WHO: return value.equals(Report.ME)?me:value;
            case MONEY: { BigDecimal amount=Record.number(value); return amount==null?value:Record.Fees.money(amount); }
            case FILE: return value.substring(value.indexOf('\n')+1);
            default: return value; }
    }

    /** Several lines, typed or spoken. */
    private void write(String title,String value,Consumer<String> take) {
        LinearLayout body=column(activity); Dialog[] page={null}; EditText words=TextKeyboard.field(activity,value,title); words.setSingleLine(false); words.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); words.setShowSoftInputOnFocus(false); words.setContentDescription(title); words.setGravity(Gravity.TOP); words.setPadding(dp(Md.INSET),dp(8),dp(Md.INSET),dp(8)); words.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6000)});
        android.widget.FrameLayout about=new android.widget.FrameLayout(activity); about.addView(words,new android.widget.FrameLayout.LayoutParams(-1,-1)); about.addView(Popup.icon(activity,"ic_mic","Say it",()->((MeasureEditor.Speaker)activity).dictate(said->{ String had=words.getText().toString().trim(); words.setText(had.isEmpty()?said:had+" "+said); words.setSelection(words.length()); })),new android.widget.FrameLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH),Gravity.RIGHT|Gravity.BOTTOM)); body.addView(about,new LayoutParams(-1,0,1));
        TextKeyboard keyboard=new TextKeyboard(activity,()->words,"New line",()->words.getText().replace(Math.min(words.getSelectionStart(),words.getSelectionEnd()),Math.max(words.getSelectionStart(),words.getSelectionEnd()),"\n")); LayoutParams keys=new LayoutParams(-1,dp(TextKeyboard.HEIGHT)); keys.setMargins(0,dp(Md.GAP),0,0); body.addView(keyboard,keys);
        page[0]=Popup.page(activity,title,body,Popup.close("Close"),new Popup.Action("Save",Popup.FILLED,()->{ take.accept(words.getText().toString().trim()); return true; })); words.requestFocus(); keyboard.follow();
    }

    /** Those of the project, whoever was named before, and anyone else. */
    private void whom(String title,String now,Consumer<String> take) {
        LinearLayout list=column(activity); Dialog[] page={null}; Set<String> names=new LinkedHashSet<>(); names.add(Report.ME); Directory.Entry client=directory.find(Directory.Kind.CLIENT,project.get("client")); if(client!=null) names.add(client.name()); for(Directory.Entry one:directory.with(project)) names.add(one.name()); for(Record one:store.of(project.id)) if(!one.get("who").isEmpty()) names.add(one.get("who"));
        line(activity,list,"Someone else","","",()->{ page[0].dismiss(); Popup.ask(activity,title,"Name","","Save",120,typed->{ if(typed.isEmpty()) return "Enter a name"; take.accept(typed); return null; }); });
        for(String name:names) line(activity,list,name.equals(Report.ME)?"Me":name,"",name.equals(now)?"✓":"",()->{ page[0].dismiss(); take.accept(name); }); if(!now.isEmpty()) line(activity,list,"Nobody yet","","",()->{ page[0].dismiss(); take.accept(""); }); page[0]=Popup.page(activity,title,scroll(activity,list),Popup.close("Cancel"));
    }

    // Its list

    private void add() {
        Record.Kind kind=open.kind; Map<String,String> made=new LinkedHashMap<>(); String today=LocalDate.now(PersonalData.HOSPET).toString();
        if(kind==Record.Kind.DRAWING) { made.put("code",Record.following(open.revision())); made.put("date",today); } if(kind==Record.Kind.INVOICE) { made.put("date",today); BigDecimal due=Record.Fees.due(open); if(due.signum()>0) made.put("amount",plain(due,2)); }
        if(kind==Record.Kind.TRANSMITTAL) {
            List<Record> drawings=RecordStore.only(store.of(project.id),Record.Kind.DRAWING); if(!drawings.isEmpty()) {
                LinearLayout list=column(activity); Dialog[] page={null}; for(Record one:drawings) { boolean in=false; for(Map<String,String> line:open.lines) in|=line.getOrDefault("name","").equals(one.name()) && line.getOrDefault("code","").equals(one.revision()); if(in) continue; line(activity,list,one.name(),one.revision().isEmpty()?"No revision yet":"Rev "+one.revision(),one.status,()->{ page[0].dismiss(); made.put("name",one.name()); if(!one.revision().isEmpty()) made.put("code",one.revision()); open.lines.add(made); keep(); }); }
                line(activity,list,"Another drawing","","",()->{ page[0].dismiss(); first(made); }); page[0]=Popup.page(activity,"Add a drawing",scroll(activity,list),Popup.close("Cancel")); return; } }
        if(kind==Record.Kind.DRAWING || kind==Record.Kind.INVOICE) edit(made,-1); else first(made);
    }
    /** Its name comes first; whatever has no more to it than that is done. */
    private void first(Map<String,String> made) {
        Record.Lines of=open.kind.lines; Popup.ask(activity,"New "+of.one,of.fields[0].name,"","Save",160,typed->{ if(typed.isEmpty()) return "Enter a name"; made.put("name",typed); if(of.fields.length==1) { open.lines.add(made); keep(); } else edit(made,-1); return null; });
    }
    /** A copy, so that leaving it changes nothing. */
    private void edit(Map<String,String> old,int place) {
        Record.Lines of=open.kind.lines; Map<String,String> now=new LinkedHashMap<>(old); LinearLayout body=column(activity); Dialog[] page={null}; Runnable[] fill={null}; fill[0]=()->{ body.removeAllViews(); body.addView(rule(activity),new LayoutParams(-1,dp(1))); for(Record.Field field:of.fields) fact(body,field,now,fill[0]); }; fill[0].run();
        List<Popup.Action> actions=new ArrayList<>(); actions.add(Popup.close("Close")); if(place>=0) actions.add(new Popup.Action("Delete",Popup.DANGER,()->{ open.lines.remove(place); keep(); return true; }));
        actions.add(new Popup.Action("Save",Popup.FILLED,()->{ String wrong=wrong(now,place); if(!wrong.isEmpty()) { Md.toast(body,wrong); return false; } if(place<0) open.lines.add(now); else open.lines.set(place,now); keep(); return true; })); page[0]=Popup.page(activity,(place<0?"New ":"Edit ")+of.one,scroll(activity,body),actions.toArray(new Popup.Action[0])); front=body; page[0].setOnDismissListener(gone->front=this);
    }
    private String wrong(Map<String,String> one,int place) {
        Record.Field first=open.kind.lines.fields[0]; if(open.kind!=Record.Kind.INVOICE) return one.getOrDefault(first.key,"").isEmpty()?"Enter the "+first.name.toLowerCase(Locale.ENGLISH):"";
        BigDecimal got=Record.number(one.getOrDefault("amount","")),tds=Record.number(one.getOrDefault("tds","")),sum=(got==null?BigDecimal.ZERO:got).add(tds==null?BigDecimal.ZERO:tds),room=Record.Fees.due(open); if(place>=0) { Map<String,String> had=open.lines.get(place); for(String key:new String[]{"amount","tds"}) { BigDecimal value=Record.number(had.getOrDefault(key,"")); if(value!=null) room=room.add(value); } }
        return sum.signum()<=0?"Enter what was received":sum.compareTo(room)>0?"That is more than is due":"";
    }

    // Files and paper

    private String named(Uri file) { try(Cursor row=activity.getContentResolver().query(file,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) { if(row!=null && row.moveToFirst() && row.getString(0)!=null) return row.getString(0).replace('\n',' '); } catch(RuntimeException error) { Log.w(App.NAME,"Could not read the file's name",error); } return "File"; }
    /** Here if it is a PDF or a picture, or else with whatever app opens it. The file stays where it is; ARTO only knows the way. */
    private void view(String value) {
        Uri file=Uri.parse(value.substring(0,Math.max(0,value.indexOf('\n')))); try { String type=activity.getContentResolver().getType(file); if(PaperPage.shows(type)) { PaperPage.show(activity,file,type,value.substring(value.indexOf('\n')+1),()->Md.toast(front,"The file could not be opened")); return; } activity.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(file,type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
        catch(ActivityNotFoundException none) { Md.toast(front,"No app on this phone opens that file"); } catch(RuntimeException gone) { Log.w(App.NAME,"Could not open the file",gone); Md.toast(front,"The file is no longer there"); }
    }
    private void share() {
        if(open.kind!=Record.Kind.PROPOSAL) { export(false); return; } String wrong=Record.Fees.wrong(open,false); if(!wrong.isEmpty()) { Md.toast(this,wrong); return; }
        choose(activity,"Share PDF",new String[]{"Fee proposal","Agreement, for both to sign"},"",at->{ String left=Record.Fees.wrong(open,true); if(at==1 && !left.isEmpty()) { Md.toast(this,left); return; } export(at==1); });
    }
    private void export(boolean agreement) { Record of=open; Directory.Entry in=project,client=directory.find(Directory.Kind.CLIENT,project.get("client")); paper(activity,this,()->NotePdf.export(activity,of,in.name(),in.get("site"),client==null?"":Record.join(client.name(),client.get("address")),agreement)); }
    interface Maker { Uri make() throws IOException; }
    /** Makes a PDF away from the screen, and offers it. */
    static void paper(Activity activity,View over,Maker maker) {
        if(android.os.Build.VERSION.SDK_INT<29) { Md.toast(over,"PDFs need Android 10"); return; }
        Photos.later(()->{ Uri[] made={null}; try { made[0]=maker.make(); } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not make the PDF",error); } Photos.back(()->{ if(activity.isFinishing() || activity.isDestroyed()) return; if(made[0]!=null) PcLink.offer(activity,"PDF saved",made[0],"application/pdf"); else Md.toast(over,"Could not save the PDF"); }); });
    }

    // Parts

    private void section(LinearLayout body,String name,String act,Runnable click) { LinearLayout head=row(); head.addView(Popup.section(activity,name),new LayoutParams(0,-2,1)); head.setMinimumHeight(dp(Md.TOUCH)); LayoutParams end=new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); end.setMargins(0,0,-dp(Md.EDGE),0); head.addView(Popup.icon(activity,"ic_add",act,click),end); body.addView(head,new LayoutParams(-1,-2)); body.addView(rule(activity),new LayoutParams(-1,dp(1))); }
    /** Returns the words at its end, or null without any. A line without a click only tells. */
    static TextView line(Activity activity,LinearLayout body,String name,String about,String right,Runnable click) {
        LinearLayout line=Popup.item(activity,"",name,about,click==null?()->{ }:click); TextView end=null; if(click==null) { line.setOnClickListener(null); line.setClickable(false); line.setBackground(null); } float density=activity.getResources().getDisplayMetrics().density;
        if(!right.isEmpty()) { end=Popup.text(activity,right,Type.BODY,Md.ON_SURFACE_VARIANT); end.setGravity(Gravity.RIGHT); LayoutParams size=new LayoutParams(-2,-2); size.setMargins(Math.round(Md.GAP*density),0,0,0); line.addView(end,size); line.setContentDescription(name+(about.isEmpty()?"":", "+about)+", "+right); }
        body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(activity),new LayoutParams(-1,Math.round(density))); return end;
    }
    static void choose(Activity activity,String title,String[] names,String now,java.util.function.IntConsumer take) { LinearLayout body=column(activity); Dialog[] page={null}; for(int i=0;i<names.length;i++) { int at=i; line(activity,body,names[i],"",names[i].equals(now)?"✓":"",()->{ page[0].dismiss(); take.accept(at); }); } page[0]=Popup.page(activity,title,scroll(activity,body),Popup.close("Cancel")); }
    static ScrollView scroll(Activity activity,View content) { ScrollView view=new ScrollView(activity); view.setVerticalScrollBarEnabled(false); view.addView(content); return view; }
    static View rule(Activity activity) { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); return view; }
    static LinearLayout column(Activity activity) { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

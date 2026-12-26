package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import org.json.JSONObject;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The Site screen: work measured by a contractor's rate list. The list comes from their COBIT, the measurements are
 * taken against its items under the project code, and the same file goes back for them to bill.
 */
final class SiteView extends LinearLayout {
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("EEE, dd MMM yyyy · h:mm a",Locale.ENGLISH);
    private static final String[] HEADS={"Description","Nos","Length","Breadth","Height/Depth","Quantity"};
    private static final float[] WIDTHS={3,.7f,1.1f,1.1f,1.5f,1.2f};

    private final Activity activity;
    private final SiteStore store;
    private final Runnable choose;
    /** The rate list or the measurements on show; null for the list of all. */
    private SiteFile open;
    private ScrollView scroll;
    private final Site site; private TextView gps;
    /** The project whose measurements are on show, by its id; empty for those under no project. */
    private String project=""; private final Directory directory;

    /** @param choose  opens the phone's file picker for a rate list, which then goes to `receive` */
    SiteView(Activity activity,Runnable choose) {
        super(activity); this.activity=activity; this.choose=choose; store=new SiteStore(activity); directory=new Directory(activity); site=new Site(activity,this::placed);
        setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); setPadding(dp(Md.MARGIN),0,dp(Md.upright(activity)?Md.MARGIN:Md.GAP),dp(Md.below>0?0:Md.MARGIN));
        showAll();
    }

    // Followed only while measurements are on show.
    @Override public void onVisibilityAggregated(boolean visible) { super.onVisibilityAggregated(visible); if(site!=null) site.listen(visible && gps!=null); }
    void answered() { site.answered(); if(open!=null) show(open); }
    private void placed() { if(gps!=null) { gps.setText(site.state()); gps.setTextColor(site.state().contains("±")?Md.SUCCESS:Md.ON_SURFACE_VARIANT); } }

    /** Back to the list; false if it is already showing. */
    boolean back() { if(open==null || !project.isEmpty()) return false; showAll(); return true; }

    /** The measurements of a project, or with an empty id those under none; then one of them, or a new one. */
    void project(String id) { project=id; showAll(); }
    void open(String id,SiteFile file) { project=id; show(file); }
    void begin(String id) { project(id); begin(); }
    private String named(String id) { Directory.Entry one=directory.find(Directory.Kind.PROJECT,id); return one==null?"No project":one.name(); }
    /** New measurements go under the project that is open. */
    private void add(SiteFile sheet) { store.save(sheet); store.place(sheet,project); show(sheet); }
    private void move(SiteFile sheet) {
        LinearLayout body=column(); Dialog[] page={null}; String now=directory.find(Directory.Kind.PROJECT,store.project(sheet))==null?"":store.project(sheet);
        java.util.function.Consumer<String> take=id->{ page[0].dismiss(); store.place(sheet,id); project=id; show(sheet); };
        option(body,"No project","",now.isEmpty()?"Now":"",()->take.accept("")); for(Directory.Entry one:directory.all(Directory.Kind.PROJECT)) option(body,one.name(),one.get("site"),one.id.equals(now)?"Now":"",()->take.accept(one.id));
        page[0]=Popup.page(activity,"Keep under",scroll(body),Popup.close("Cancel"));
    }

    /** A file picked here, or opened or shared from another app. */
    void receive(Uri from) {
        new Thread(()->{
            SiteFile read=null; String wrong="";
            try { java.io.InputStream in=activity.getContentResolver().openInputStream(from); if(in==null) throw new java.io.IOException("No file"); read=SiteFile.read(SharedFile.read(in)); }
            catch(SiteFile.Unusable no) { wrong=no.getMessage(); }
            catch(java.io.IOException | RuntimeException error) { android.util.Log.w("ARLU","Could not read the rate list",error); wrong="The file could not be opened."; }
            if(read!=null && read.measured()) wrong="This file has measurements in it already. The contractor opens it in COBIT to bill it.";
            SiteFile list=read; String no=wrong;
            activity.runOnUiThread(()->{
                if(activity.isDestroyed()) return;
                if(!no.isEmpty()) { Popup.show(activity,"Not a rate list",Popup.text(activity,no,Type.TITLE,Md.ON_SURFACE),560,Popup.close("Close")); return; }
                store.save(list); show(list); toast("Rate list added");
            });
        },"arlu-site").start();
    }

    /** Told whether an open list or sheet has the whole page, with a top bar of its own. */
    java.util.function.Consumer<Boolean> whole=on->{ };
    boolean opened() { return open!=null; }

    /** An agreement of the office is only for the project it was made for. */
    private List<SiteFile> lists() { List<SiteFile> all=store.lists(); Directory.Entry here=directory.find(Directory.Kind.PROJECT,project); String office=here==null?"":here.get(Esti.FACT); all.removeIf(one->Esti.of(one) && !one.get("id").equals("esti-"+office)); return all; }
    void reload() { if(open==null) showAll(); else show(open); }

    // The list of all

    void showAll() {
        open=null; removeAllViews(); scroll=null; gps=null; site.listen(false);
        List<SiteFile> lists=lists(),sheets=store.sheets(project,directory);
        whole.accept(false); boolean upright=Md.upright(activity); LinearLayout body=column(); if(upright) body.setPadding(0,0,0,dp(Popup.UNDER));
        else {
            LinearLayout header=row(); String[] names={"New measurement","Open rate list"}; Runnable[] actions={this::begin,choose};
            for(int i=0;i<2;i++) { LayoutParams size=new LayoutParams(0,-1,1); size.setMargins(i==0?0:dp(Md.GAP),0,0,0); header.addView(Popup.button(activity,names[i],Popup.TONAL,actions[i]),size); }
            addView(header,new LayoutParams(-1,dp(Md.HEAD)));
        }
        TextView under=single(label(named(project),Type.HEADLINE,Md.ON_SURFACE,600)); Md.heading(under); body.addView(under,new LayoutParams(-1,dp(Md.TOUCH)));
        if(lists.isEmpty() && sheets.isEmpty()) body.addView(Popup.empty(activity,"ic_ruler","Nothing to measure yet","Measure by the rate list your contractor sent from COBIT, or make your own items of work."));
        if(!sheets.isEmpty()) section(body,"Measurements");
        for(SiteFile one:sheets) entry(body,title(one),(one.own()?"Own items":one.get("code"))+(one.get("client").isEmpty()?"":" · "+one.get("client"))+" · "+(one.correction()?"Correction copy, "+count(one.changed(),"change"):count(one.rows.size(),"measurement"))+(one.sealed()==0?"":" · "+one.sealed()+" on site"),Esti.of(one)?Esti.state(activity,one):one.sent==0?"":"Sent "+stamp(one.sent),one);
        if(!lists.isEmpty()) section(body,"Rate lists");
        for(SiteFile one:lists) entry(body,called(one),(Esti.of(one) || one.get("contractor").isEmpty()?"":one.get("contractor")+" · ")+contract(one)+" · "+count(one.items.size(),"item"),stamp(one.made),one);
        if(upright && !lists.isEmpty()) { LayoutParams end=new LayoutParams(-2,dp(Md.TOUCH)); body.addView(action("Open another rate list",Md.PRIMARY,choose),end); }
        ScrollView all=scroll(body); addView(upright?Popup.floating(activity,all,Popup.fab(activity,"ic_add","New measurement",this::begin),0):all,new LayoutParams(-1,0,1));
    }
    private void section(LinearLayout body,String name) { body.addView(Popup.section(activity,name)); body.addView(rule(),new LayoutParams(-1,dp(1))); }
    private void entry(LinearLayout body,String title,String detail,String right,SiteFile file) {
        LinearLayout line=row(),words=column(); line.setPadding(0,dp(8),0,dp(8)); line.setMinimumHeight(dp(Md.TOUCH)); line.setBackground(Md.press(activity,0));
        words.addView(single(label(title,Type.TITLE,Md.ON_SURFACE,600))); TextView more=single(label(detail,Type.BODY,Md.ON_SURFACE_VARIANT,400)); more.setPadding(0,dp(4),0,0); words.addView(more);
        line.addView(words,new LayoutParams(0,-2,1)); line.addView(label(right,Type.CAPTION,Md.OUTLINE,400)); line.setOnClickListener(v->show(file));
        LayoutParams size=new LayoutParams(-1,-2); body.addView(line,size); body.addView(rule(),new LayoutParams(-1,dp(1)));
    }
    static String title(SiteFile sheet) { return sheet.work()+(sheet.name.isEmpty()?"":" · "+sheet.name); }
    /** The office has an agreement with each contractor; the project is known. */
    private static String called(SiteFile list) { return Esti.of(list)?list.get("contractor"):list.work(); }
    private static String contract(SiteFile file) { return Esti.of(file)?"Office agreement "+file.get("version"):("Contract "+file.get("number")).trim()+" v"+file.get("version"); }
    private static String count(int count,String one) { return count+" "+one+(count==1?"":"s"); }

    /** Asks which rate list, if there are several, and then for the project code. */
    private void begin() {
        List<SiteFile> lists=lists();
        LinearLayout body=column(); Dialog[] page={null};
        option(body,"Your own items","Make the items of work yourself","",()->{ page[0].dismiss(); own(); });
        for(SiteFile one:lists) option(body,called(one),(Esti.of(one) || one.get("contractor").isEmpty()?"":one.get("contractor")+" · ")+contract(one),"",()->{ page[0].dismiss(); askCode(one); });
        option(body,"Open a rate list","A file from COBIT","",()->{ page[0].dismiss(); choose.run(); });
        page[0]=Popup.page(activity,"Measure by",scroll(body),Popup.close("Cancel"));
    }

    // Items made here, without a rate list

    private void own() {
        if(!project.isEmpty()) { add(store.own(named(project))); return; }
        ask("Name of the work","Such as House for Rao","","Start",typed->{ if(typed.isEmpty()) return "Enter a name"; add(store.own(typed)); return null; });
    }
    private void make() {
        SiteFile sheet=open; ask("Item of work","Such as Brick work 9″","","Next",200,typed->{
            if(typed.isEmpty()) return "Enter the item of work"; for(SiteFile.Item one:sheet.items) if(one.name.equalsIgnoreCase(typed)) return "This item is here already";
            unit("",unit->{ SiteFile.Item item=new SiteFile.Item(UUID.randomUUID().toString(),typed,unit,"",new Shape()); sheet.items.add(item); keep(sheet); measure(item,null); }); return null;
        });
    }
    private void unit(String now,java.util.function.Consumer<String> take) {
        LinearLayout body=column(); Dialog[] page={null};
        for(Units.Unit one:Units.all(open.imperial)) option(body,one.name,one.dimensions==0?"Nos only":one.dimensions==1?"Length":one.dimensions==2?"Two sizes":"Three sizes",one.name.equals(now)?"Now":"",()->{ page[0].dismiss(); take.accept(one.name); });
        page[0]=Popup.page(activity,"Measured in",scroll(body),Popup.close("Cancel"));
    }
    private void change(SiteFile.Item item) {
        SiteFile sheet=open; int taken=sheet.rows(item.key).size();
        choices(item.name,new String[]{"Rename","Change the unit","Delete the item"},
            ()->ask("Item of work","Such as Brick work 9″",item.name,"Save",200,typed->{ if(typed.isEmpty()) return "Enter the item of work"; put(sheet,item,typed,item.unit); return null; }),
            ()->unit(item.unit,unit->put(sheet,item,item.name,unit)),
            ()->Popup.confirm(activity,"Delete this item?",taken==0?"Nothing is measured for it.":"Its "+count(taken,"measurement")+" go with it.","Keep","Delete",()->{ sheet.rows.removeIf(one->one.key.equals(item.key)); sheet.items.remove(item); keep(sheet); }));
    }
    private void put(SiteFile sheet,SiteFile.Item item,String name,String unit) { sheet.items.set(sheet.items.indexOf(item),new SiteFile.Item(item.key,name,unit,item.rate,item.shape)); keep(sheet); }
    private void askCode(SiteFile list) {
        // The office chose the project already.
        if(Esti.of(list)) { SiteFile bill=store.start(list,list.get("code")); JSONObject agreement=Esti.agreement(activity,bill); if(agreement!=null) bill.name="RA bill "+agreement.optInt("NextBill")+", "+list.get("contractor"); if(bill.name.length()>60) bill.name=bill.name.substring(0,60); bill.imperial=list.items.stream().filter(one->one.unit.contains("ft")).count()*2>list.items.size(); add(bill); return; }
        ask("Project code","The code the contractor gave for "+list.work(),"","Start",typed->{
            if(typed.isEmpty()) return "Enter the project code";
            if(!SiteFile.same(typed,list.get("code"))) return "That is not the code of this rate list. Ask the contractor for it.";
            add(store.start(list,typed)); return null;
        });
    }
    private void rename() { SiteFile sheet=open; ask("Name of the measurements","Such as Ground floor or First bill",sheet.name,"Save",typed->{ sheet.name=typed; keep(sheet); return null; }); }

    /** One field with the keyboard. What `take` returns is shown as wrong and keeps the page open. */
    private void ask(String title,String hint,String value,String act,java.util.function.Function<String,String> take) { ask(title,hint,value,act,60,take); }
    private void ask(String title,String hint,String value,String act,int most,java.util.function.Function<String,String> take) { Popup.ask(activity,title,hint,value,act,most,take); }

    // One of them

    private void show(SiteFile file) {
        int at=scroll!=null && open!=null && same(open,file)?scroll.getScrollY():0;
        open=file; removeAllViews(); gps=null;
        whole.accept(true); LinearLayout header=row(); LayoutParams first=new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); first.setMargins(-dp(Md.EDGE),0,0,0); if(!Md.upright(activity)) header.addView(Popup.icon(activity,"ic_back","Back to all measurements",this::showAll),first);
        TextView title=single(label(file.measured()?title(file):called(file),Type.TITLE,Md.ON_SURFACE,600)); header.addView(title,new LayoutParams(0,-1,1));
        // Upright, what can be done with it stands in a row of its own.
        boolean upright=Md.upright(activity); LinearLayout tools=upright?row():header;
        if(file.measured()) {
            header.addView(action(file.name.isEmpty()?"Name":"Rename",Md.PRIMARY,this::rename),new LayoutParams(-2,-1));
            tools.addView(Popup.segments(activity,new String[]{"Metric","Imperial"},file.imperial?1:0,false,one->{ file.imperial=one==1; store.rememberUnit(file.imperial); keep(file); }),new LayoutParams(-2,-2)); if(upright) { TextView under=action(named(store.project(file)),Md.PRIMARY,()->move(file)); under.setSingleLine(true); under.setEllipsize(android.text.TextUtils.TruncateAt.END); under.setContentDescription("Kept under "+under.getText()+", change"); tools.addView(under,new LayoutParams(0,-1,1)); }
            tools.addView(Popup.button(activity,"Send",Popup.FILLED,()->send(file)),new LayoutParams(-2,dp(Md.TOUCH)));
        } else header.addView(Popup.button(activity,"Measure",Popup.FILLED,()->askCode(file)),new LayoutParams(-2,dp(Md.TOUCH)));
        header.addView(Popup.icon(activity,"ic_trash","Delete",()->Popup.confirm(activity,file.measured()?"Delete these measurements?":"Delete this rate list?",file.measured()?"They cannot be brought back.":"Measurements taken by it stay.","Keep","Delete",()->{ store.delete(file); showAll(); })),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)));
        addView(header,new LayoutParams(-1,dp(Md.HEAD))); if(upright && file.measured()) addView(tools,new LayoutParams(-1,dp(Md.TOUCH)));
        List<String> about=new ArrayList<>(); if(file.own()) about.add("Own items"); else if(file.measured()) about.add("Project "+file.get("code")); for(String one:new String[]{file.get("client"),file.get("site"),file.get("contractor"),file.own()?"":contract(file)}) if(!one.isEmpty()) about.add(one);
        if(file.measured() && file.sent!=0 && !Esti.of(file)) about.add("Sent "+stamp(file.sent)); if(file.measured() && !Esti.state(activity,file).isEmpty()) about.add(0,Esti.state(activity,file));
        TextView detail=single(label(String.join(" · ",about),Type.CAPTION,Md.OUTLINE,400));
        if(!file.measured()) { detail.setPadding(dp(4),dp(4),0,dp(4)); addView(detail); }
        else {
            LinearLayout line=row(); line.setPadding(dp(4),0,0,0);
            if(upright) { detail.setMaxLines(2); detail.setPadding(dp(4),dp(4),0,0); addView(detail); } else line.addView(detail,new LayoutParams(0,-2,1));
            if(file.correction()) { TextView copy=label("Correction copy, "+count(file.changed(),"change"),Type.CAPTION,Md.WARNING,600); copy.setPadding(dp(Md.PAD),0,dp(Md.PAD),0); line.addView(copy); }
            else line.addView(action("Correction copy",Md.PRIMARY,()->correct(file)),new LayoutParams(-2,-1));
            if(upright) line.addView(new View(activity),new LayoutParams(0,1,1));
            gps=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,500); gps.setPadding(dp(Md.GAP),0,dp(4),0); line.addView(gps);
            com.google.android.material.materialswitch.MaterialSwitch tag=new com.google.android.material.materialswitch.MaterialSwitch(activity); Md.style(tag); tag.setChecked(site.on()); tag.setContentDescription("Tag measurements with GPS"); tag.setOnCheckedChangeListener((button,on)->site.turn(on)); line.addView(tag,new LayoutParams(-2,-2));
            addView(line,new LayoutParams(-1,dp(Md.TOUCH))); placed();
        } addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout body=column(); if(file.measured()) sheet(body,file); else rates(body,file);
        ScrollView now=scroll=scroll(body); addView(now,new LayoutParams(-1,0,1)); site.listen(gps!=null && isShown()); if(at>0) now.post(()->now.scrollTo(0,at));
    }
    private static boolean same(SiteFile one,SiteFile other) { return one.sheet.equals(other.sheet) && one.get("contract").equals(other.get("contract")); }

    private void rates(LinearLayout body,SiteFile file) {
        Table table=new Table(activity,new float[]{.5f,4,1.1f,1.4f},"clrr").head("Sl","Item of work","Unit","Rate ₹");
        for(int i=0;i<file.items.size();i++) { SiteFile.Item item=file.items.get(i); table.row(Md.ON_SURFACE,null,String.valueOf(i+1),Table.two(activity,item.name,item.shape.about(item.unit,item.name,true)),item.unit,item.rate); }
        body.addView(table,new LayoutParams(-1,-2));
    }

    private void sheet(LinearLayout body,SiteFile file) {
        boolean upright=Md.upright(activity); int number=0; java.util.Map<String,JSONObject> works=Esti.works(Esti.agreement(activity,file)); BigDecimal bill=BigDecimal.ZERO;
        for(SiteFile.Item item:file.items) {
            List<SiteFile.Row> rows=file.rows(item.key); if(rows.isEmpty() && !file.own()) continue;
            Units.Unit unit=Units.of(item); BigDecimal sum=BigDecimal.ZERO; boolean wrong=false; int at=0;
            Table table=new Table(activity,upright?new float[]{2.1f,.7f,1.1f,1.1f,1.1f,1.2f}:WIDTHS,"lrrrrr").title(++number+".  "+item.name,"",file.own()?new View[]{Popup.icon(activity,"ic_edit","Change "+item.name,()->change(item))}:new View[0]).head(upright?new String[]{"Description","Nos","L","B","H","Qty"}:HEADS);
            for(SiteFile.Row one:rows) {
                String quantity; boolean bad=false;
                try { BigDecimal value=Units.quantity(one.cells,unit); quantity=one.mark.gone()?"removed":value==null?"":ArchiCalc.number(value); if(value!=null && !one.mark.gone()) sum=sum.add(value); } catch(IllegalArgumentException | ArithmeticException no) { quantity="Check"; bad=wrong=true; }
                at++; String said=Measurement.plain(one.cells[0]); String[] called=item.shape.names(item.unit,item.name); CharSequence[] sizes=new CharSequence[3]; for(int c=0;c<3;c++) sizes[c]=Table.size(activity,size(item,c+2,one.cells),one.cells[0],c+2,called[c]);
                LinearLayout line=table.row(bad?Md.ERROR:Md.ON_SURFACE,()->tapped(item,one),said.isEmpty()?"Measurement "+at:said,one.cells[1],sizes[0],sizes[1],sizes[2],quantity);
                TextView why=marks(item,one); if(why!=null) table.addView(why,new LayoutParams(-1,-2)); if(!one.mark.change.isEmpty()) { line.setBackground(Md.press(activity,Md.NOTICE,0)); why.setBackgroundColor(Md.NOTICE); }
                if(one.mark.gone()) Table.strike(line);
            }
            TextView add=action("Add",Md.PRIMARY,()->measure(item,null)); add.setContentDescription("Add a measurement to "+item.name); table.foot(add,"",wrong?unit.needs():ArchiCalc.number(sum)+" "+unit.name,wrong?Md.ERROR:Md.ON_SURFACE);
            JSONObject work=works.get(item.key); if(Esti.of(file)) bill=bill.add(EstiBill.amount(sum,item.rate));
            if(work!=null) { BigDecimal before=Esti.number(work,"PreviousQuantity"),agreed=Esti.number(work,"AgreedQuantity"),all=(before==null?BigDecimal.ZERO:before).add(sum); boolean over=agreed!=null && all.compareTo(agreed)>0; TextView told=label((before==null || before.signum()==0?"":"Billed before "+ArchiCalc.number(before)+" · up to date "+ArchiCalc.number(all)+" · ")+(agreed==null?"":over?"over the agreed "+ArchiCalc.number(agreed)+" · ":"agreed "+ArchiCalc.number(agreed)+" · ")+"₹"+item.rate,Type.CAPTION,over?Md.WARNING:Md.ON_SURFACE_VARIANT,400); told.setPadding(dp(Md.PAD),0,dp(Md.PAD),dp(Md.GAP)); table.addView(told,new LayoutParams(-1,-2)); }
            LayoutParams room=new LayoutParams(-1,-2); room.setMargins(0,0,0,dp(Md.GAP)); body.addView(table,room);
        }
        if(number>0 && Esti.of(file)) RecordView.line(activity,body,"This bill","As measured, at agreed rates before tax. The office certifies it.",Record.Fees.money(bill),null);
        if(number==0) body.addView(Popup.empty(activity,"ic_ruler","Nothing measured yet",file.own()?"Add an item of work, and then its sizes.":"Add an item of work from the rate list, and then its sizes."));
        com.google.android.material.button.MaterialButton more=Popup.button(activity,"Add item of work",Popup.TONAL,()->{ if(file.own()) make(); else pick(file); }); LayoutParams middle=new LayoutParams(-2,dp(Md.TOUCH)); middle.gravity=Gravity.CENTER_HORIZONTAL; body.addView(more,middle);
    }
    private String size(SiteFile.Item item,int cell,String[] cells) { return item.shape.show(item.unit,item.name,cell,cells[cell],open.imperial); }
    private String sizes(SiteFile.Item item,String[] cells) { StringBuilder text=new StringBuilder(cells[1]); for(int i=2;i<5;i++) if(!cells[i].isEmpty()) text.append(text.length()==0?"":" × ").append(size(item,i,cells)); return text.toString(); }
    /** What is known of a measurement besides its figures; null if nothing. */
    private TextView marks(SiteFile.Item item,SiteFile.Row row) {
        android.text.SpannableStringBuilder text=new android.text.SpannableStringBuilder(); Mark mark=row.mark;
        if(mark.change.equals(Mark.ADDED)) say(text,"Added in this copy",Md.WARNING); if(mark.gone()) say(text,"Taken out in this copy",Md.WARNING);
        if(mark.change.equals(Mark.CHANGED)) say(text,"Changed. Was: "+(mark.was[0].isEmpty() || mark.was[0].equals(row.cells[0])?"":mark.was[0]+", ")+sizes(item,mark.was)+(mark.wasSeal==null?"":", on site "+mark.wasSeal.when()),Md.WARNING);
        if(mark.seal!=null) say(text,"On site, "+mark.seal.about(),Md.SUCCESS);
        if(text.length()==0) return null;
        TextView why=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,500); why.setText(text); why.setPadding(dp(Md.PAD),0,dp(Md.PAD),dp(Md.GAP)); why.setOnClickListener(v->tapped(item,row)); return why;
    }
    private static void say(android.text.SpannableStringBuilder text,String words,int color) { if(text.length()>0) text.append("     "); int from=text.length(); text.append(words); text.setSpan(new android.text.style.ForegroundColorSpan(color),from,text.length(),0); }

    /** Figures taken on site are not simply changed: this says what can be done instead. */
    private void tapped(SiteFile.Item item,SiteFile.Row row) {
        SiteFile sheet=open;
        if(row.mark.gone()) { choices("Taken out in this copy",new String[]{"Put it back"},()->{ row.mark.back(); keep(sheet); }); return; }
        if(sheet.correction() || row.mark.seal==null) { measure(item,row); return; }
        choices("Taken on site, "+row.mark.seal.when(),new String[]{"Edit the description","Make a correction copy","Edit without the GPS tag"},
            ()->ask("Description","What was measured",row.cells[0],"Save",300,typed->{ row.cells[0]=typed; keep(sheet); return null; }),()->correct(sheet),
            ()->Popup.confirm(activity,"Take the GPS tag off?","The figures can then be edited, and nothing shows any more that they were taken on site. To keep the original, make a correction copy.","Keep it","Take it off",()->{ row.mark.seal=null; keep(sheet); measure(item,row); }));
    }
    private void choices(String title,String[] names,Runnable... actions) {
        LinearLayout body=column(); Dialog[] page={null}; for(int i=0;i<names.length;i++) { Runnable run=actions[i]; option(body,names[i],"","",()->{ page[0].dismiss(); run.run(); }); }
        page[0]=Popup.show(activity,title,body,560,Popup.close("Close"));
    }
    private void correct(SiteFile sheet) { if(sheet.rows.isEmpty()) { toast("Nothing is measured yet"); return; } SiteFile copy=sheet.correct(UUID.randomUUID().toString(),System.currentTimeMillis()); add(copy); toast("Correction copy made. The original stays as it is."); }

    /** Chooses an item of the rate list and opens its first or next measurement. */
    private void pick(SiteFile file) {
        LinearLayout body=column(); Dialog[] page={null};
        for(SiteFile.Item item:file.items) { int taken=file.rows(item.key).size(); option(body,item.name,"per "+item.unit,taken==0?"":taken+" taken",()->{ page[0].dismiss(); measure(item,null); }); }
        page[0]=Popup.page(activity,"Which item of work?",scroll(body),Popup.close("Close"));
    }
    private void option(LinearLayout body,String title,String detail,String right,Runnable click) {
        LinearLayout line=row(); line.setPadding(dp(4),dp(8),dp(4),dp(8)); line.addView(label(title,Type.TITLE,Md.ON_SURFACE,500),new LayoutParams(0,-2,1));
        if(!right.isEmpty()) { TextView end=label(right,Type.CAPTION,Md.PRIMARY,500); end.setPadding(dp(12),0,0,0); line.addView(end); } TextView more=label(detail,Type.BODY,Md.ON_SURFACE_VARIANT,400); more.setPadding(dp(12),0,0,0); line.addView(more);
        line.setMinimumHeight(dp(40)); line.setOnClickListener(v->click.run()); body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
    }

    /** Takes a measurement of this item, or changes one, with the same keypad as in Notes. */
    private void measure(SiteFile.Item item,SiteFile.Row row) {
        SiteFile sheet=open; List<SiteFile.Row> before=sheet.rows(item.key); List<String[]> taken=new ArrayList<>(); for(SiteFile.Row one:before) taken.add(one.mark.gone()?null:one.cells); String[] start=row==null?new String[]{"","","","",""}:row.cells.clone();
        MeasureEditor.show(activity,row==null?before.size()+1:before.indexOf(row)+1,sheet.imperial,row==null,start,new MeasureEditor.Work(item.shape,item.unit,item.name,cells->{ Units.Unit unit=Units.of(item); try { BigDecimal value=Units.quantity(cells,unit); return value==null?"":"= "+ArchiCalc.number(value)+" "+unit.name; } catch(IllegalArgumentException | ArithmeticException missing) { return "…"; } }),item.name,taken,new MeasureEditor.Result() {
            @Override public void save(String[] cells,boolean another) {
                boolean empty=String.join("",cells).isEmpty();
                SiteFile.Row now=row!=null?row:new SiteFile.Row(item.key,UUID.randomUUID().toString(),cells); Seal fresh=empty?null:site.seal(sheet.place(now),item.key,cells);
                if(!empty && site.on() && fresh==null) toast("Saved without a GPS tag: "+site.state());
                if(row!=null) { row.mark.edit(row.cells,cells,sheet.correction(),fresh); row.cells=cells; } else if(!empty) { now.mark.seal=fresh; if(sheet.correction()) now.mark.change=Mark.ADDED; sheet.rows.add(now); }
                keep(sheet);
                try { Units.quantity(cells,Units.of(item)); } catch(IllegalArgumentException | ArithmeticException no) { toast(Units.of(item).needs()); }
                if(another) measure(item,null);
            }
            @Override public void delete() { if(!sheet.correction() || row.mark.remove()) sheet.rows.remove(row); else { if(row.mark.was!=null) { row.cells=row.mark.was; row.mark.seal=row.mark.wasSeal; row.mark.back(); } row.mark.change=Mark.GONE; } keep(sheet); }
        }).setOnDismissListener(closed->Md.fill(activity));
    }
    private void keep(SiteFile sheet) { store.save(sheet); if(open==sheet) show(sheet); }


    /** Saves the file for the contractor in Downloads and offers to send it. */
    private void send(SiteFile file) {
        if(Esti.of(file)) { String no=Esti.send(activity,file); if(!no.isEmpty()) { toast(no); return; } file.sent=System.currentTimeMillis(); keep(file); Esti.now(activity,()->((ArtoActivity)activity).synced(),(wrong,count)->{ if(open==file) show(file); toast(wrong.isEmpty()?"Sent to the office":"It goes when the office can be reached. "+wrong); }); return; }
        if(android.os.Build.VERSION.SDK_INT<29) { toast("Sending needs Android 10"); return; }
        if(file.rows.isEmpty()) { toast("Nothing is measured yet"); return; }
        for(SiteFile.Row row:file.rows) try { Units.quantity(row.cells,Units.of(file.item(row.key))); } catch(IllegalArgumentException | ArithmeticException no) { toast("Correct the measurements marked Check first"); return; }
        // There is no contract to bill these by, so they go as a PDF for people to read.
        if(file.own()) {
            try { PcLink.offer(activity,"PDF saved",NotePdf.export(activity,file),"application/pdf"); file.sent=System.currentTimeMillis(); keep(file); }
            catch(java.io.IOException | RuntimeException error) { android.util.Log.w("ARLU","Could not make the PDF",error); toast("Could not make the PDF"); } return;
        }
        long before=file.sent; file.sent=System.currentTimeMillis();
        try { Uri saved=Backup.save(activity,file.fileName(),file.text()); keep(file); PcLink.offer(activity,"Measurements saved",saved,"application/json"); }
        catch(java.io.IOException | RuntimeException error) { file.sent=before; android.util.Log.w("ARLU","Could not save the measurements",error); toast("Could not save the file"); }
    }

    // Parts

    private void toast(String message) { Md.toast(this,message); }
    private static String stamp(long time) { return STAMP.format(Instant.ofEpochMilli(time).atZone(PersonalData.HOSPET)); }
    private static TextView single(TextView text) { text.setMaxLines(1); text.setEllipsize(TextUtils.TruncateAt.END); return text; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private View rule() { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); return view; }
    private ScrollView scroll(View content) { ScrollView view=new ScrollView(activity); view.setVerticalScrollBarEnabled(false); view.addView(content); view.setClipToPadding(false); view.setPadding(0,0,0,dp(Md.below)); return view; }
    private TextView label(String value,float size,int color,int weight) {
        TextView text=new TextView(activity); text.setText(value); text.setTextSize(size); text.setTextColor(color); Md.face(text,weight); text.setGravity(Gravity.CENTER_VERTICAL); text.setIncludeFontPadding(false); return text;
    }
    private TextView action(String value,int color,Runnable click) {
        TextView sign=Popup.sign(activity,value,color,click); if(sign!=null) return sign;
        TextView text=Md.button(activity,0,color); text.setText(value); text.setTextSize(Type.BODY); Md.face(text,500); text.setPadding(dp(12),0,dp(12),0); text.setOnClickListener(v->click.run()); return text;
    }
}

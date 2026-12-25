package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Minutes of a meeting, a site visit, or the snag list of a project, open to be written. */
final class ReportView extends LinearLayout {
    private static final DateTimeFormatter WHEN=DateTimeFormatter.ofPattern("EEE, d MMM yyyy · h:mm a",Locale.ENGLISH),DAY=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH);
    private final Activity activity; private final ReportStore store; private final Directory directory; private final PersonalData tasks; private final Site site;
    private Report open; private Directory.Entry project; private ScrollView scroll; private boolean closed; private TextView gps;
    /** The strip of the item that is open for writing, drawn again when a photo has come. */
    private Runnable strip=()->{ };
    /** The report and the item that photos are being picked for. It outlasts the app being put away meanwhile. */
    private String pending=""; private int taking;
    /** Opens the camera, and hands over each photo taken with it. */
    Consumer<Consumer<byte[]>> camera=take->{ };
    /** Starts the phone's picker of pictures. */
    Runnable pictures=()->{ };
    /** What is in front, where a word to the user is seen. */
    private View front=this;
    void say(String words) { Md.toast(front,words); }
    /** Leaves for the project. */
    Runnable leave=()->{ };

    ReportView(Activity activity) {
        super(activity); this.activity=activity; store=new ReportStore(activity); directory=new Directory(activity); tasks=new PersonalData(activity); site=new Site(activity,this::placed);
        setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),0);
    }

    // Followed only while a page that takes photos is on show.
    @Override public void onVisibilityAggregated(boolean visible) { super.onVisibilityAggregated(visible); if(site!=null) site.listen(visible && gps!=null); }
    private void placed() { if(gps!=null) { String now=site.state().replace("GPS ","").replace("GPS",""); gps.setText(now); gps.setVisibility(now.isEmpty()?GONE:VISIBLE); gps.setTextColor(site.state().contains("±")?Md.SUCCESS:Md.ON_SURFACE_VARIANT); } }
    void answered() { site.answered(); if(open!=null) draw(); }
    String title() { return open==null?"":open.kind.title; }

    /** @param one null for a new one; the snag list is always the same */
    void open(Directory.Entry project,Report.Kind kind,Report one,boolean begin) {
        this.project=project; closed=false; scroll=null; open=kind==Report.Kind.SNAGS?store.snags(project.id):one==null?store.begin(project.id,kind):store.find(one.id); if(open==null) open=store.begin(project.id,kind);
        if(one==null && kind==Report.Kind.MINUTES) open.set("place",project.get("site")); draw(); if(begin && kind==Report.Kind.SNAGS) write(null,Report.Part.SNAG);
    }
    /** The minutes of a meeting in the schedule: those there are, or new ones. */
    void meeting(Directory.Entry project,PersonalData.Entry meeting) {
        Report one=store.begin(project.id,Report.Kind.MINUTES); one.at=meeting.time; one.set("title",meeting.text); one.set("meeting",meeting.id); one.set("place",project.get("site")); store.save(one); open(project,one.kind,one,false);
    }
    void reload() { if(open!=null) { Report now=store.find(open.id); if(now!=null) open=now; draw(); } }
    String place() { return open==null || project==null?"":project.id+"|"+open.kind.name()+"|"+open.id; }
    /** Opens again what was open before Android put the app away. */
    boolean place(String text) {
        String[] parts=text.split("\\|"); if(parts.length!=3) return false; Directory.Entry of=directory.find(Directory.Kind.PROJECT,parts[0]); Report one=store.find(parts[2]); if(of==null || one==null) return false; open(of,one.kind,one,false); return true;
    }

    private void keep() { store.save(open); draw(); }
    private void draw() {
        settle(); int at=scroll==null?0:scroll.getScrollY(); removeAllViews(); gps=null; LinearLayout body=column(),head=row(); boolean snags=open.kind==Report.Kind.SNAGS;
        TextView name=text(snags?project.name():open.name(),Type.HEADLINE,Md.ON_SURFACE); Md.face(name,600); name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END); Md.heading(name); head.addView(name,new LayoutParams(0,-2,1)); head.setMinimumHeight(dp(Md.TOUCH));
        if(!open.items.isEmpty()) head.addView(Popup.icon(activity,"ic_share","Share PDF",this::share),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)));
        if(!snags && store.find(open.id)!=null) head.addView(Popup.icon(activity,"ic_trash","Delete",this::delete),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)));
        LayoutParams edge=new LayoutParams(-1,-2); edge.setMargins(0,0,-dp(Md.EDGE),0); addView(head,edge);
        if(snags) snags(body); else written(body); if(!open.get("office").isEmpty()) line(body,"From the office",open.get("office"),"",()->{ });
        scroll=new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.setClipToPadding(false); scroll.setPadding(0,0,0,dp(Md.below+Popup.UNDER)); scroll.addView(body);
        addView(snags?Popup.floating(activity,scroll,Popup.fab(activity,"ic_add","New snag",()->write(null,Report.Part.SNAG)),0):scroll,new LayoutParams(-1,0,1)); site.listen(gps!=null && isShown()); ScrollView shown=scroll; if(at>0) shown.post(()->shown.scrollTo(0,at));
    }

    // Minutes and site visits

    private void written(LinearLayout body) {
        boolean visit=open.kind==Report.Kind.VISIT; fact(body,visit?"Purpose":"Title","title",120); ZonedDateTime at=Instant.ofEpochMilli(open.at).atZone(PersonalData.HOSPET); line(body,"Date","",WHEN.format(at),()->DateTimePopup.date(activity,at.toLocalDate(),day->DateTimePopup.time(activity,at.toLocalTime(),time->{ open.at=ZonedDateTime.of(day,time.withSecond(0).withNano(0),PersonalData.HOSPET).toInstant().toEpochMilli(); keep(); })));
        if(visit) gps(body); else fact(body,"Place","place",200);
        part(body,"Present",this::present); for(String one:open.people) {
            LinearLayout line=Popup.item(activity,"",one,"",()->Popup.ask(activity,"Present","Name",one,"Save",120,typed->{ int place=open.people.indexOf(one); if(place>=0) { if(typed.isEmpty()) open.people.remove(place); else open.people.set(place,typed); } keep(); return null; }));
            LayoutParams end=new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); end.setMargins(0,0,-dp(Md.EDGE),0); line.addView(Popup.icon(activity,"ic_close","Take out "+one,()->{ open.people.remove(one); keep(); }),end); body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
        }
        for(Report.Part part:open.kind.parts) { part(body,part.many,()->write(null,part)); for(Report.Item one:open.of(part)) item(body,one); }
    }
    private void fact(LinearLayout body,String name,String key,int most) { String value=open.get(key); boolean tall=value.length()>26; line(body,name,tall?value:"",tall?"":value.isEmpty()?"Add":value,()->Popup.ask(activity,name,name,value,"Save",most,typed->{ open.set(key,typed); keep(); return null; })); }

    /** Those of the project who are not in yet, and anyone else by name. */
    private void present() {
        LinearLayout list=column(); Dialog[] page={null}; Consumer<String> take=who->{ if(!open.people.contains(who)) open.people.add(who); keep(); };
        line(list,"Someone else","","",()->{ page[0].dismiss(); Popup.ask(activity,"Present","Name","","Save",120,typed->{ if(typed.isEmpty()) return "Enter a name"; take.accept(typed); return null; }); });
        List<String[]> known=new ArrayList<>(); known.add(new String[]{Profile.me(activity),"Architect"}); Directory.Entry client=directory.find(Directory.Kind.CLIENT,project.get("client")); if(client!=null) known.add(new String[]{client.name(),"Client"});
        for(Directory.Entry one:directory.with(project)) known.add(new String[]{one.name(),!one.get("trade").isEmpty()?one.get("trade"):one.kind==Directory.Kind.CONSULTANT?"Consultant":"Contractor"});
        for(String[] one:known) { String who=one[0].equals(one[1])?one[0]:one[0]+", "+one[1]; if(!open.people.contains(who)) line(list,one[0],one[0].equals(one[1])?"":one[1],"",()->{ page[0].dismiss(); take.accept(who); }); }
        page[0]=Popup.page(activity,"Present",scroll(list),Popup.close("Cancel"));
    }

    // Snags

    private void snags(LinearLayout body) {
        gps(body); LinearLayout.LayoutParams wide=new LayoutParams(-1,dp(Md.TOUCH)); wide.setMargins(0,dp(4),0,0); body.addView(Popup.switcher(activity,new String[]{"Open "+open.open(),"Closed "+open.closed()},closed?1:0,at->{ closed=at==1; scroll=null; draw(); }),wide);
        Map<String,List<Report.Item>> rooms=open.rooms(!closed,closed,null); if(open.items.isEmpty()) body.addView(Popup.empty(activity,"ic_camera","No snags yet","Add each defect with its room, a photo and the contractor who puts it right."));
        for(Map.Entry<String,List<Report.Item>> room:rooms.entrySet()) { body.addView(Popup.section(activity,room.getKey().isEmpty()?"No room":room.getKey())); body.addView(rule(),new LayoutParams(-1,dp(1))); for(Report.Item one:room.getValue()) item(body,one); }
    }

    /** One line: a box to finish what somebody has to do, the words, who and by when, and the first photo. */
    private void item(LinearLayout body,Report.Item one) {
        LocalDate today=LocalDate.now(PersonalData.HOSPET); String owed=one.part.owed()?Report.owed(one,"Me",today):"",more=join(one.photos.size()>1?one.photos.size()+" photos":"",one.office.isEmpty()?"":"Office: "+one.office); boolean late=one.late(today);
        String about=join(one.closed==0?one.grade:"",owed,one.closed!=0?"Closed "+DAY.format(Instant.ofEpochMilli(one.closed).atZone(PersonalData.HOSPET)):late?"Late":"",more); LinearLayout line=Popup.item(activity,"",one.name(),about,()->write(one,one.part));
        if(one.closed!=0) ((TextView)((LinearLayout)line.getChildAt(0)).getChildAt(0)).setTextColor(Md.OUTLINE); if(late || one.closed==0 && one.grade.equals("Critical")) ((TextView)((LinearLayout)line.getChildAt(0)).getChildAt(1)).setTextColor(Md.ERROR);
        if(one.part.owed()) {
            CheckBox box=new MaterialCheckBox(activity); box.setChecked(one.closed!=0); box.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{Md.PRIMARY,Md.OUTLINE})); box.setPadding(0,0,0,0); box.setContentDescription("Finished: "+one.name());
            box.setOnCheckedChangeListener((button,on)->{ one.closed=on?System.currentTimeMillis():0; if(!one.task.isEmpty()) tasks.done(one.task,on); store.save(open); post(this::draw); }); LayoutParams first=new LayoutParams(dp(40),dp(Md.TOUCH)); first.setMargins(-dp(8),0,dp(4),0); line.addView(box,0,first);
        }
        if(!one.photos.isEmpty()) { ImageView view=thumb(one.photos.get(0)); view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); LayoutParams size=new LayoutParams(dp(40),dp(40)); size.setMargins(dp(8),dp(4),0,dp(4)); line.addView(view,size); }
        body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
    }
    private ImageView thumb(Report.Photo photo) { ImageView view=new ImageView(activity); view.setScaleType(ImageView.ScaleType.CENTER_CROP); view.setBackground(Md.shape(activity,Md.CONTAINER_HIGH)); view.setClipToOutline(true); Photos.show(view,photo.id); return view; }

    private void gps(LinearLayout body) {
        LinearLayout line=row(),words=column(); line.setMinimumHeight(dp(Md.TOUCH)); words.addView(text("GPS on photos",Type.TITLE,Md.ON_SURFACE)); gps=text("",Type.BODY,Md.ON_SURFACE_VARIANT); words.addView(gps); line.addView(words,new LayoutParams(0,-2,1));
        MaterialSwitch on=new MaterialSwitch(activity); Md.style(on); on.setChecked(site.on()); on.setContentDescription("GPS on photos"); on.setOnCheckedChangeListener((button,wanted)->site.turn(wanted)); line.addView(on,new LayoutParams(-2,dp(Md.TOUCH))); placed(); body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
    }

    // One of them, being written

    private void write(Report.Item old,Report.Part part) {
        Report.Item one=old!=null?old:new Report.Item(ReportStore.fresh(),part,System.currentTimeMillis()); boolean snag=part==Report.Part.SNAG; LinearLayout body=column(); Dialog[] page={null};
        EditText words=TextKeyboard.field(activity,one.text,""); words.setSingleLine(false); words.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); words.setShowSoftInputOnFocus(false); words.setHint(snag?"What is wrong":part==Report.Part.ORDER || part==Report.Part.ACTION?"What has to be done":"What was "+(part==Report.Part.NOTE?"said":part==Report.Part.DECISION?"decided":"seen"));
        words.setContentDescription(part.many); words.setGravity(Gravity.TOP); words.setPadding(dp(Md.INSET),dp(8),dp(Md.INSET),dp(8)); words.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)}); android.widget.FrameLayout about=new android.widget.FrameLayout(activity); about.addView(words,new android.widget.FrameLayout.LayoutParams(-1,-1));
        about.addView(Popup.icon(activity,"ic_mic","Say it",()->((MeasureEditor.Speaker)activity).dictate(said->{ String had=words.getText().toString().trim(); words.setText(had.isEmpty()?said:had+" "+said); words.setSelection(words.length()); })),new android.widget.FrameLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH),Gravity.RIGHT|Gravity.BOTTOM)); body.addView(about,new LayoutParams(-1,dp(120)));
        EditText room=snag?TextKeyboard.field(activity,one.room.isEmpty() && old==null && !open.rooms().isEmpty()?open.rooms().get(0):one.room,"Room, such as Kitchen"):null; EditText[] typing={words};
        if(snag) {
            room.setContentDescription("Room"); room.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)}); LayoutParams size=new LayoutParams(-1,dp(44)); size.setMargins(0,dp(8),0,0); body.addView(room,size); List<String> known=new ArrayList<>(open.rooms()); for(String name:new RecordStore(activity).rooms(project.id)) if(known.stream().noneMatch(name::equalsIgnoreCase)) known.add(name);
            if(!known.isEmpty() && (known.size()>1 || open.rooms().isEmpty())) { LinearLayout chips=row(); for(String name:known) { LayoutParams gap=new LayoutParams(-2,dp(Md.TOUCH)); gap.setMargins(0,0,dp(8),0); chips.addView(Popup.button(activity,name,Popup.TONAL,()->{ room.setText(name); room.setSelection(room.length()); }),gap); } HorizontalScrollView side=new HorizontalScrollView(activity); side.setHorizontalScrollBarEnabled(false); side.addView(chips); body.addView(side,new LayoutParams(-1,-2)); }
        }
        String[] owner={one.who},due={one.due},grade={one.grade};
        if(part.owed()) {
            LinearLayout controls=row(); TextView[] shown=new TextView[2]; Runnable name=()->{ shown[0].setText(owner[0].isEmpty()?snag || part==Report.Part.ORDER?"Contractor":"By whom":owner[0].equals(Report.ME)?"Me":owner[0]); LocalDate by=due[0].isEmpty()?null:LocalDate.parse(due[0]); shown[1].setText(by==null?"By when":DAY.format(by)); };
            shown[0]=Popup.button(activity," ",Popup.TONAL,()->whom(one,owner[0],part,who->{ owner[0]=who; name.run(); })); shown[1]=Popup.button(activity," ",Popup.TONAL,()->DateTimePopup.date(activity,due[0].isEmpty()?LocalDate.now(PersonalData.HOSPET).plusDays(7):LocalDate.parse(due[0]),day->{ due[0]=day.toString(); name.run(); }));
            TextView[] third={null}; if(snag) third[0]=Popup.button(activity,grade[0].isEmpty()?"Normal":grade[0],Popup.TONAL,()->RecordView.choose(activity,"Severity",new String[]{"Normal","Attention","Critical"},grade[0].isEmpty()?"Normal":grade[0],at->{ grade[0]=at==0?"":at==1?"Attention":"Critical"; third[0].setText(at==0?"Normal":grade[0]); }));
            for(TextView view:shown) { view.setSingleLine(true); view.setEllipsize(android.text.TextUtils.TruncateAt.END); } controls.addView(shown[0],new LayoutParams(0,dp(Md.TOUCH),1)); LayoutParams second=new LayoutParams(0,dp(Md.TOUCH),1); second.setMargins(dp(8),0,0,0); controls.addView(shown[1],second); if(snag) { LayoutParams last=new LayoutParams(0,dp(Md.TOUCH),1); last.setMargins(dp(8),0,0,0); third[0].setSingleLine(true); controls.addView(third[0],last); } LayoutParams size=new LayoutParams(-1,-2); size.setMargins(0,dp(8),0,0); body.addView(controls,size); name.run();
        }
        Runnable fill=()->{ one.text=words.getText().toString().trim(); if(snag) one.room=room.getText().toString().trim().replaceAll("\\s+"," "); one.who=owner[0]; one.due=due[0]; one.grade=grade[0]; };
        if(part.pictured()) {
            LinearLayout line=row(); HorizontalScrollView side=new HorizontalScrollView(activity); side.setHorizontalScrollBarEnabled(false); LinearLayout photos=row(); side.addView(photos);
            // Kept first, so that the photo has something to belong to whatever becomes of this page meanwhile.
            Runnable hold=()->{ fill.run(); add(one); store.save(open); }; String of=open.id;
            line.addView(Popup.icon(activity,"ic_camera","Take a photo",()->{ hold.run(); camera.accept(jpeg->{ String place=mark(); long at=System.currentTimeMillis(); taking++; Photos.later(()->kept(of,one.id,java.util.Collections.singletonList(()->jpeg),at,place)); }); }),new LayoutParams(dp(Md.TOUCH),dp(48))); line.addView(Popup.icon(activity,"ic_picture","Choose photos on this phone",()->{ hold.run(); pending=of+"|"+one.id; pictures.run(); }),new LayoutParams(dp(Md.TOUCH),dp(48))); line.addView(side,new LayoutParams(0,-2,1));
            strip=()->{ photos.removeAllViews(); for(Report.Photo photo:one.photos) { ImageView view=thumb(photo); view.setContentDescription("Photo "+photo.caption()); view.setOnClickListener(v->look(one,photo)); LayoutParams size=new LayoutParams(dp(48),dp(48)); size.setMargins(dp(8),0,0,0); photos.addView(view,size); } }; strip.run();
            LayoutParams size=new LayoutParams(-1,-2); size.setMargins(-dp(Md.EDGE),dp(8),0,dp(8)); body.addView(line,size);
        }
        Runnable commit=()->{ if(words.getText().toString().trim().isEmpty() && one.photos.isEmpty()) { Popup.wrong(activity,words,"Describe the "+part.one); return; } fill.run(); add(one); task(one); page[0].dismiss(); keep(); };
        TextKeyboard keyboard=new TextKeyboard(activity,()->typing[0],"Save",commit); for(EditText field:snag?new EditText[]{words,room}:new EditText[]{words}) { View.OnFocusChangeListener frame=field.getOnFocusChangeListener(); field.setOnFocusChangeListener((view,on)->{ frame.onFocusChange(view,on); if(on) { typing[0]=field; keyboard.follow(); } }); }
        body.addView(new View(activity),new LayoutParams(-1,0,1)); body.addView(keyboard,new LayoutParams(-1,dp(TextKeyboard.HEIGHT))); front=body; List<Popup.Action> actions=new ArrayList<>(); actions.add(Popup.close("Close"));
        if(open.items.contains(one)) actions.add(new Popup.Action("Delete",Popup.DANGER,()->{ Popup.confirm(activity,"Delete this "+part.one+"?",one.photos.isEmpty()?one.task.isEmpty()?"It cannot be brought back.":"Its task goes too.":"Its photos go too.","Keep","Delete",()->{ for(Report.Photo photo:one.photos) Photos.delete(activity,photo.id); if(!one.task.isEmpty()) { tasks.removeTask(one.task); tasks.removeFollowUp(one.task); } open.items.remove(one); page[0].dismiss(); keep(); }); return false; }));
        actions.add(new Popup.Action("Save",Popup.FILLED,()->{ commit.run(); return false; })); page[0]=Popup.page(activity,(old==null?"New ":"Edit ")+part.one,body,actions.toArray(new Popup.Action[0])); page[0].setOnDismissListener(gone->{ strip=()->{ }; front=this; if(taking==0 && one.text.isEmpty() && one.photos.isEmpty() && open.items.remove(one)) store.save(open); draw(); }); words.requestFocus(); keyboard.follow();
    }
    private void add(Report.Item one) { if(!open.items.contains(one)) open.items.add(one); }

    private void whom(Report.Item one,String now,Report.Part part,Consumer<String> take) {
        LinearLayout list=column(); Dialog[] page={null}; Set<String> names=new LinkedHashSet<>(); if(part==Report.Part.ACTION) names.add(Report.ME);
        for(Directory.Entry found:directory.with(project)) if(part==Report.Part.ACTION || found.kind==Directory.Kind.CONTRACTOR) names.add(found.name()); if(part==Report.Part.ACTION) { Directory.Entry client=directory.find(Directory.Kind.CLIENT,project.get("client")); if(client!=null) names.add(client.name()); String me=Profile.me(activity); for(String who:open.people) { String name=who.replaceFirst(", [^,]*$",""); if(!name.equals(me)) names.add(name); } }
        for(Report.Item other:open.items) if(!other.who.isEmpty()) names.add(other.who);
        line(list,"Someone else","","",()->{ page[0].dismiss(); Popup.ask(activity,"By whom","Name","","Save",120,typed->{ if(typed.isEmpty()) return "Enter a name"; take.accept(typed); return null; }); });
        for(String name:names) line(list,name.equals(Report.ME)?"Me":name,"",name.equals(now)?"✓":"",()->{ page[0].dismiss(); take.accept(name); }); if(!now.isEmpty()) line(list,"Nobody yet","","",()->{ page[0].dismiss(); take.accept(""); });
        page[0]=Popup.page(activity,"By whom",scroll(list),Popup.close("Cancel"));
    }

    /** An action stands among the tasks too: the user's own under Tasks, those of others under Follow-up. */
    private void task(Report.Item one) {
        if(one.part!=Report.Part.ACTION || one.text.isEmpty()) return; String words=Report.task(one,project.name()); boolean had=!one.task.isEmpty(); if(!had) one.task=ReportStore.fresh(); boolean done=one.closed!=0;
        if(one.mine()) { if(had) tasks.removeFollowUp(one.task); tasks.task(one.task,words); } else { if(had) tasks.removeTask(one.task); tasks.followUp(one.task,words); } tasks.done(one.task,done);
    }
    /** What was ticked among the tasks is finished here as well. One taken away there stays here as it was. */
    private void settle() { store.settle(open,tasks); }

    // Photos

    String pending() { return pending; }
    void pending(String text) { pending=text; }
    /** Where the phone is, as latitude,longitude/metres, or nothing. */
    private String mark() { Seal seal=site.seal("photo","photo",new String[]{"","","","",""}); return seal==null?"":seal.place+"/"+seal.near; }
    /** Takes in what the picker brought. */
    void take(List<Uri> from) {
        String[] parts=pending.split("\\|",-1); pending=""; if(parts.length!=2 || from.isEmpty()) return; List<Picture> all=new ArrayList<>(); for(Uri one:from) all.add(()->Photos.read(activity,one)); taking++; Photos.later(()->kept(parts[0],parts[1],all,0,""));
    }
    private interface Picture { byte[] read() throws IOException; }
    /** Keeps the photos, away from the screen, and then notes them where they belong. One that was picked has only the time it gives itself, and no place. */
    private void kept(String report,String item,List<Picture> from,long at,String place) {
        Report whose=store.find(report); Directory.Entry of=whose==null?null:directory.find(Directory.Kind.PROJECT,whose.project); String named=of==null?"":of.name();
        List<Report.Photo> made=new ArrayList<>(); int lost=0,cut=place.indexOf('/');
        for(Picture one:from) try { byte[] jpeg=one.read(); made.add(Photos.take(activity,jpeg,at!=0?at:Photos.taken(jpeg),cut<0?"":place.substring(0,cut),cut<0?0:Integer.parseInt(place.substring(cut+1)),named)); } catch(IOException | RuntimeException | OutOfMemoryError error) { Log.w(App.NAME,"Could not take in a photo",error); lost++; }
        int missing=lost; Photos.back(()->{ taking--; if(missing>0) say(missing==1?"A photo could not be read":missing+" photos could not be read"); put(report,item,made); });
    }
    private void put(String report,String item,List<Report.Photo> made) {
        // The one on show, or the stored one if the app was put away meanwhile.
        Report of=open!=null && open.id.equals(report)?open:store.find(report); Report.Item one=of==null?null:of.find(item); if(one==null) { for(Report.Photo photo:made) Photos.delete(activity,photo.id); return; }
        one.photos.addAll(made); store.save(of); strip.run(); if(of==open) draw();
    }
    private void look(Report.Item one,Report.Photo photo) {
        Markup.show(activity,photo,project.name(),()->store.save(open),()->{ one.photos.remove(photo); store.save(open); Photos.delete(activity,photo.id); strip.run(); });
    }

    // Out of here

    private void share() {
        if(open.kind!=Report.Kind.SNAGS) { export(false,null); return; }
        LinearLayout list=column(); Dialog[] page={null}; line(list,"Open snags","",String.valueOf(open.open()),()->{ page[0].dismiss(); export(true,null); }); if(open.closed()>0) line(list,"Open and closed","",String.valueOf(open.items.size()),()->{ page[0].dismiss(); export(false,null); });
        for(String who:open.owners()) line(list,who.equals(Report.ME)?"Me":who,"Open snags of this contractor","",()->{ page[0].dismiss(); export(true,who); }); page[0]=Popup.page(activity,"Share PDF",scroll(list),Popup.close("Cancel"));
    }
    private void export(boolean only,String who) {
        if(android.os.Build.VERSION.SDK_INT<29) { Md.toast(this,"PDFs need Android 10"); return; } Report report=store.find(open.id); if(report==null) return; String name=project.name(),place=project.get("site"); if(report.photos()>0) Md.toast(this,"Making the PDF");
        Photos.later(()->{ Uri[] made={null}; try { made[0]=NotePdf.export(activity,report,name,place,only,who); } catch(IOException | RuntimeException | OutOfMemoryError error) { Log.w(App.NAME,"Could not make the PDF",error); } Photos.back(()->{ if(activity.isFinishing() || activity.isDestroyed()) return; if(made[0]!=null) PcLink.offer(activity,"PDF saved",made[0],"application/pdf"); else Md.toast(this,"Could not save the PDF"); }); });
    }
    private void delete() { Popup.confirm(activity,"Delete "+(open.kind==Report.Kind.MINUTES?"these minutes?":"this site visit?"),open.kind==Report.Kind.MINUTES?"The actions in them stay in Tasks.":open.photos()==0?"It cannot be brought back.":"Its photos go too. PDFs made of it stay.","Keep","Delete",()->{ store.delete(open); leave.run(); }); }

    // Parts

    private void part(LinearLayout body,String name,Runnable add) { LinearLayout head=row(); head.addView(Popup.section(activity,name),new LayoutParams(0,-2,1)); head.setMinimumHeight(dp(Md.TOUCH)); LayoutParams end=new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); end.setMargins(0,0,-dp(Md.EDGE),0); head.addView(Popup.icon(activity,"ic_add","Add to "+name.toLowerCase(Locale.ENGLISH),add),end); body.addView(head,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1))); }
    private void line(LinearLayout body,String name,String about,String right,Runnable click) {
        LinearLayout line=Popup.item(activity,"",name,about,click); if(!right.isEmpty()) { TextView end=text(right,Type.BODY,Md.ON_SURFACE_VARIANT); end.setGravity(Gravity.RIGHT); LayoutParams size=new LayoutParams(-2,-2); size.setMargins(dp(Md.GAP),0,0,0); line.addView(end,size); line.setContentDescription(name+(about.isEmpty()?"":", "+about)+", "+right); }
        body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
    }
    private static String join(String... parts) { StringBuilder all=new StringBuilder(); for(String part:parts) if(!part.isEmpty()) all.append(all.length()==0?"":" · ").append(part); return all.toString(); }
    private ScrollView scroll(View content) { ScrollView view=new ScrollView(activity); view.setVerticalScrollBarEnabled(false); view.addView(content); return view; }
    private View rule() { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); return view; }
    private TextView text(String words,float size,int color) { return Popup.text(activity,words,size,color); }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

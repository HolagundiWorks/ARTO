package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Projects, clients and contractors: a list of each, and one of them open with what is known of it. */
final class DirectoryView extends LinearLayout {
    private final Activity activity; private final Directory store; private Directory.Kind kind=Directory.Kind.PROJECT;
    /** The one on show; null for the list. And where the way back leads from it, when it was opened out of another. */
    private Directory.Entry open; private final List<Directory.Entry> before=new ArrayList<>();
    /** Told when one is opened or closed. */
    Runnable changed=()->{ };
    /** Opens site measurements of a project, or with an empty id those of none: one of them, or a new one, or the list. */
    interface Sites { void open(String project,SiteFile file,boolean begin); }
    /** Opens bye-laws of a project: one of them, or with null a new one. */
    java.util.function.BiConsumer<Directory.Entry,ByloStore.Project> laws=(project,one)->{ }; private final ByloStore checked;
    Sites sites=(project,file,begin)->{ }; private final SiteStore measured;
    /** What is on show, as it is by now. */
    void refresh() { if(open!=null) again(open); else showAll(); }

    DirectoryView(Activity activity) { super(activity); this.activity=activity; store=new Directory(activity); measured=new SiteStore(activity); checked=new ByloStore(activity); setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),0); showAll(); }

    boolean opened() { return open!=null; }
    boolean back() { if(open==null) return false; if(before.isEmpty()) showAll(); else show(before.remove(before.size()-1)); return true; }
    void show(Directory.Kind kind) { this.kind=kind; showAll(); }

    void showAll() {
        open=null; before.clear(); removeAllViews(); Directory.Kind[] kinds=Directory.Kind.values(); String[] names=new String[kinds.length]; for(int i=0;i<names.length;i++) names[i]=kinds[i].many;
        addView(Popup.tabs(activity,names,kind.ordinal(),at->show(kinds[at])),new LayoutParams(-1,dp(Md.TOUCH)));
        LinearLayout body=column(); List<Directory.Entry> all=store.all(kind);
        if(all.isEmpty()) body.addView(Popup.empty(activity,icon(kind),"No "+kind.many.toLowerCase(java.util.Locale.ENGLISH)+" yet",kind==Directory.Kind.PROJECT?"Add a project with its site, stage, client and contractors.":kind==Directory.Kind.CLIENT?"Add the people you design for, and choose them in their projects.":"Add the contractors you work with, and choose them in projects."));
        for(Directory.Entry one:all) line(body,one.name(),about(one),kind==Directory.Kind.PROJECT?one.get("stage"):"",()->show(one));
        if(kind==Directory.Kind.PROJECT) { int loose=measured.sheets("",store).size(); if(all.isEmpty()) body.addView(rule(),new LayoutParams(-1,dp(1))); line(body,"No project","Site measurements that belong to no project",loose==0?"":String.valueOf(loose),()->sites.open("",null,false)); }
        addView(Popup.floating(activity,scroll(body),Popup.fab(activity,"ic_add","New "+kind.one,()->make(kind,this::show)),0),new LayoutParams(-1,0,1)); changed.run();
    }
    private static String icon(Directory.Kind kind) { return kind==Directory.Kind.PROJECT?"ic_project":"ic_person"; }
    private String about(Directory.Entry one) {
        if(one.kind!=Directory.Kind.PROJECT) { int count=store.projects(one).size(); return join(one.get("trade"),one.get("phone"),count==0?"":count+(count==1?" project":" projects")); }
        Directory.Entry client=store.find(Directory.Kind.CLIENT,one.get("client")); return join(client==null?"":client.name(),one.get("site"));
    }
    private static String join(String... parts) { StringBuilder all=new StringBuilder(); for(String part:parts) if(!part.isEmpty()) all.append(all.length()==0?"":" · ").append(part); return all.toString(); }

    private void make(Directory.Kind kind,java.util.function.Consumer<Directory.Entry> then) {
        Popup.ask(activity,"New "+kind.one,kind==Directory.Kind.PROJECT?"Name of the project":"Name of the "+kind.one,"","Save",120,typed->{ if(typed.isEmpty()) return "Enter a name"; Directory.Entry made=store.begin(kind,typed); store.save(made); then.accept(made); return null; });
    }

    // One of them

    private void show(Directory.Entry entry) {
        open=entry; kind=entry.kind; removeAllViews(); LinearLayout head=row(); TextView name=text(entry.name(),Type.HEADLINE,Md.ON_SURFACE); Md.face(name,600); name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END); Md.heading(name); head.addView(name,new LayoutParams(0,-2,1));
        if(!entry.get("phone").isEmpty()) head.addView(Popup.icon(activity,"ic_phone","Call "+entry.name(),()->call(entry.get("phone"))),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)));
        head.addView(Popup.icon(activity,"ic_trash","Delete this "+entry.kind.one,()->Popup.confirm(activity,"Delete this "+entry.kind.one+"?",entry.kind==Directory.Kind.PROJECT?"Its client and contractors stay. Its site measurements stay too, under No project, and its bye-laws under Tools, Bye-laws, Saved.":"It goes out of its projects too. The projects stay.","Keep","Delete",()->{ store.delete(entry); before.removeIf(one->one.id.equals(entry.id)); if(before.isEmpty()) showAll(); else again(before.remove(before.size()-1)); })),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)));
        addView(head,new LayoutParams(-1,-2)); LinearLayout body=column();
        fact(body,entry,"Name","name",120);
        if(entry.kind==Directory.Kind.PROJECT) {
            line(body,"Stage","",entry.get("stage"),()->choose("Stage",Directory.STAGES,entry.get("stage"),at->{ entry.facts.put("stage",Directory.STAGES[at]); keep(entry); }));
            fact(body,entry,"Site","site",200); fact(body,entry,"Notes","notes",500);
            Directory.Entry client=store.find(Directory.Kind.CLIENT,entry.get("client")); part(body,"Client",client==null?"Add":"Change",()->person(entry,Directory.Kind.CLIENT));
            if(client==null) none(body,"No client chosen"); else line(body,client.name(),about(client),"",()->into(entry,client));
            part(body,"Contractors","Add",()->person(entry,Directory.Kind.CONTRACTOR)); boolean any=false;
            for(String id:entry.with) { Directory.Entry one=store.find(Directory.Kind.CONTRACTOR,id); if(one==null) continue; any=true; line(body,one.name(),join(one.get("trade"),one.get("phone")),"",()->into(entry,one)); } if(!any) none(body,"No contractors chosen");
            part(body,"Bye-laws","Add",()->laws.accept(entry,null)); List<ByloStore.Project> laws=checked.of(entry.id); if(laws.isEmpty()) none(body,"FAR, setbacks and parking not worked out yet");
            for(ByloStore.Project one:laws) { ByloForm.Authority by=ByloForm.authority(one.values.getOrDefault("authority","")); line(body,one.name(),by==null?"No authority chosen":by.name,ByloForm.answer(one.values).ready()?"":"Not complete",()->this.laws.accept(entry,one)); }
            part(body,"Site measurements","Add",()->sites.open(entry.id,null,true)); List<SiteFile> sheets=measured.sheets(entry.id,store); if(sheets.isEmpty()) none(body,"Nothing measured yet");
            for(SiteFile one:sheets) line(body,SiteView.title(one),(one.correction()?"Correction copy, ":"")+one.rows.size()+(one.rows.size()==1?" measurement":" measurements"),one.sent==0?"Not sent":"Sent",()->sites.open(entry.id,one,false));
        } else {
            if(entry.kind==Directory.Kind.CONTRACTOR) fact(body,entry,"Trade","trade",80); fact(body,entry,"Phone","phone",24); fact(body,entry,"Email","email",120); fact(body,entry,"Address","address",200); fact(body,entry,"Notes","notes",500);
            part(body,"Projects","",null); List<Directory.Entry> projects=store.projects(entry); if(projects.isEmpty()) none(body,"In no project yet"); for(Directory.Entry one:projects) line(body,one.name(),one.get("site"),one.get("stage"),()->into(entry,one));
        }
        addView(scroll(body),new LayoutParams(-1,0,1)); changed.run();
    }
    /** From one to another; the way back leads to the first, as it is by then. */
    private void into(Directory.Entry from,Directory.Entry to) { before.removeIf(one->one.id.equals(to.id)); before.add(from); show(to); }
    private void again(Directory.Entry entry) { Directory.Entry now=store.find(entry.kind,entry.id); if(now==null) showAll(); else show(now); }
    private void keep(Directory.Entry entry) { store.save(entry); show(entry); }
    private void fact(LinearLayout body,Directory.Entry entry,String name,String key,int most) {
        String value=entry.get(key); boolean tall=value.length()>26; line(body,name,tall?value:"",tall?"":value.isEmpty()?"Add":value,()->Popup.ask(activity,name,name,value,"Save",most,typed->{
            if(key.equals("name") && typed.isEmpty()) return "Enter a name"; if(key.equals("phone") && !Directory.phone(typed).isEmpty()) return Directory.phone(typed); if(key.equals("email") && !typed.isEmpty() && !typed.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) return "Enter an email address";
            if(typed.isEmpty()) entry.facts.remove(key); else entry.facts.put(key,typed); keep(entry); return null;
        }));
    }
    /** Chooses the client or one of the contractors of a project, or makes a new one. */
    private void person(Directory.Entry project,Directory.Kind kind) {
        LinearLayout body=column(); Dialog[] page={null}; java.util.function.Consumer<Directory.Entry> take=one->{ if(kind==Directory.Kind.CLIENT) project.facts.put("client",one.id); else if(!project.with.contains(one.id)) project.with.add(one.id); keep(project); };
        line(body,"New "+kind.one,"","",()->{ page[0].dismiss(); make(kind,take); });
        for(Directory.Entry one:store.all(kind)) { boolean in=kind==Directory.Kind.CLIENT?project.get("client").equals(one.id):project.with.contains(one.id); line(body,one.name(),join(one.get("trade"),one.get("phone")),in?"Take out":"",()->{ page[0].dismiss(); if(!in) take.accept(one); else { if(kind==Directory.Kind.CLIENT) project.facts.remove("client"); else project.with.remove(one.id); keep(project); } }); }
        page[0]=Popup.page(activity,kind==Directory.Kind.CLIENT?"Client":"Contractors",scroll(body),Popup.close("Cancel"));
    }
    private void choose(String title,String[] names,String now,java.util.function.IntConsumer take) {
        LinearLayout body=column(); Dialog[] page={null}; for(int i=0;i<names.length;i++) { int at=i; line(body,names[i],"",names[i].equals(now)?"Now":"",()->{ page[0].dismiss(); take.accept(at); }); }
        page[0]=Popup.page(activity,title,scroll(body),Popup.close("Cancel"));
    }
    /** Opens the phone's dialler with the number in it; it calls nobody by itself. */
    private void call(String number) { try { activity.startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",number.replaceAll("[ ()]",""),null))); } catch(ActivityNotFoundException none) { Md.toast(this,"This phone cannot call"); } }

    // Parts

    private void part(LinearLayout body,String name,String act,Runnable click) {
        LinearLayout head=row(); TextView title=Popup.section(activity,name); head.addView(title,new LayoutParams(0,-2,1)); head.setMinimumHeight(dp(Md.TOUCH));
        if(click!=null) { LayoutParams end=new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); end.setMargins(0,0,-dp(Md.EDGE),0); head.addView(Popup.icon(activity,act.equals("Add")?"ic_add":"ic_edit",act+" "+name.toLowerCase(java.util.Locale.ENGLISH),click),end); } body.addView(head,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
    }
    private void none(LinearLayout body,String words) { TextView text=text(words,Type.BODY,Md.ON_SURFACE_VARIANT); text.setPadding(0,dp(12),0,dp(12)); body.addView(text); }
    private void line(LinearLayout body,String name,String about,String right,Runnable click) {
        LinearLayout line=Popup.item(activity,"",name,about,click); if(!right.isEmpty()) { TextView end=text(right,Type.BODY,Md.ON_SURFACE_VARIANT); end.setGravity(Gravity.RIGHT); LayoutParams size=new LayoutParams(-2,-2); size.setMargins(dp(Md.GAP),0,0,0); line.addView(end,size); line.setContentDescription(name+(about.isEmpty()?"":", "+about)+", "+right); }
        body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
    }
    private ScrollView scroll(View content) { ScrollView view=new ScrollView(activity); view.setVerticalScrollBarEnabled(false); view.addView(content); view.setClipToPadding(false); view.setPadding(0,0,0,dp(Md.below+Popup.UNDER)); return view; }
    private View rule() { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); return view; }
    private TextView text(String words,float size,int color) { return Popup.text(activity,words,size,color); }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

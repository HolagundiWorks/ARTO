package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.checkbox.MaterialCheckBox;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Bye-laws, after BYLO Calc for Windows: what the rules of a planning authority allow on a plot. Out of Tools it opens on an
 * empty form, which can be saved by a name; out of a project it opens on that project's own. The answer follows every key,
 * and everything typed is kept as it is typed.
 */
final class ByloView extends LinearLayout {
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("dd MMM yyyy · h:mm a",Locale.ENGLISH);
    private static final String[][] KEYS={{"7","8","9","÷","(","⌫"},{"4","5","6","×",")","C"},{"1","2","3","−","′","″"},{"0",".","+","Next"}};
    private static final String OPERATORS="÷×−+";
    private static final String[] TABS={"Site","Result","Rules"};

    /** One field on the form, to change without building the form again. */
    private static final class Cell { ByloForm.Field field; TextView value,unit,under; View box; }

    private final Activity activity; private final ByloStore store; private final Consumer<Boolean> full,typing;
    /** Whether it was opened out of a project, to go back there. */
    private boolean within; private final Directory directory;
    private ByloStore.Project open; private ByloForm.Answer answer; private int tab;
    private final Map<String,Cell> cells=new LinkedHashMap<>(); private String asked="",at; private boolean fresh;
    private LinearLayout form,foot,pad,dock; private android.widget.FrameLayout room; private ScrollView scroll; private TextView first,second;

    /** @param full  told whether a project fills the screen, or the list is on show
     * @param typing  told whether the number keys are up */
    ByloView(Activity activity,Consumer<Boolean> full,Consumer<Boolean> typing) {
        super(activity); this.activity=activity; this.full=full; this.typing=typing; store=new ByloStore(activity); directory=new Directory(activity); setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); open(store.draft());
    }

    /** One step back; false if there is none. */
    boolean back() { if(open!=null) { if(at!=null) { choose(null); return true; } if(tab!=0) { show(0); return true; } if(within || ByloStore.draft(open)) return false; } open(store.draft()); return true; }

    boolean within() { return within; }
    /** Out of Tools: the form, as it was left. */
    void tool() { within=false; open(store.draft()); }
    /** Out of a project: one of its own, or with null a new one that knows the project's name, client and site. */
    void project(Directory.Entry of,ByloStore.Project one) {
        within=true; if(one==null) { one=store.begin(); one.of=of.id; one.values.put("name",of.name()); Directory.Entry client=directory.find(Directory.Kind.CLIENT,of.get("client")); if(client!=null) one.values.put("client",client.name()); if(!of.get("site").isEmpty()) one.values.put("ref",of.get("site").substring(0,Math.min(ByloStore.MOST,of.get("site").length()))); }
        open(one);
    }
    /** Asks under which project, or by what name, and keeps it. */
    private void save() {
        LinearLayout body=column(); Dialog[] page={null}; ByloStore.Project draft=open;
        java.util.function.BiConsumer<String,String> keep=(name,of)->{ open(store.keep(draft,name,of)); toast("Saved"); };
        body.addView(Popup.item(activity,"","No project","Give it a name",()->{ page[0].dismiss(); Popup.ask(activity,"Name","Such as Corner plot, 30 × 40","","Save",ByloStore.MOST,typed->{ if(typed.isEmpty()) return "Enter a name"; keep.accept(typed,""); return null; }); }));
        for(Directory.Entry one:directory.all(Directory.Kind.PROJECT)) body.addView(Popup.item(activity,"",one.name(),one.get("site"),()->{ page[0].dismiss(); keep.accept(one.name(),one.id); }));
        for(int i=body.getChildCount();i>0;i--) { View rule=new View(activity); rule.setBackgroundColor(Md.OUTLINE_VARIANT); body.addView(rule,i,new LayoutParams(-1,dp(1))); }
        page[0]=Popup.page(activity,"Save under",scroller(body),Popup.close("Cancel"));
    }
    /** Where it stands, to come back to when the screen is built again. */
    String place() { return open==null?"":tab+open.id; }
    void place(String place) { if(place!=null && place.endsWith("draft")) show(place.charAt(0)-'0'); else if(place!=null && !place.isEmpty()) for(ByloStore.Project one:store.all()) if(one.id.equals(place.substring(1))) { open(one); show(place.charAt(0)-'0'); } }

    /** Puts the keys away. */
    void rest() { if(at!=null) choose(null); }

    // The saved ones

    void showAll() {
        open=null; at=null; typing.accept(false); cells.clear(); asked=""; removeAllViews(); full.accept(false); List<ByloStore.Project> all=store.all();
        LinearLayout header=row(); header.setPadding(dp(Md.MARGIN),0,dp(8),0); header.addView(label("Saved",Type.BODY,Md.ON_SURFACE_VARIANT,500),new LayoutParams(0,-2,1)); TextView more=Popup.button(activity,"References",Popup.PLAIN,()->ByloPages.references(activity,null)); more.setTextColor(Md.PRIMARY); header.addView(more,new LayoutParams(-2,dp(Md.TOUCH))); addView(header,new LayoutParams(-1,-2));
        LinearLayout body=column(); body.setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),dp(Popup.UNDER+16));
        if(all.isEmpty()) body.addView(Popup.empty(activity,"ic_ruler","Nothing saved yet","Fill in the form and save it, or add bye-laws to a project."));
        for(ByloStore.Project one:all) {
            LinearLayout line=column(); line.setPadding(dp(Md.PAD),dp(8),dp(Md.PAD),dp(8)); line.setBackground(Md.press(activity,0)); line.setMinimumHeight(dp(40)); line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(single(label(one.name(),Type.TITLE,Md.ON_SURFACE,600))); ByloForm.Authority authority=ByloForm.authority(value(one,"authority")); String client=value(one,"client");
            TextView about=single(label((authority==null?"No authority chosen":authority.name)+(client.isEmpty()?"":" · "+client)+" · "+STAMP.format(Instant.ofEpochMilli(one.changed).atZone(PersonalData.HOSPET)),Type.BODY,Md.ON_SURFACE_VARIANT,400)); about.setPadding(0,dp(4),0,0); line.addView(about);
            line.setOnClickListener(v->open(one)); body.addView(line,new LayoutParams(-1,-2)); View rule=new View(activity); rule.setBackgroundColor(Md.OUTLINE_VARIANT); body.addView(rule,new LayoutParams(-1,dp(1)));
        }
        addView(scroller(body),new LayoutParams(-1,0,1));
    }
    private static String value(ByloStore.Project of,String key) { String value=of.values.get(key); return value==null?"":value; }


    private void open(ByloStore.Project project) { open=project; full.accept(true); show(0); }

    // One of them

    private void show(int page) {
        tab=page; at=null; typing.accept(false); cells.clear(); asked=""; removeAllViews(); form=null; pad=null; answer=ByloForm.answer(open.values);
        // The way back is in the app's top bar.
        LinearLayout header=row(); header.setPadding(dp(Md.MARGIN),0,0,0);
        TextView title=single(label(open.name(),Type.TITLE,Md.ON_SURFACE,600)); header.addView(title,new LayoutParams(0,-2,1));
        if(page==1 && answer.ready()) header.addView(Popup.icon(activity,"ic_copy","Copy the result",this::copy),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)));
        if(ByloStore.draft(open)) { TextView save=Popup.button(activity,"Save",Popup.PLAIN,this::save); save.setTextColor(Md.PRIMARY); header.addView(save,new LayoutParams(-2,dp(Md.TOUCH))); } header.addView(Popup.icon(activity,"ic_share","Export as a PDF",this::share),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)));
        header.addView(Popup.icon(activity,"ic_more","More for these bye-laws",this::more),new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH))); addView(header,new LayoutParams(-1,dp(Md.HEAD)));
        LayoutParams tabs=new LayoutParams(-1,dp(Md.TOUCH)); tabs.setMargins(dp(Md.MARGIN),0,dp(Md.MARGIN),0); addView(Popup.tabs(activity,TABS,page,this::show),tabs);
        LinearLayout body=column(); body.setPadding(dp(Md.MARGIN),dp(Md.GAP),dp(Md.MARGIN),dp(24)); scroll=scroller(body); room=new android.widget.FrameLayout(activity); room.addView(scroll,new android.widget.FrameLayout.LayoutParams(-1,-1)); addView(room,new LayoutParams(-1,0,1));
        if(page==0) { form=body; foot(); fill(); } else if(page==1) results(body); else ByloPages.rules(activity,body,ByloForm.authority(value(open,"authority")));
    }

    private void more() {
        if(ByloStore.draft(open)) {
            LinearLayout list=column(); Dialog[] shown={null}; list.addView(Popup.item(activity,"","Saved bye-laws","",()->{ shown[0].dismiss(); showAll(); })); list.addView(Popup.item(activity,"","References","",()->{ shown[0].dismiss(); ByloPages.references(activity,null); }));
            list.addView(Popup.item(activity,"","Clear the form","",()->{ shown[0].dismiss(); Popup.confirm(activity,"Clear the form?","The authority stays. Everything else is removed.","Keep","Clear",()->{ open.values.keySet().retainAll(java.util.Arrays.asList("name","authority")); store.save(open); show(0); }); })); shown[0]=Popup.show(activity,"Bye-laws",list,480,Popup.close("Close")); return;
        }
        LinearLayout body=column(); Dialog[] page={null}; boolean blank=open.blank();
        String[] names={"Make a copy","Clear the form","Delete these bye-laws"}; Runnable[] acts={()->{ open(store.copy(open)); toast("Copied. This is the new one."); },
            ()->Popup.confirm(activity,"Clear the form?","The name and the authority stay. Everything else is removed.","Keep","Clear",()->{ open.values.keySet().retainAll(java.util.Arrays.asList("name","authority")); store.save(open); show(0); }),
            ()->Popup.confirm(activity,"Delete these bye-laws?","It cannot be brought back, except from a backup.","Keep","Delete",()->{ store.delete(open); if(within) { tab=0; at=null; activity.onBackPressed(); } else showAll(); })};
        for(int i=0;i<3;i++) { Runnable act=acts[i]; TextView line=label(names[i],Type.TITLE,i==2?Md.ERROR:Md.ON_SURFACE,400); line.setMinHeight(dp(Md.TOUCH)); line.setOnClickListener(v->{ page[0].dismiss(); act.run(); }); line.setBackground(Md.press(activity,Md.CONTAINER)); if(!blank || i==2) body.addView(line,new LayoutParams(-1,-2)); }
        page[0]=Popup.show(activity,open.name(),body,480,Popup.close("Close"));
    }

    // Its form

    /** Under the form: the answer in short, or what is still missing, and the keys while a figure is typed. */
    private void foot() {
        foot=row(); foot.setPadding(dp(Md.INSET),dp(4),dp(Md.INSET),dp(4)); foot.setMinimumHeight(dp(Md.TOUCH)); foot.setBackground(Md.press(activity,Md.CONTAINER)); LinearLayout words=column();
        first=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); second=label("",Type.TITLE,Md.ON_SURFACE,400); second.setPadding(0,dp(4),0,0); first.setMaxLines(3); single(second); words.addView(first); words.addView(second); foot.addView(words,new LayoutParams(0,-2,1));
        foot.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); foot.setOnClickListener(v->{ if(answer.ready()) show(1); else find(answer.key); });
        // It floats over the form, on the bar or on the keys, so it is one of the few parts with a fill.
        dock=column(); LayoutParams beside=new LayoutParams(-1,-2); beside.setMargins(dp(Md.GAP),dp(4),dp(Md.GAP),dp(4)); dock.addView(foot,beside);
        android.widget.FrameLayout.LayoutParams low=new android.widget.FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM); low.bottomMargin=dp(Md.below-4); room.addView(dock,low); ScrollView over=scroll; dock.addOnLayoutChangeListener((view,l,t,r,b,l0,t0,r0,b0)->{ int free=over.getHeight()-t; if(over.getPaddingBottom()!=free) over.post(()->over.setPadding(0,0,0,free)); });
        pad=column(); pad.setPadding(dp(Md.MARGIN-2),dp(4),dp(Md.MARGIN-2),dp(4)); pad.setVisibility(GONE);
        for(String[] keys:KEYS) { LinearLayout line=new LinearLayout(activity); for(String name:keys) line.addView(Md.framed(key(name)),new LayoutParams(0,-1,name.equals("Next") || name.equals("0")?2:1)); pad.addView(line,new LayoutParams(-1,dp(40))); }
        dock.addView(pad,new LayoutParams(-1,-2));
    }
    private View key(String name) {
        boolean figure=name.matches("[0-9.]"),next=name.equals("Next"); TextView key=Md.button(activity,next?Md.action:figure?Md.CONTAINER_HIGH:Md.KEY,next?Md.onAction:Md.ON_SURFACE);
        key.setText(name); key.setTextSize(next?Type.TITLE:Type.HEADLINE); key.setTypeface(next?Md.font(500):Md.font(400)); key.setIncludeFontPadding(false);
        key.setContentDescription(name.equals("⌫")?"Delete":name.equals("C")?"Clear":name.equals("′")?"Feet":name.equals("″")?"Inches":name.equals("÷")?"Divide":name.equals("×")?"Times":name.equals("−")?"Minus":name.equals("+")?"Plus":name.equals("(")?"Open bracket":name.equals(")")?"Close bracket":name);
        key.setOnClickListener(v->{ v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); press(name); }); return key;
    }
    /** What the field holds after this key. */
    static String typed(String text,String key,boolean fresh,boolean length) {
        if(key.equals("C")) return ""; if(key.equals("⌫")) return text.isEmpty()?text:text.substring(0,text.length()-1);
        char last=text.isEmpty()?' ':text.charAt(text.length()-1); boolean figure=key.matches("[0-9.]");
        // Feet and inches belong to a length, straight after a number.
        if(key.equals("′") || key.equals("″")) return length && Character.isDigit(last)?text+key:text;
        if(fresh && figure) text="";
        if(!text.isEmpty() && OPERATORS.contains(key) && OPERATORS.indexOf(last)>=0) text=text.substring(0,text.length()-1);
        return text.length()<40?text+key:text;
    }
    private void press(String key) {
        Cell cell=cells.get(at); if(cell==null) return; if(key.equals("Next")) { next(); return; }
        put(at,typed(value(open,at),key,fresh,cell.field.kind==ByloForm.Kind.LENGTH)); fresh=false;
    }
    private void next() { boolean seen=false; for(Cell cell:new ArrayList<>(cells.values())) { if(seen && cell.field.figure()) { choose(cell.field.key); return; } seen|=cell.field.key.equals(at); } choose(null); }

    private void put(String key,String value) { if(value.isEmpty()) open.values.remove(key); else open.values.put(key,value); store.save(open); fill(); }

    /** The questions that now apply. The form is built again only if they are others than before. */
    private void fill() {
        List<ByloForm.Field> fields=new ArrayList<>(ByloForm.fields(open.values)); if(ByloStore.draft(open)) fields.removeIf(one->one.key.equals("name") || one.key.equals("client") || one.key.equals("ref")); answer=ByloForm.answer(open.values); StringBuilder now=new StringBuilder(); for(ByloForm.Field one:fields) now.append(one.key).append('/').append(one.label).append('/').append(one.options.length).append('\n');
        if(!now.toString().equals(asked)) { asked=now.toString(); build(fields); }
        for(ByloForm.Field one:fields) { Cell cell=cells.get(one.key); cell.field=one; show(cell); } sum();
    }
    private void build(List<ByloForm.Field> fields) {
        int place=scroll.getScrollY(); form.removeAllViews(); cells.clear(); String group=""; LinearLayout pair=null;
        for(int i=0;i<fields.size();i++) {
            ByloForm.Field field=fields.get(i); if(!field.group.equals(group)) { group=field.group; boolean first=form.getChildCount()==0; pair=null; if(!first) { View rule=new View(activity); rule.setBackgroundColor(Md.OUTLINE_VARIANT); LayoutParams thin=new LayoutParams(-1,dp(1)); thin.setMargins(0,dp(Md.GROUP),0,0); form.addView(rule,thin); } if(!first || !ByloStore.draft(open) || !group.equals(ByloForm.PROJECT)) form.addView(Popup.section(activity,group)); }
            View made=cell(field); LayoutParams size; boolean slim=field.figure() && field.label.length()<=26 && field.hint.length()<=40;
            if(slim && pair!=null) { size=new LayoutParams(0,-2,1); size.setMargins(dp(Md.GAP),0,0,0); pair.addView(made,size); pair=null; }
            else if(slim && i+1<fields.size() && fields.get(i+1).group.equals(group) && fields.get(i+1).figure() && fields.get(i+1).label.length()<=26 && fields.get(i+1).hint.length()<=40) { pair=new LinearLayout(activity); pair.addView(made,new LayoutParams(0,-2,1)); form.addView(pair,new LayoutParams(-1,-2)); }
            else { form.addView(made,new LayoutParams(-1,-2)); pair=null; }
        }
        scroll.post(()->scroll.scrollTo(0,place)); if(at!=null && !cells.containsKey(at)) choose(null);
    }

    private View cell(ByloForm.Field field) {
        Cell cell=new Cell(); cell.field=field; cells.put(field.key,cell); LinearLayout whole=column(); whole.setPadding(0,dp(12),0,0);
        if(field.kind==ByloForm.Kind.CHECK) {
            CheckBox box=new MaterialCheckBox(activity); box.setText(field.label); box.setTextSize(Type.BODY); box.setTextColor(Md.ON_SURFACE); Md.face(box,400); box.setMinHeight(dp(Md.TOUCH)); box.setPadding(dp(8),dp(4),0,dp(4)); box.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{Md.PRIMARY,Md.ON_SURFACE_VARIANT}));
            box.setChecked(value(open,field.key).equals("yes")); box.setOnCheckedChangeListener((which,on)->{ choose(null); put(field.key,on?"yes":""); }); cell.box=box; whole.addView(box,new LayoutParams(-1,-2)); return whole;
        }
        TextView name=label(field.label+(field.needed?"":" (optional)"),Type.CAPTION,Md.ON_SURFACE_VARIANT,400); whole.addView(name);
        LinearLayout box=row(); box.setPadding(dp(Md.INSET),0,dp(Md.INSET),0); box.setMinimumHeight(dp(Md.TOUCH)); TextView value=label("",field.figure()?Type.TITLE:Type.BODY,Md.ON_SURFACE,400); if(field.figure()) Md.face(value,400); value.setMaxLines(field.kind==ByloForm.Kind.CHOICE?3:2); value.setEllipsize(TextUtils.TruncateAt.START); if(!field.figure()) value.setEllipsize(TextUtils.TruncateAt.END); value.setPadding(0,dp(12),0,dp(12));
        box.addView(value,new LayoutParams(0,-2,1)); if(!field.unit().isEmpty()) { cell.unit=label(field.unit(),Type.BODY,Md.ON_SURFACE_VARIANT,400); box.addView(cell.unit); } if(field.kind==ByloForm.Kind.CHOICE) { TextView down=label("",Type.BODY,0,400); Drawable icon=Popup.drawable(activity,"ic_expand",Md.ICON,Md.ON_SURFACE); down.setCompoundDrawables(icon,null,null,null); box.addView(down); }
        box.setOnClickListener(v->touch(field)); box.setFocusable(true); cell.box=box; cell.value=value; whole.addView(box,new LayoutParams(-1,-2));
        cell.under=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); cell.under.setPadding(0,dp(4),0,0); cell.under.setLineSpacing(dp(2),1); whole.addView(cell.under); return whole;
    }
    private void show(Cell cell) {
        ByloForm.Field field=cell.field; String typed=value(open,field.key); if(field.kind==ByloForm.Kind.CHECK) return;
        boolean here=field.key.equals(at); String shown=field.key.equals("authority")?(ByloForm.authority(typed)==null?"":ByloForm.authority(typed).name):typed,wrong=ByloForm.wrong(field,typed),hint=field.hint;
        // Not while its calculation is still being typed.
        if(here && !typed.isEmpty() && (OPERATORS+"(.").indexOf(typed.charAt(typed.length()-1))>=0) wrong="";
        if(field.kind==ByloForm.Kind.CHOICE && !typed.isEmpty() && !java.util.Arrays.asList(field.options).contains(typed)) shown="";
        if(wrong.isEmpty() && !answer.ready() && field.key.equals(answer.key) && !typed.isEmpty() && !here) wrong=answer.problem;
        if(wrong.isEmpty() && field.figure() && typed.matches("(?s).*[^0-9.,].*")) try { java.math.BigDecimal value=ByloForm.figure(field,typed); if(value!=null) hint="= "+ArchiCalc.number(value)+(field.unit().isEmpty()?"":" "+field.unit()); } catch(IllegalArgumentException | ArithmeticException unfinished) { /* The hint stays. */ }
        boolean feet=typed.matches("(?s).*[′″].*"); if(cell.unit!=null) cell.unit.setVisibility(feet?GONE:VISIBLE);
        cell.value.setText(shown.isEmpty()?field.kind==ByloForm.Kind.CHOICE?"Choose":"":shown); cell.value.setTextColor(shown.isEmpty()?Md.ON_SURFACE_VARIANT:Md.ON_SURFACE);
        cell.box.setBackground(Md.input(activity,here,!wrong.isEmpty())); cell.box.setSelected(here); cell.box.setContentDescription(field.label+", "+(shown.isEmpty()?field.needed?"required, empty":"empty":shown+(feet || field.unit().isEmpty()?"":" "+field.unit()))+(wrong.isEmpty()?"":". Error: "+wrong));
        // The label is just above it, so only what is wrong is said here.
        String under=wrong.isEmpty()?hint:brief(field,wrong); cell.under.setText(under); cell.under.setTextColor(wrong.isEmpty()?Md.ON_SURFACE_VARIANT:Md.ERROR); cell.under.setVisibility(under.isEmpty()?GONE:VISIBLE); mark(cell.under,!wrong.isEmpty(),Md.ERROR);
    }
    private void sum() {
        boolean ready=answer.ready(); second.setTypeface(ready?Md.font(600):Md.font(400)); second.setVisibility(ready?VISIBLE:GONE); first.setTextSize(ready?Type.CAPTION:Type.BODY); mark(first,false,0);
        if(!ready) { first.setText(answer.problem); first.setTextColor(Md.ON_SURFACE); foot.setContentDescription("Not complete. "+answer.problem); return; }
        ByloForm.Row far=null,area=null; int warnings=0; for(ByloForm.Row row:answer.rows) { if(row.warn) warnings++; if(!row.group.equals(ByloForm.GROUPS[0])) continue; if(far==null) far=row; if(row.label.contains("floor area")) area=row; }
        String figures=(far==null || far.value.length()>12?"":"FAR "+far.value)+(area==null || area.value.length()>24?"":(far==null || far.value.length()>12?"":"   ")+area.value); if(figures.isEmpty()) figures="Open the result"; first.setTextColor(warnings>0?Md.WARNING:Md.ON_SURFACE_VARIANT);
        first.setText(warnings>0?warnings+(warnings==1?" point":" points")+" to check · Open the result":"Permissible · Open the result"); second.setText(figures); mark(first,warnings>0,Md.SUPPORT_WARNING); foot.setContentDescription(first.getText()+". "+figures);
    }

    private void touch(ByloForm.Field field) {
        if(field.figure()) { choose(field.key); return; } choose(null);
        if(field.kind==ByloForm.Kind.TEXT) { Popup.ask(activity,field.label,field.hint,value(open,field.key),"Save",ByloStore.MOST,typed->{ if(field.needed && typed.isEmpty()) return "Enter the "+field.label.toLowerCase(Locale.ENGLISH); put(field.key,typed); return null; }); return; }
        String[] names=field.options.clone(),about=new String[names.length]; if(field.key.equals("authority")) for(int i=0;i<names.length;i++) { ByloForm.Authority one=ByloForm.authority(names[i]); names[i]=one.name; about[i]=one.rules; }
        ByloPages.options(activity,field.label,names,about,java.util.Arrays.asList(field.options).indexOf(value(open,field.key)),field.needed,chosen->put(field.key,chosen<0?"":field.options[chosen]));
    }
    /** The field the keys type into, or none. */
    private void choose(String key) {
        String before=at; at=key; fresh=true; if(pad==null) return; pad.setVisibility(key==null?GONE:VISIBLE); typing.accept(key!=null);
        dock.setBackgroundColor(key==null?0:Md.SURFACE); android.widget.FrameLayout.LayoutParams low=(android.widget.FrameLayout.LayoutParams)dock.getLayoutParams(); low.bottomMargin=key==null?dp(Md.below-4):0; dock.setPadding(0,0,0,key==null?0:dp(Md.edge)); dock.setLayoutParams(low);
        for(String one:new String[]{before,key}) if(one!=null && cells.containsKey(one)) show(cells.get(one)); if(key!=null) reveal(key);
    }
    private void reveal(String key) { Cell cell=cells.get(key); scroll.post(()->{ if(cell.box.getParent()==null) return; android.graphics.Rect box=new android.graphics.Rect(0,-dp(32),cell.box.getWidth(),cell.box.getHeight()+dp(40)); cell.box.requestRectangleOnScreen(box,false); }); }
    /** The same on a form that was only just built, once it has its place on the screen. */
    private void lead(String key) { postDelayed(()->{ if(open!=null && tab==0) find(key); },150); }
    /** Takes the user to the field that is in the way. */
    private void find(String key) { Cell cell=cells.get(key); if(cell==null) return; if(cell.field.figure()) choose(key); else { choose(null); reveal(key); if(cell.field.kind!=ByloForm.Kind.CHECK) touch(cell.field); } }

    // What came out

    private void results(LinearLayout body) {
        if(!answer.ready()) {
            TextView head=label("No result yet",Type.TITLE,Md.ON_SURFACE,600),why=label(answer.problem,Type.BODY,Md.ON_SURFACE,400); head.setPadding(0,dp(16),0,dp(4)); why.setLineSpacing(dp(3),1); body.addView(head); body.addView(why); LayoutParams size=new LayoutParams(-2,dp(Md.TOUCH)); size.setMargins(0,dp(16),0,0); body.addView(Popup.button(activity,"Go to the form",Popup.FILLED,()->{ String key=answer.key; show(0); lead(key); }),size); return;
        }
        ByloForm.Authority authority=ByloForm.authority(value(open,"authority"));
        TextView by=label(authority.name+"\n"+authority.rules,Type.CAPTION,Md.ON_SURFACE_VARIANT,400); by.setLineSpacing(dp(2),1); by.setPadding(0,dp(4),0,dp(8)); body.addView(by);
        SitePlan plan=new SitePlan(activity); plan.show(answer); plan.setPadding(0,0,0,0); body.addView(plan,new LayoutParams(-1,dp(260)));

        String group=""; LinearLayout card=null;
        for(ByloForm.Row row:answer.rows) {
            if(!row.group.equals(group)) { group=row.group; body.addView(Popup.section(activity,group)); card=column(); body.addView(card,new LayoutParams(-1,-2)); }
            if(card.getChildCount()>0) { View line=new View(activity); line.setBackgroundColor(Md.OUTLINE_VARIANT); card.addView(line,new LayoutParams(-1,Math.max(1,dp(1)))); } card.addView(result(row),new LayoutParams(-1,-2));
        }
        body.addView(Popup.section(activity,"Assumptions and limits")); List<String> notes=new ArrayList<>(answer.notes); notes.add(authority.scope); notes.add(ByloPages.ESTIMATE);
        for(String note:notes) { TextView text=label(note,Type.BODY,Md.ON_SURFACE_VARIANT,400); text.setLineSpacing(dp(3),1); text.setPadding(0,dp(4),0,0); body.addView(text); }
    }
    private View result(ByloForm.Row row) {
        // A sentence reads better under its name than squeezed beside it.
        boolean words=row.value.length()>20 || row.label.length()+row.value.length()>42; LinearLayout line=words?column():row(); line.setPadding(dp(Md.PAD),dp(8),dp(Md.PAD),dp(8)); TextView name=label(row.label,Type.BODY,Md.ON_SURFACE_VARIANT,400),value=label(row.value,Type.BODY,row.warn?Md.WARNING:Md.ON_SURFACE,400);
        boolean figure=row.value.length()<=36 && row.value.matches(".*[0-9].*"); value.setTypeface(figure?Md.font(600):Md.font(500)); value.setLineSpacing(dp(3),1); if(row.warn) mark(value,true,Md.SUPPORT_WARNING);
        line.addView(name,words?new LayoutParams(-1,-2):new LayoutParams(0,-2,1)); LayoutParams size=new LayoutParams(words?-1:-2,-2); size.setMargins(words?0:dp(12),words?dp(4):0,0,0); line.addView(value,size); line.setContentDescription(row.label+", "+(row.warn?"check: ":"")+row.value); return line;
    }
    private static String brief(ByloForm.Field field,String wrong) {
        String rest=wrong.startsWith(field.label)?wrong.substring(field.label.length()).replaceFirst("^:? ",""):wrong; return rest.isEmpty()?wrong:Character.toUpperCase(rest.charAt(0))+rest.substring(1);
    }
    /** A warning sign before words that are about something wrong. */
    private void mark(TextView text,boolean on,int color) { text.setCompoundDrawables(on?Popup.drawable(activity,"carbon_warning__alt",16,color):null,null,null,null); text.setCompoundDrawablePadding(on?dp(4):0); }

    private void copy() {
        ((ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Bye-laws",ByloPages.text(open,answer))); toast("Result copied");
    }
    private void share() {
        if(!answer.ready()) { String key=answer.key; if(tab!=0) show(0); lead(key); return; }
        if(android.os.Build.VERSION.SDK_INT<29) { toast("A PDF needs Android 10"); return; }
        try { Uri saved=NotePdf.export(activity,open,answer); PcLink.offer(activity,"PDF saved",saved,"application/pdf"); } catch(java.io.IOException | RuntimeException error) { android.util.Log.w(App.NAME,"Could not make the PDF",error); toast("Could not save the PDF"); }
    }

    // Parts

    private void toast(String message) { Md.toast(this,message); }
    private static TextView single(TextView text) { text.setMaxLines(1); text.setEllipsize(TextUtils.TruncateAt.END); return text; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private ScrollView scroller(View content) { ScrollView view=new ScrollView(activity); view.addView(content); view.setClipToPadding(false); view.setPadding(0,0,0,dp(Md.below)); return view; }
    private TextView label(String value,float size,int color,int weight) { TextView text=new TextView(activity); text.setText(value); text.setTextSize(size); text.setTextColor(color); Md.face(text,weight); text.setGravity(Gravity.CENTER_VERTICAL); return text; }
}

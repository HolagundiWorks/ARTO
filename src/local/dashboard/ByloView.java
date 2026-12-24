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
 * Bye-laws, after BYLO Calc for Windows: a list of projects, and for each what the rules of its planning authority allow on
 * the plot. The answer follows every key, and everything typed is kept as it is typed.
 */
final class ByloView extends LinearLayout {
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("dd MMM yyyy · h:mm a",Locale.ENGLISH);
    private static final String[][] KEYS={{"7","8","9","÷","(","⌫"},{"4","5","6","×",")","C"},{"1","2","3","−","′","″"},{"0",".","+","Next"}};
    private static final String OPERATORS="÷×−+";
    private static final String[] TABS={"Site","Result","Rules"};

    /** One field on the form, to change without building the form again. */
    private static final class Cell { ByloForm.Field field; TextView value,unit,under; View box; }

    private final Activity activity; private final ByloStore store; private final Consumer<Boolean> full,typing;
    private ByloStore.Project open; private ByloForm.Answer answer; private int tab;
    private final Map<String,Cell> cells=new LinkedHashMap<>(); private String asked="",at; private boolean fresh;
    private LinearLayout form,foot,pad; private ScrollView scroll; private TextView first,second;

    /** @param full  told whether a project fills the screen, or the list is on show
     * @param typing  told whether the number keys are up */
    ByloView(Activity activity,Consumer<Boolean> full,Consumer<Boolean> typing) {
        super(activity); this.activity=activity; this.full=full; this.typing=typing; store=new ByloStore(activity); setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); showAll();
    }

    /** One step back; false if there is none. */
    boolean back() { if(open==null) return false; if(at!=null) { choose(null); return true; } if(tab!=0) { show(0); return true; } showAll(); return true; }
    /** Where it stands, to come back to when the screen is built again. */
    String place() { return open==null?"":tab+open.id; }
    void place(String place) { if(place!=null && !place.isEmpty()) for(ByloStore.Project one:store.all()) if(one.id.equals(place.substring(1))) { open(one); show(place.charAt(0)-'0'); } }

    // The projects

    void showAll() {
        open=null; at=null; typing.accept(false); cells.clear(); asked=""; removeAllViews(); full.accept(false); List<ByloStore.Project> all=store.all();
        LinearLayout header=row(); header.setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),0);
        TextView add=Popup.button(activity,"New project",Popup.FILLED,()->open(store.begin())),more=Popup.button(activity,"References",Popup.TONAL,()->ByloPages.references(activity,null));
        header.addView(add,new LayoutParams(0,dp(48),1)); LayoutParams size=new LayoutParams(0,dp(48),1); size.setMargins(dp(Md.GAP),0,0,0); header.addView(more,size); addView(header,new LayoutParams(-1,-2));
        LinearLayout body=column(); body.setPadding(dp(Md.MARGIN),dp(Md.GAP),dp(Md.MARGIN),dp(Md.MARGIN));
        if(all.isEmpty()) {
            TextView none=label("No projects yet",Type.TITLE,Md.ON_SURFACE,600),how=label("Start one with its planning authority, plot and roads. FAR, coverage, setbacks and parking are worked out as you type, by the rules of 15 authorities in Karnataka.",Type.BODY,Md.ON_SURFACE_VARIANT,400); none.setPadding(0,dp(16),0,dp(4)); how.setLineSpacing(dp(3),1); body.addView(none); body.addView(how);
        }
        for(ByloStore.Project one:all) {
            LinearLayout line=column(); line.setPadding(dp(Md.PAD),dp(10),dp(Md.PAD),dp(10)); line.setBackground(Md.press(activity,Md.CONTAINER)); line.setMinimumHeight(dp(64)); line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(single(label(one.name(),Type.TITLE,Md.ON_SURFACE,600))); ByloForm.Authority authority=ByloForm.authority(value(one,"authority")); String client=value(one,"client");
            TextView about=single(label((authority==null?"No authority chosen":authority.name)+(client.isEmpty()?"":" · "+client)+" · "+STAMP.format(Instant.ofEpochMilli(one.changed).atZone(PersonalData.HOSPET)),Type.CAPTION,Md.ON_SURFACE_VARIANT,400)); about.setPadding(0,dp(4),0,0); line.addView(about);
            line.setOnClickListener(v->open(one)); LayoutParams room=new LayoutParams(-1,-2); room.setMargins(0,0,0,dp(4)); body.addView(line,room);
        }
        addView(scroller(body),new LayoutParams(-1,0,1));
    }
    private static String value(ByloStore.Project of,String key) { String value=of.values.get(key); return value==null?"":value; }

    /** A new project, from a spoken command. */
    void begin() { if(open==null) showAll(); }
    private void open(ByloStore.Project project) { open=project; full.accept(true); show(0); }

    // One of them

    private void show(int page) {
        tab=page; at=null; typing.accept(false); cells.clear(); asked=""; removeAllViews(); form=null; pad=null; answer=ByloForm.answer(open.values);
        LinearLayout header=row(); header.setPadding(dp(4),0,dp(4),0);
        header.addView(Popup.icon(activity,"ic_back","Back to the projects",this::showAll),new LayoutParams(dp(48),dp(48)));
        TextView title=single(label(open.name(),Type.TITLE,Md.ON_SURFACE,600)); title.setPadding(dp(4),0,dp(4),0); header.addView(title,new LayoutParams(0,-2,1)); header.addView(Popup.icon(activity,"ic_more","More for this project",this::more),new LayoutParams(dp(48),dp(48))); addView(header,new LayoutParams(-1,dp(48)));
        LinearLayout tabs=Popup.switcher(activity,TABS,page,this::show); LayoutParams room=new LayoutParams(-1,dp(48)); room.setMargins(dp(Md.MARGIN),0,dp(Md.MARGIN),0); addView(tabs,room);
        LinearLayout body=column(); body.setPadding(dp(Md.MARGIN),dp(Md.GAP),dp(Md.MARGIN),dp(24)); scroll=scroller(body); addView(scroll,new LayoutParams(-1,0,1));
        if(page==0) { form=body; foot(); fill(); } else if(page==1) results(body); else ByloPages.rules(activity,body,ByloForm.authority(value(open,"authority")));
    }

    private void more() {
        LinearLayout body=column(); Dialog[] page={null}; boolean blank=open.blank();
        String[] names={"Copy as a new project","Clear the form","Delete the project"}; Runnable[] acts={()->{ open(store.copy(open)); toast("Copied. This is the new one."); },
            ()->Popup.confirm(activity,"Clear the form?","The name and the authority stay. Everything else in this project is removed.","Keep","Clear",()->{ open.values.keySet().retainAll(java.util.Arrays.asList("name","authority")); store.save(open); show(0); }),
            ()->Popup.confirm(activity,"Delete this project?","It cannot be brought back, except from a backup.","Keep","Delete",()->{ store.delete(open); showAll(); })};
        for(int i=0;i<3;i++) { Runnable act=acts[i]; TextView line=label(names[i],Type.TITLE,i==2?Md.ERROR:Md.ON_SURFACE,400); line.setMinHeight(dp(48)); line.setOnClickListener(v->{ page[0].dismiss(); act.run(); }); line.setBackground(Md.press(activity,Md.CONTAINER)); if(!blank || i==2) body.addView(line,new LayoutParams(-1,-2)); }
        page[0]=Popup.show(activity,open.name(),body,480,Popup.close("Close"));
    }

    // Its form

    /** Under the form: the answer in short, or what is still missing, and the keys while a figure is typed. */
    private void foot() {
        foot=row(); foot.setPadding(dp(Md.MARGIN),dp(8),dp(Md.MARGIN),dp(8)); foot.setMinimumHeight(dp(56)); foot.setBackground(Md.press(activity,Md.CONTAINER)); LinearLayout words=column();
        first=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); second=label("",Type.TITLE,Md.ON_SURFACE,400); second.setPadding(0,dp(3),0,0); first.setMaxLines(3); single(second); words.addView(first); words.addView(second); foot.addView(words,new LayoutParams(0,-2,1));
        foot.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); foot.setOnClickListener(v->{ if(answer.ready()) show(1); else find(answer.key); }); addView(foot,new LayoutParams(-1,-2));
        pad=column(); pad.setPadding(dp(Md.MARGIN-2),dp(4),dp(Md.MARGIN-2),dp(4)); pad.setVisibility(GONE);
        for(String[] keys:KEYS) { LinearLayout line=new LinearLayout(activity); for(String name:keys) line.addView(Md.framed(key(name)),new LayoutParams(0,-1,name.equals("Next") || name.equals("0")?2:1)); pad.addView(line,new LayoutParams(-1,dp(52))); }
        addView(pad,new LayoutParams(-1,-2));
    }
    private View key(String name) {
        boolean figure=name.matches("[0-9.]"),next=name.equals("Next"); TextView key=Md.button(activity,next?Md.action:figure?Md.CONTAINER_HIGH:Md.SECONDARY_CONTAINER,next?Md.onAction:Md.ON_SURFACE);
        key.setText(name); key.setTextSize(next?Type.TITLE:Type.HEADLINE); key.setTypeface(next?Md.font(500):Md.mono(400)); key.setIncludeFontPadding(false);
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
        List<ByloForm.Field> fields=ByloForm.fields(open.values); answer=ByloForm.answer(open.values); StringBuilder now=new StringBuilder(); for(ByloForm.Field one:fields) now.append(one.key).append('/').append(one.label).append('/').append(one.options.length).append('\n');
        if(!now.toString().equals(asked)) { asked=now.toString(); build(fields); }
        for(ByloForm.Field one:fields) { Cell cell=cells.get(one.key); cell.field=one; show(cell); } sum();
    }
    private void build(List<ByloForm.Field> fields) {
        int place=scroll.getScrollY(); form.removeAllViews(); cells.clear(); String group=""; LinearLayout pair=null;
        for(int i=0;i<fields.size();i++) {
            ByloForm.Field field=fields.get(i); if(!field.group.equals(group)) { group=field.group; TextView head=label(group,Type.TITLE,Md.ON_SURFACE,600); head.setPadding(0,dp(form.getChildCount()==0?8:24),0,0); head.setAccessibilityHeading(true); form.addView(head); pair=null; }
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
            CheckBox box=new MaterialCheckBox(activity); box.setText(field.label); box.setTextSize(Type.BODY); box.setTextColor(Md.ON_SURFACE); box.setTypeface(Md.font(400)); box.setMinHeight(dp(48)); box.setPadding(dp(8),dp(6),0,dp(6)); box.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{Md.PRIMARY,Md.ON_SURFACE_VARIANT}));
            box.setChecked(value(open,field.key).equals("yes")); box.setOnCheckedChangeListener((which,on)->{ choose(null); put(field.key,on?"yes":""); }); cell.box=box; whole.addView(box,new LayoutParams(-1,-2)); return whole;
        }
        TextView name=label(field.label+(field.needed?"":" (optional)"),Type.CAPTION,Md.ON_SURFACE_VARIANT,400); name.setPadding(0,0,0,dp(6)); whole.addView(name);
        LinearLayout box=row(); box.setPadding(dp(Md.PAD),0,dp(12),0); box.setMinimumHeight(dp(48)); TextView value=label("",field.figure()?Type.TITLE:Type.BODY,Md.ON_SURFACE,400); if(field.figure()) value.setTypeface(Md.mono(400)); value.setMaxLines(field.kind==ByloForm.Kind.CHOICE?3:2); value.setEllipsize(TextUtils.TruncateAt.START); if(!field.figure()) value.setEllipsize(TextUtils.TruncateAt.END); value.setPadding(0,dp(8),0,dp(8));
        box.addView(value,new LayoutParams(0,-2,1)); if(!field.unit().isEmpty()) { cell.unit=label(field.unit(),Type.BODY,Md.ON_SURFACE_VARIANT,400); box.addView(cell.unit); } if(field.kind==ByloForm.Kind.CHOICE) { TextView down=label("",Type.BODY,0,400); Drawable icon=Popup.drawable(activity,"ic_expand",20,Md.ON_SURFACE); down.setCompoundDrawables(icon,null,null,null); box.addView(down); }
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
        boolean ready=answer.ready(); second.setTypeface(ready?Md.mono(600):Md.font(400)); second.setVisibility(ready?VISIBLE:GONE); first.setTextSize(ready?Type.CAPTION:Type.BODY); mark(first,false,0);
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
        for(String one:new String[]{before,key}) if(one!=null && cells.containsKey(one)) show(cells.get(one)); if(key!=null) reveal(key);
    }
    private void reveal(String key) { Cell cell=cells.get(key); scroll.post(()->{ if(cell.box.getParent()==null) return; android.graphics.Rect box=new android.graphics.Rect(0,-dp(32),cell.box.getWidth(),cell.box.getHeight()+dp(40)); cell.box.requestRectangleOnScreen(box,false); }); }
    /** Takes the user to the field that is in the way. */
    private void find(String key) { Cell cell=cells.get(key); if(cell==null) return; if(cell.field.figure()) choose(key); else { choose(null); reveal(key); if(cell.field.kind!=ByloForm.Kind.CHECK) touch(cell.field); } }

    // What came out

    private void results(LinearLayout body) {
        if(!answer.ready()) {
            TextView head=label("No result yet",Type.TITLE,Md.ON_SURFACE,600),why=label(answer.problem,Type.BODY,Md.ON_SURFACE,400); head.setPadding(0,dp(16),0,dp(6)); why.setLineSpacing(dp(3),1); body.addView(head); body.addView(why); LayoutParams size=new LayoutParams(-2,dp(48)); size.setMargins(0,dp(16),0,0); body.addView(Popup.button(activity,"Go to the form",Popup.FILLED,()->{ String key=answer.key; show(0); find(key); }),size); return;
        }
        ByloForm.Authority authority=ByloForm.authority(value(open,"authority"));
        TextView by=label(authority.name+"\n"+authority.rules,Type.CAPTION,Md.ON_SURFACE_VARIANT,400); by.setLineSpacing(dp(2),1); by.setPadding(0,dp(4),0,dp(8)); body.addView(by);
        SitePlan plan=new SitePlan(activity); plan.show(answer); plan.setBackgroundColor(Md.CONTAINER); plan.setPadding(0,0,0,0); body.addView(plan,new LayoutParams(-1,dp(260)));
        LinearLayout tools=row(); TextView copy=Popup.button(activity,"Copy",Popup.TONAL,this::copy),share=Popup.button(activity,"Share PDF",Popup.FILLED,this::share); tools.addView(copy,new LayoutParams(0,dp(48),1)); LayoutParams next=new LayoutParams(0,dp(48),1); next.setMargins(dp(Md.GAP),0,0,0); tools.addView(share,next); LayoutParams under=new LayoutParams(-1,-2); under.setMargins(0,dp(Md.GAP),0,0); body.addView(tools,under);
        String group=""; LinearLayout card=null;
        for(ByloForm.Row row:answer.rows) {
            if(!row.group.equals(group)) { group=row.group; TextView head=label(group,Type.TITLE,Md.ON_SURFACE,600); head.setPadding(0,dp(24),0,dp(8)); head.setAccessibilityHeading(true); body.addView(head); card=column(); card.setBackground(Md.shape(activity,Md.CONTAINER)); body.addView(card,new LayoutParams(-1,-2)); }
            if(card.getChildCount()>0) { View line=new View(activity); line.setBackgroundColor(Md.OUTLINE_VARIANT); card.addView(line,new LayoutParams(-1,Math.max(1,dp(1)))); } card.addView(result(row),new LayoutParams(-1,-2));
        }
        TextView head=label("Assumptions and limits",Type.TITLE,Md.ON_SURFACE,600); head.setPadding(0,dp(24),0,dp(4)); head.setAccessibilityHeading(true); body.addView(head); List<String> notes=new ArrayList<>(answer.notes); notes.add(authority.scope); notes.add(ByloPages.ESTIMATE);
        for(String note:notes) { TextView text=label(note,Type.BODY,Md.ON_SURFACE_VARIANT,400); text.setLineSpacing(dp(3),1); text.setPadding(0,dp(6),0,0); body.addView(text); }
    }
    private View result(ByloForm.Row row) {
        // A sentence reads better under its name than squeezed beside it.
        boolean words=row.value.length()>20 || row.label.length()+row.value.length()>42; LinearLayout line=words?column():row(); line.setPadding(dp(Md.PAD),dp(10),dp(Md.PAD),dp(10)); TextView name=label(row.label,Type.BODY,Md.ON_SURFACE_VARIANT,400),value=label(row.value,Type.BODY,row.warn?Md.WARNING:Md.ON_SURFACE,400);
        boolean figure=row.value.length()<=36 && row.value.matches(".*[0-9].*"); value.setTypeface(figure?Md.mono(600):Md.font(500)); value.setLineSpacing(dp(3),1); if(row.warn) mark(value,true,Md.SUPPORT_WARNING);
        line.addView(name,words?new LayoutParams(-1,-2):new LayoutParams(0,-2,1)); LayoutParams size=new LayoutParams(words?-1:-2,-2); size.setMargins(words?0:dp(12),words?dp(4):0,0,0); line.addView(value,size); line.setContentDescription(row.label+", "+(row.warn?"check: ":"")+row.value); return line;
    }
    private static String brief(ByloForm.Field field,String wrong) {
        String rest=wrong.startsWith(field.label)?wrong.substring(field.label.length()).replaceFirst("^:? ",""):wrong; return rest.isEmpty()?wrong:Character.toUpperCase(rest.charAt(0))+rest.substring(1);
    }
    /** A warning sign before words that are about something wrong. */
    private void mark(TextView text,boolean on,int color) { text.setCompoundDrawables(on?Popup.drawable(activity,"carbon_warning__alt",16,color):null,null,null,null); text.setCompoundDrawablePadding(on?dp(6):0); }

    private void copy() {
        ((ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Bye-laws",ByloPages.text(open,answer))); toast("Result copied");
    }
    private void share() {
        if(android.os.Build.VERSION.SDK_INT<29) { toast("A PDF needs Android 10"); return; }
        try { Uri saved=NotePdf.export(activity,open,answer); PcLink.offer(activity,"PDF saved",saved,"application/pdf"); } catch(java.io.IOException | RuntimeException error) { android.util.Log.w(App.NAME,"Could not make the PDF",error); toast("Could not save the PDF"); }
    }

    // Parts

    private void toast(String message) { Md.toast(this,message); }
    private static TextView single(TextView text) { text.setMaxLines(1); text.setEllipsize(TextUtils.TruncateAt.END); return text; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private ScrollView scroller(View content) { ScrollView view=new ScrollView(activity); view.addView(content); return view; }
    private TextView label(String value,float size,int color,int weight) { TextView text=new TextView(activity); text.setText(value); text.setTextSize(size); text.setTextColor(color); text.setTypeface(Md.font(weight)); text.setGravity(Gravity.CENTER_VERTICAL); return text; }
}

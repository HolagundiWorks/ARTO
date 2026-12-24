package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** What stands behind a bye-law answer: the rules of each authority, their amendments, definitions and the papers to file. */
final class ByloPages {
    static final String ESTIMATE="This is a preliminary calculation, not an approval. The planning authority decides.";
    /** When the amendments were last looked through. */
    private static final String LOOKED="Looked through on 17 December 2026. Look at the authority’s site for anything newer.";
    private static final DateTimeFormatter DAY=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH);

    private ByloPages() { }

    /** The rules one authority's answers follow, where they are published, and more to read. */
    static void rules(Activity activity,LinearLayout body,ByloForm.Authority authority) {
        if(authority==null) { TextView none=Popup.text(activity,"Choose the planning authority in the form first.",Type.BODY,Md.ON_SURFACE); none.setPadding(0,dp(activity,16),0,dp(activity,8)); body.addView(none); }
        else {
            head(activity,body,authority.name); body.addView(Popup.text(activity,authority.rules,Type.BODY,Md.ON_SURFACE)); TextView scope=Popup.text(activity,authority.scope,Type.BODY,Md.ON_SURFACE_VARIANT); scope.setPadding(0,dp(activity,8),0,0); body.addView(scope);
            head(activity,body,"Published by"); for(String[] link:authority.links) line(activity,body,link[0],Uri.parse(link[1]).getHost(),()->browse(activity,body,link[1]));
        }
        head(activity,body,"More to read"); boolean gulbarga=authority!=null && authority.id.equals("kalaburagi"),hospet=authority!=null && authority.id.equals("hospet");
        line(activity,body,"Amendments","Gazette changes to these rules, final and proposed",()->amendments(activity,authority));
        if(authority==null || gulbarga) line(activity,body,"Definitions","73 terms from the Draft 2041 regulations of Kalaburagi",()->definitions(activity));
        if(authority==null || hospet) line(activity,body,"Papers for a Hospet application",ByloForm.HOSPET_DOCUMENTS.length+" documents HUDA asks for",()->papers(activity));
    }
    /** The same, for all authorities. */
    static void references(Activity activity,ByloForm.Authority only) {
        LinearLayout body=column(activity); head(activity,body,"Reference"); line(activity,body,"Amendments","Gazette changes to the rules, final and proposed",()->amendments(activity,only)); line(activity,body,"Definitions","73 terms from the Draft 2041 regulations of Kalaburagi",()->definitions(activity)); line(activity,body,"Papers for a Hospet application",ByloForm.HOSPET_DOCUMENTS.length+" documents HUDA asks for",()->papers(activity));
        head(activity,body,"Rules by authority"); for(ByloForm.Authority one:ByloForm.AUTHORITIES) line(activity,body,one.name,one.rules,()->{ LinearLayout page=column(activity); rules(activity,page,one); Popup.page(activity,"Rules",scroll(activity,page),Popup.close("Back")); });
        TextView note=Popup.text(activity,ESTIMATE,Type.CAPTION,Md.ON_SURFACE_VARIANT); note.setPadding(0,dp(activity,16),0,0); body.addView(note); Popup.page(activity,"References",scroll(activity,body),Popup.close("Back"));
    }

    private static void papers(Activity activity) {
        LinearLayout body=column(activity); int number=0; for(String one:ByloForm.HOSPET_DOCUMENTS) { TextView line=Popup.text(activity,++number+".  "+one,Type.BODY,Md.ON_SURFACE); line.setPadding(0,dp(activity,12),0,dp(activity,12)); body.addView(line); rule(activity,body); }
        TextView note=Popup.text(activity,"HUDA may ask for more. Confirm the list when you file.",Type.CAPTION,Md.ON_SURFACE_VARIANT); note.setPadding(0,dp(activity,12),0,0); body.addView(note); Popup.page(activity,"Papers for Hospet",scroll(activity,body),Popup.close("Back"));
    }

    private static void amendments(Activity activity,ByloForm.Authority authority) {
        JSONArray all=read(activity,"amendments.json"); LinearLayout whole=column(activity),list=column(activity); String[] kinds={"All","Final","Draft","Cited"};
        IntConsumer[] fill={null}; LinearLayout[] tabs={null}; LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,dp(activity,48));
        fill[0]=chosen->{
            if(tabs[0]!=null) whole.removeView(tabs[0]); tabs[0]=Popup.switcher(activity,kinds,chosen,fill[0]); whole.addView(tabs[0],0,size); list.removeAllViews(); int shown=0;
            TextView about=Popup.text(activity,(chosen==2?"A draft is a proposal. It is not applied in any result. ":"")+LOOKED,Type.CAPTION,Md.ON_SURFACE_VARIANT); about.setPadding(0,dp(activity,12),0,dp(activity,4)); list.addView(about);
            for(int i=all.length()-1;i>=0;i--) { JSONObject one=all.optJSONObject(i); if(one==null || chosen>0 && !kinds[chosen].equals(one.optString("status"))) continue; shown++; list.addView(amendment(activity,list,one)); rule(activity,list); }
            if(shown==0) list.addView(Popup.text(activity,"None of this kind.",Type.BODY,Md.ON_SURFACE));
        };
        whole.addView(scroll(activity,list),new LinearLayout.LayoutParams(-1,0,1)); fill[0].accept(0); Popup.page(activity,"Amendments",whole,Popup.close("Back"));
    }
    private static View amendment(Activity activity,View at,JSONObject one) {
        LinearLayout card=column(activity); card.setPadding(0,dp(activity,12),0,dp(activity,12)); String day=one.optString("date"); try { day=LocalDate.parse(day).format(DAY); } catch(RuntimeException asWritten) { /* It stays as it is written. */ }
        TextView title=Popup.text(activity,one.optString("title"),Type.BODY,Md.ON_SURFACE); title.setTypeface(Md.font(600)); card.addView(title);
        TextView when=Popup.text(activity,(day.isEmpty()?"":day+" · ")+one.optString("status")+" · "+one.optString("reference"),Type.CAPTION,one.optString("status").equals("Draft")?Md.WARNING:Md.ON_SURFACE_VARIANT); when.setPadding(0,dp(activity,4),0,dp(activity,6)); card.addView(when);
        card.addView(Popup.text(activity,one.optString("summary"),Type.BODY,Md.ON_SURFACE)); TextView to=Popup.text(activity,"Applies to: "+one.optString("appliesTo"),Type.CAPTION,Md.ON_SURFACE_VARIANT); to.setPadding(0,dp(activity,6),0,0); card.addView(to);
        String url=one.optString("url"); if(url.startsWith("https://")) { TextView open=Popup.button(activity,"Open the "+one.optString("sourceKind","source").toLowerCase(Locale.ENGLISH),Popup.PLAIN,()->browse(activity,at,url)); open.setTextColor(Md.PRIMARY); open.setPadding(0,0,dp(activity,8),0); card.addView(open,new LinearLayout.LayoutParams(-2,dp(activity,48))); }
        return card;
    }

    private static void definitions(Activity activity) {
        JSONArray all=read(activity,"definitions.json"); LinearLayout whole=column(activity),list=column(activity); android.widget.EditText search=TextKeyboard.field(activity,"","Search the definitions"); search.setContentDescription("Search the definitions");
        Runnable fill=()->{
            list.removeAllViews(); String words=search.getText().toString().trim().toLowerCase(Locale.ENGLISH); int shown=0;
            for(int i=0;i<all.length();i++) { JSONObject one=all.optJSONObject(i); if(one==null) continue; String text=one.optString("text"); if(!words.isEmpty() && !(one.optString("clause")+" "+text).toLowerCase(Locale.ENGLISH).contains(words)) continue; shown++; LinearLayout card=column(activity); card.setPadding(0,dp(activity,12),0,dp(activity,12)); TextView clause=Popup.text(activity,"Clause "+one.optString("clause"),Type.CAPTION,Md.ON_SURFACE_VARIANT); clause.setTypeface(Md.mono(400)); card.addView(clause); card.addView(Popup.text(activity,text,Type.BODY,Md.ON_SURFACE)); list.addView(card); rule(activity,list); }
            if(shown==0) { TextView none=Popup.text(activity,"No definition has “"+search.getText().toString().trim()+"”.",Type.BODY,Md.ON_SURFACE); none.setPadding(0,dp(activity,16),0,0); list.addView(none); }
        };
        ScrollView scroll=scroll(activity,list); TextKeyboard keyboard=new TextKeyboard(activity,()->search,"Done",()->search.clearFocus()); keyboard.setVisibility(View.GONE); search.addTextChangedListener(new android.text.TextWatcher() { @Override public void beforeTextChanged(CharSequence text,int start,int count,int after) { } @Override public void onTextChanged(CharSequence text,int start,int before,int count) { } @Override public void afterTextChanged(android.text.Editable text) { fill.run(); scroll.scrollTo(0,0); keyboard.follow(); } });
        View.OnFocusChangeListener frame=search.getOnFocusChangeListener(); search.setOnFocusChangeListener((view,on)->{ frame.onFocusChange(view,on); keyboard.setVisibility(on?View.VISIBLE:View.GONE); });
        TextView source=Popup.text(activity,"Section 2, Draft Zoning Regulations 2041, Kalaburagi. Other authorities may define a term differently.",Type.CAPTION,Md.ON_SURFACE_VARIANT); source.setPadding(0,0,0,dp(activity,8));
        // Something else takes the focus first, so that the keyboard waits for a tap.
        whole.setFocusableInTouchMode(true); whole.addView(source); whole.addView(search,new LinearLayout.LayoutParams(-1,dp(activity,48))); whole.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); whole.addView(keyboard,new LinearLayout.LayoutParams(-1,dp(activity,TextKeyboard.HEIGHT))); fill.run(); Popup.page(activity,"Definitions",whole,Popup.close("Back")); whole.requestFocus();
    }

    /** One of several. `chosen` is -1 for none; what need not be answered can be cleared again, which gives -1. */
    static void options(Activity activity,String title,String[] names,String[] about,int chosen,boolean needed,IntConsumer take) {
        LinearLayout body=column(activity); Dialog[] page={null}; View at=null; if(!needed && chosen>=0) option(activity,body,"None","",false,()->{ page[0].dismiss(); take.accept(-1); });
        for(int i=0;i<names.length;i++) { int one=i; View line=option(activity,body,names[i],about[i]==null?"":about[i],i==chosen,()->{ page[0].dismiss(); take.accept(one); }); if(i==chosen) at=line; }
        ScrollView scroll=scroll(activity,body); page[0]=Popup.page(activity,title,scroll,Popup.close("Back")); View show=at; if(show!=null) scroll.post(()->scroll.scrollTo(0,Math.max(0,show.getTop()-dp(activity,96))));
    }
    private static View option(Activity activity,LinearLayout body,String name,String about,boolean chosen,Runnable act) {
        LinearLayout line=new LinearLayout(activity),words=column(activity); line.setGravity(Gravity.CENTER_VERTICAL); line.setMinimumHeight(dp(activity,48)); line.setPadding(dp(activity,12),dp(activity,8),dp(activity,12),dp(activity,8)); line.setBackground(Md.press(activity,chosen?Md.PRIMARY_CONTAINER:Md.SURFACE)); words.addView(Popup.text(activity,name,Type.BODY,Md.ON_SURFACE)); if(!about.isEmpty()) words.addView(Popup.text(activity,about,Type.CAPTION,Md.ON_SURFACE_VARIANT)); line.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        if(chosen) { TextView tick=new TextView(activity); tick.setCompoundDrawables(Popup.drawable(activity,"carbon_checkmark",20,Md.ON_SURFACE),null,null,null); line.addView(tick); } line.setSelected(chosen); line.setContentDescription(name+(chosen?", chosen":"")); line.setOnClickListener(v->act.run()); body.addView(line,new LinearLayout.LayoutParams(-1,-2)); rule(activity,body); return line;
    }

    /** The project and its answer as words, to paste anywhere. */
    static String text(ByloStore.Project project,ByloForm.Answer answer) {
        ByloForm.Authority authority=ByloForm.authority(project.values.get("authority")); StringBuilder text=new StringBuilder(project.name()).append('\n').append(authority.name).append(" · ").append(authority.rules).append('\n'); String group="";
        for(String[] one:given(project)) text.append(one[0]).append(": ").append(one[1]).append('\n');
        for(ByloForm.Row row:answer.rows) { if(!row.group.equals(group)) { group=row.group; text.append('\n').append(group).append('\n'); } text.append(row.label).append(": ").append(row.value).append('\n'); }
        text.append('\n'); for(String note:answer.notes) text.append(note).append('\n'); return text.append(authority.scope).append('\n').append(ESTIMATE).toString();
    }
    /** What was typed, by the names of its fields, without the name and the authority. */
    static List<String[]> given(ByloStore.Project project) {
        List<String[]> given=new ArrayList<>();
        for(ByloForm.Field field:ByloForm.fields(project.values)) { String typed=project.values.get(field.key); if(typed==null || typed.trim().isEmpty() || field.key.equals("name") || field.key.equals("authority")) continue; if(field.kind==ByloForm.Kind.CHECK) typed="Yes"; else if(field.figure()) try { typed=ArchiCalc.number(ByloForm.figure(field,typed))+(field.unit().isEmpty()?"":" "+field.unit()); } catch(IllegalArgumentException | ArithmeticException asTyped) { /* As it was typed. */ } given.add(new String[]{field.label,typed}); }
        return given;
    }

    private static JSONArray read(Activity activity,String name) {
        try(java.io.InputStream in=activity.getAssets().open("bylo/"+name)) { return new JSONArray(SharedFile.read(in)); } catch(IOException | JSONException broken) { Log.w(App.NAME,"Could not read "+name,broken); return new JSONArray(); }
    }
    private static void browse(Activity activity,View at,String url) { try { activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))); } catch(ActivityNotFoundException none) { Md.toast(at,"This phone has no browser"); } }
    private static void head(Activity activity,LinearLayout body,String name) { TextView head=Popup.text(activity,name,Type.TITLE,Md.ON_SURFACE); head.setTypeface(Md.font(600)); head.setPadding(0,dp(activity,body.getChildCount()==0?8:24),0,dp(activity,4)); head.setAccessibilityHeading(true); body.addView(head); }
    private static void line(Activity activity,LinearLayout body,String name,String about,Runnable act) {
        LinearLayout line=column(activity); line.setGravity(Gravity.CENTER_VERTICAL); line.setMinimumHeight(dp(activity,56)); line.setPadding(0,dp(activity,8),0,dp(activity,8)); line.setBackground(Md.press(activity,Md.SURFACE)); line.addView(Popup.text(activity,name,Type.BODY,Md.PRIMARY)); if(about!=null) { TextView more=Popup.text(activity,about,Type.CAPTION,Md.ON_SURFACE_VARIANT); more.setMaxLines(3); more.setEllipsize(TextUtils.TruncateAt.END); line.addView(more); } line.setOnClickListener(v->act.run()); body.addView(line,new LinearLayout.LayoutParams(-1,-2)); rule(activity,body);
    }
    private static void rule(Activity activity,LinearLayout body) { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); body.addView(view,new LinearLayout.LayoutParams(-1,Math.max(1,dp(activity,1)))); }
    private static LinearLayout column(Activity activity) { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private static ScrollView scroll(Activity activity,View content) { ScrollView view=new ScrollView(activity); view.addView(content); return view; }
    private static int dp(Activity activity,float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}

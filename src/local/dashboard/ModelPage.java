package local.dashboard;

import android.app.Activity;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ListPopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.slider.Slider;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Sets the building that the sun and wind are shown on, and what stands round it. The picture on top follows every change. */
final class ModelPage {
    /** The key it is kept under in the settings. */
    private static final String KEY="sun-model"; private static final float LEFT=-24, TOP=438, WIDE=593, HIGH=244;
    private final Activity activity; private SiteModel model; private final SunPathDiagram diagram=new SunPathDiagram(Md.font(400)); private final LinearLayout body; private final View picture; private final TextView about; private final Runnable changed;

    static SiteModel read(Activity activity) { return SiteModel.read(DashboardSettings.store(activity).getString(KEY,"")); }

    /** @param minute the time of day whose shadows are shown */
    static void show(Activity activity,java.time.LocalDate day,int minute,Runnable changed) { new ModelPage(activity,day,minute,changed); }
    private ModelPage(Activity activity,java.time.LocalDate day,int minute,Runnable changed) {
        this.activity=activity; this.changed=changed; model=read(activity); int[] solar=Almanac.sun(day); diagram.prepare(day,solar[0],solar[1]); diagram.model(model);
        LinearLayout whole=column(); picture=new View(activity) {
            @Override protected void onMeasure(int width,int height) { int wide=MeasureSpec.getSize(width); setMeasuredDimension(wide,Math.round(wide*HIGH/WIDE)); }
            @Override protected void onDraw(Canvas c) { float s=getWidth()/WIDE; c.scale(s,s); c.translate(-LEFT,-TOP); diagram.drawScene(c,minute); diagram.drawMoving(c,minute,Double.NaN,0,Double.NaN,0); }
        }; whole.addView(picture); about=Popup.text(activity,"",Type.CAPTION,Md.ON_SURFACE_VARIANT); about.setGravity(Gravity.CENTER); about.setPadding(0,dp(4),0,dp(8)); whole.addView(about); rule(whole);
        body=column(); body.setPadding(0,0,0,dp(24)); ScrollView scroll=new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.addView(body); whole.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); fill(); Popup.page(activity,"Model",whole,Popup.close("Back"),new Popup.Action("Sample house",Popup.PLAIN,()->{ model=null; keep(); fill(); return false; }));
    }
    private void keep() { DashboardSettings.store(activity).edit().putString(KEY,model==null?"":model.write()).apply(); diagram.model(model); picture.invalidate(); say(); changed.run(); }
    private void say() { about.setText(model==null?"Sample house. Change anything below to set your own.":model.about()); }
    /** The first change makes a model of one's own. */
    private void set(java.util.function.Consumer<SiteModel> change) { if(model==null) model=new SiteModel(); change.accept(model); keep(); }

    private void fill() {
        body.removeAllViews(); say(); SiteModel now=model==null?new SiteModel():model; section("Your building"); choice("Shape",SiteModel.SHAPES,now.shape,at->{ set(m->m.shape=at); fill(); });
        if(now.shape==SiteModel.L) choice("Open corner",SiteModel.CORNERS,now.faces,at->set(m->m.faces=at)); if(now.shape==SiteModel.U) choice("Open side",SiteModel.SIDES,now.faces,at->set(m->m.faces=at));
        amount("Storeys",1,10,now.storeys,ModelPage::storeys,at->set(m->m.storeys=at)); amount("East to west",6,30,now.width,at->at+" m",at->set(m->m.width=at)); amount("North to south",6,30,now.depth,at->at+" m",at->set(m->m.depth=at));
        for(int i=0;i<4;i++) {
            int side=i; SiteModel.Side one=now.sides[i]; section(SiteModel.SIDES[i]+" side"); choice("What is there",SiteModel.KINDS,one.kind,at->{ set(m->m.sides[side].kind=at); fill(); });
            if(one.kind==SiteModel.BUILDING) amount("Storeys",1,10,one.storeys,ModelPage::storeys,at->set(m->m.sides[side].storeys=at)); if(one.kind==SiteModel.TREES) amount("Tree height",3,15,one.height,at->at+" m",at->set(m->m.sides[side].height=at));
            if(one.kind!=SiteModel.OPEN) amount("Distance",2,15,one.distance,at->at+" m",at->set(m->m.sides[side].distance=at));
        }
        TextView note=Popup.text(activity,"Each storey is "+SiteModel.STOREY+" m. A building next door is drawn 8 m deep, and trees as a row. Shadows are shown on the ground, not on walls. The wind is a sketch of how it goes round, not a study.",Type.CAPTION,Md.ON_SURFACE_VARIANT); note.setLineSpacing(dp(2),1); note.setPadding(0,dp(16),0,0); body.addView(note);
    }
    private static String storeys(int count) { return count+", "+count*SiteModel.STOREY+" m"; }

    private void section(String name) { body.addView(Popup.section(activity,name)); rule(body); }
    private LinearLayout line(String name) { LinearLayout line=new LinearLayout(activity); line.setGravity(Gravity.CENTER_VERTICAL); line.addView(Popup.text(activity,name,Type.BODY,Md.ON_SURFACE),new LinearLayout.LayoutParams(dp(112),-2)); body.addView(line,new LinearLayout.LayoutParams(-1,dp(Md.TOUCH))); return line; }
    private void amount(String name,int least,int most,int value,IntFunction<String> say,IntConsumer take) {
        LinearLayout line=line(name); Slider slider=new Slider(activity); slider.setValueFrom(least); slider.setValueTo(most); slider.setStepSize(1); slider.setValue(value); slider.setTickVisible(false); slider.setLabelBehavior(com.google.android.material.slider.LabelFormatter.LABEL_GONE); slider.setLabelFormatter(at->say.apply(Math.round(at))); slider.setContentDescription(name); Md.style(slider);
        TextView told=Popup.text(activity,say.apply(value),Type.BODY,Md.ON_SURFACE); told.setGravity(Gravity.RIGHT); slider.addOnChangeListener((which,at,user)->{ if(!user) return; told.setText(say.apply(Math.round(at))); take.accept(Math.round(at)); }); line.addView(slider,new LinearLayout.LayoutParams(0,dp(Md.TOUCH),1)); line.addView(told,new LinearLayout.LayoutParams(dp(64),-2));
    }
    /** A field that opens a list under it. */
    private void choice(String name,String[] names,int chosen,IntConsumer take) {
        LinearLayout line=line(name); TextView field=Popup.text(activity,names[chosen],Type.BODY,Md.ON_SURFACE); field.setGravity(Gravity.CENTER_VERTICAL); field.setPadding(dp(Md.INSET),0,dp(Md.INSET),0); field.setBackground(Md.input(activity,false,false)); field.setCompoundDrawablesRelative(null,null,Popup.drawable(activity,"ic_expand",Md.ICON,Md.ON_SURFACE_VARIANT),null); field.setContentDescription(name+", "+names[chosen]);
        int[] at={chosen}; field.setOnClickListener(v->{
            ListPopupWindow list=new ListPopupWindow(activity); list.setAnchorView(field); list.setModal(true); list.setBackgroundDrawable(Md.shape(activity,Md.CONTAINER_HIGH)); list.setAdapter(new android.widget.ArrayAdapter<String>(activity,0,names) {
                @Override public View getView(int place,View old,android.view.ViewGroup parent) { TextView item=Popup.text(activity,names[place],Type.BODY,place==at[0]?Md.PRIMARY:Md.ON_SURFACE); item.setGravity(Gravity.CENTER_VERTICAL); item.setPadding(dp(Md.INSET),0,dp(Md.INSET),0); item.setMinHeight(dp(Md.TOUCH)); item.setSelected(place==at[0]); return item; } });
            list.setOnItemClickListener((parent,item,place,id)->{ list.dismiss(); at[0]=place; field.setText(names[place]); field.setContentDescription(name+", "+names[place]); take.accept(place); }); list.show(); if(list.getListView()!=null) list.getListView().setDividerHeight(0);
        });
        line.addView(field,new LinearLayout.LayoutParams(0,dp(Md.TOUCH),1));
    }
    private void rule(LinearLayout into) { View rule=new View(activity); rule.setBackgroundColor(Md.OUTLINE_VARIANT); into.addView(rule,new LinearLayout.LayoutParams(-1,dp(1))); }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}

package local.dashboard;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.function.IntConsumer;

/** Everything that can be set in ARTO, on one page. */
final class SettingsPage {
    private final ArtoActivity activity; private final SharedPreferences data; private Dialog page; private LinearLayout body; private ScrollView scroll;

    private SettingsPage(ArtoActivity activity) { this.activity=activity; data=DashboardSettings.store(activity); }

    static void show(ArtoActivity activity) {
        SettingsPage made=new SettingsPage(activity); made.scroll=new ScrollView(activity); made.scroll.setVerticalScrollBarEnabled(false); made.body=column(activity); made.scroll.addView(made.body); made.fill();
        made.page=Popup.page(activity,"Settings",made.scroll,Popup.close("Back"));
    }

    private void fill() {
        body.removeAllViews();
        LinearLayout card=card("You",""); way(card,"Architect and company",Profile.about(activity),()->Profile.show(activity,()->{ fill(); activity.moved(); }));
        LinearLayout look=card("Appearance",""); choice(look,"Theme",Look.NAMES,Look.chosen(activity),at->{ page.dismiss(); Look.choose(activity,at); }); note(look,"System follows the light or dark setting of the phone.");
        card=card("City","The weather, air, sun path and Panchanga are for this place.");
        MaterialButton change=button("Change",()->City.pick(activity,()->{ activity.moved(); fill(); })); City city=City.chosen(activity); line(card,city.name,city.state,change);

        card=card("Panchanga",""); toggle(card,"Show the Panchanga","Tithi, nakshatra, yoga, karana and Rahu Kala",Almanac.ON,true);
        if(Almanac.on(activity)) {
            note(card,"Worked out on this phone for your city, anywhere in India, from the positions of the sun and the moon, with the Lahiri zodiac of the national calendar. Checked against NASA/JPL.");
            choice(card,"Months end at",new String[]{"New moon","Full moon"},Almanac.fullMoon(activity)?1:0,at->put(Almanac.FULL_MOON,at==1)); note(card,Almanac.fullMoon(activity)?"Purnimanta, as in most of the north, with the Vikram Samvat year.":"Amanta, as in Karnataka, Maharashtra, Gujarat, Andhra Pradesh and Telangana, with the Shaka year.");
        }

        card=card("Daily focus",""); toggle(card,"Chime when a timer ends","",DashboardSettings.CHIME,true);

        card=card("ARTO",""); way(card,"Backup","Daily on this phone, and in Google Drive",activity::showBackup); way(card,"Use on PC","In its browser, over your Wi-Fi",()->PcLink.show(activity)); way(card,"About ARTO",Maker.line(activity),activity::showAbout);
    }
    private void put(String key,boolean on) { data.edit().putBoolean(key,on).apply(); activity.moved(); int at=scroll.getScrollY(); fill(); scroll.post(()->scroll.scrollTo(0,at)); }

    private static LinearLayout column(ArtoActivity activity) { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private LinearLayout card(String name,String about) {
        LinearLayout card=column(activity); card.setPadding(0,dp(12),0,dp(8)); if(body.getChildCount()>0) { View rule=new View(activity); rule.setBackgroundColor(Md.OUTLINE_VARIANT); body.addView(rule,new LinearLayout.LayoutParams(-1,dp(1))); } LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2); body.addView(card,size);
        TextView title=Popup.text(activity,name,Type.BODY,Md.PRIMARY); Md.face(title,600); Md.heading(title); title.setPadding(0,0,0,dp(4)); card.addView(title); if(!about.isEmpty()) note(card,about); return card;
    }
    private void note(LinearLayout card,String words) { TextView text=Popup.text(activity,words,Type.CAPTION,Md.ON_SURFACE_VARIANT); text.setPadding(0,dp(4),0,dp(4)); card.addView(text); }
    /** A line that opens a page of its own. */
    private void way(LinearLayout card,String name,String about,Runnable click) {
        LinearLayout line=Popup.item(activity,"",name,about,click); android.widget.ImageView next=new android.widget.ImageView(activity); next.setImageDrawable(Popup.drawable(activity,"ic_next",Md.ICON,Md.ON_SURFACE_VARIANT)); line.addView(next,new LinearLayout.LayoutParams(dp(Md.ICON),dp(Md.ICON))); card.addView(line,new LinearLayout.LayoutParams(-1,-2));
    }
    private void line(LinearLayout card,String name,String about,View control) {
        if(control instanceof MaterialButton) control.setContentDescription((((MaterialButton)control).length()==0?control.getContentDescription():((MaterialButton)control).getText())+", "+name); LinearLayout line=new LinearLayout(activity),words=column(activity); line.setGravity(Gravity.CENTER_VERTICAL); line.setMinimumHeight(dp(Md.TOUCH)); words.addView(Popup.text(activity,name,Type.TITLE,Md.ON_SURFACE)); if(!about.isEmpty()) words.addView(Popup.text(activity,about,Type.BODY,Md.ON_SURFACE_VARIANT));
        LinearLayout.LayoutParams room=new LinearLayout.LayoutParams(0,-2,1); room.setMargins(0,0,dp(12),0); line.addView(words,room); LinearLayout.LayoutParams end=new LinearLayout.LayoutParams(-2,dp(Md.TOUCH)); if(control instanceof MaterialButton) end.setMargins(0,0,-dp(((MaterialButton)control).length()==0?Md.EDGE:8),0); line.addView(control,end); card.addView(line,new LinearLayout.LayoutParams(-1,-2));
    }
    private void toggle(LinearLayout card,String name,String about,String key,boolean usual) { MaterialSwitch control=new MaterialSwitch(activity); Md.style(control); control.setChecked(data.getBoolean(key,usual)); control.setContentDescription(name); control.setOnCheckedChangeListener((button,on)->put(key,on)); line(card,name,about,control); }
    private MaterialButton button(String name,Runnable click) { MaterialButton sign=Popup.sign(activity,name,Md.PRIMARY,click); if(sign!=null) return sign; MaterialButton button=Popup.button(activity,name,Popup.PLAIN,click); button.setTextColor(Md.PRIMARY); return button; }
    private void choice(LinearLayout card,String name,String[] names,int chosen,IntConsumer choose) {
        TextView title=Popup.text(activity,name,Type.TITLE,Md.ON_SURFACE); title.setPadding(0,dp(8),0,dp(4)); if(!name.equals("Theme")) card.addView(title);
        card.addView(Popup.switcher(activity,names,chosen,choose),new LinearLayout.LayoutParams(-1,-2));
    }
    private int dp(float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}

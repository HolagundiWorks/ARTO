package local.dashboard;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.drawerlayout.widget.DrawerLayout;

import java.util.function.IntConsumer;

/** The app's main places, on a panel that comes in over the page from the side of its button. */
final class SidePanel extends DrawerLayout {
    private static final int WIDTH=240;
    private final LinearLayout[] lines; private final ImageView[] signs; private final TextView[] names; private final View panel;

    /** @param places name and icon. @param above what the phone's own bar takes at the top, in pixels */
    SidePanel(Activity activity,View page,String[][] places,int above,IntConsumer choose) {
        super(activity); lines=new LinearLayout[places.length]; signs=new ImageView[places.length]; names=new TextView[places.length]; addView(page,new LayoutParams(-1,-1));
        LinearLayout list=new LinearLayout(activity); list.setOrientation(LinearLayout.VERTICAL); list.setPadding(dp(Md.GAP),above,dp(Md.GAP),dp(Md.edge+Md.GAP)); Popup.logo(activity,list,Md.MARGIN-Md.GAP); list.addView(new View(activity),new LinearLayout.LayoutParams(1,dp(Md.GAP)));
        for(int i=0;i<places.length;i++) {
            int at=i; LinearLayout line=lines[i]=new LinearLayout(activity); line.setGravity(Gravity.CENTER_VERTICAL); line.setPadding(dp(12),0,dp(12),0); line.setContentDescription(places[i][0]);
            ImageView sign=signs[i]=new ImageView(activity); sign.setImageDrawable(activity.getDrawable(getResources().getIdentifier(places[i][1],"drawable",activity.getPackageName())).mutate()); line.addView(sign,new LinearLayout.LayoutParams(dp(Md.ICON),dp(Md.ICON)));
            TextView name=names[i]=Popup.text(activity,places[i][0],Type.TITLE,Md.ON_SURFACE); name.setIncludeFontPadding(false); name.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); LinearLayout.LayoutParams words=new LinearLayout.LayoutParams(0,-2,1); words.setMargins(dp(12),0,0,0); line.addView(name,words);
            line.setOnClickListener(view->{ closeDrawer(Gravity.RIGHT); choose.accept(at); }); LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,dp(40)); size.setMargins(0,0,0,dp(4)); list.addView(line,size);
        }
        ScrollView scroll=new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.setBackgroundColor(Md.CONTAINER); scroll.setClickable(true); scroll.addView(list); panel=scroll;
        addView(panel,new LayoutParams(dp(WIDTH),-1,Gravity.RIGHT)); setDrawerTitle(Gravity.RIGHT,"Menu"); setDrawerElevation(0); mark(-1);
    }

    boolean shown() { return isDrawerOpen(Gravity.RIGHT); }
    void toggle() { if(shown()) closeDrawer(Gravity.RIGHT); else openDrawer(Gravity.RIGHT); }
    void mark(int place) {
        for(int i=0;i<lines.length;i++) { boolean on=i==place; lines[i].setSelected(on); lines[i].setBackground(Md.press(getContext(),on?Md.SECONDARY_CONTAINER:0)); signs[i].setColorFilter(on?Md.ON_SURFACE:Md.ON_SURFACE_VARIANT); Md.face(names[i],on?600:400); }
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

package local.dashboard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Home lying on its side, to stand on a desk: the screen stays on for as long as this is open. */
public final class DeskActivity extends AppCompatActivity {
    /** In the result: which list was tapped, for ARTO to open. */
    static final String TASKS="tasks";
    private final Handler handler=new Handler(Looper.getMainLooper()); private Outside outside; private HomeView home; private TextView battery; private LinearLayout screen; private long lastBackup;
    private final BroadcastReceiver power=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) {
            int level=intent.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=intent.getIntExtra(BatteryManager.EXTRA_SCALE,100); boolean plugged=intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0; int percent=scale<=0?-1:Math.round(100f*level/scale);
            battery.setText(level<0?"":percent+"%"+(!plugged && percent<=30?" · Plug in to stay on":"")); battery.setTextColor(!plugged && percent<=30?Md.WARNING:Md.ON_SURFACE_VARIANT);
        }
    };
    private final Runnable tick=new Runnable() {
        @Override public void run() {
            home.update(); greet(); outside.refresh(); if(System.currentTimeMillis()-lastBackup>=3600000) backUp();
            // A few pixels to and fro, so that nothing burns into a screen that never rests.
            int step=(int)(System.currentTimeMillis()/60000%6),move=step<=3?step:6-step; for(android.view.View one:new android.view.View[]{head,home}) { one.setTranslationX(move*getResources().getDisplayMetrics().density); one.setTranslationY(move*getResources().getDisplayMetrics().density); } handler.postDelayed(this,1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        Look.before(this); super.onCreate(state); Md.init(this); Look.apply(this); City.chosen(this).use(); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(Build.VERSION.SDK_INT>=28) { WindowManager.LayoutParams window=getWindow().getAttributes(); window.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; getWindow().setAttributes(window); }
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(),false); getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0);
        outside=new Outside(this,()->{ if(home!=null) home.refresh(); }); home=new HomeView(this,outside,()->leave(false),()->leave(true),()->{ },true);
        screen=new LinearLayout(this); screen.setOrientation(LinearLayout.VERTICAL); screen.setBackgroundColor(Md.SURFACE); LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(dp(Md.MARGIN),dp(4),dp(Md.MARGIN),dp(4));
        // The greeting at the left; at the right the logo, and under it the battery and the way back.
        LinearLayout words=new LinearLayout(this),right=new LinearLayout(this),line=new LinearLayout(this); words.setOrientation(LinearLayout.VERTICAL); right.setOrientation(LinearLayout.VERTICAL); line.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
        greeting=Popup.text(this,"",Type.DISPLAY,Md.ON_SURFACE); greeting.setSingleLine(true); greeting.setEllipsize(android.text.TextUtils.TruncateAt.END); under=Popup.text(this,"",Type.BODY,Md.ON_SURFACE_VARIANT); under.setSingleLine(true); under.setEllipsize(android.text.TextUtils.TruncateAt.END); words.addView(greeting); words.addView(under); top.addView(words,new LinearLayout.LayoutParams(0,-2,1)); Popup.logo(this,right,0);
        battery=Popup.text(this,"",Type.CAPTION,Md.ON_SURFACE_VARIANT); LinearLayout.LayoutParams edge=new LinearLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); edge.setMargins(0,0,-dp(Md.EDGE),0); line.addView(battery,new LinearLayout.LayoutParams(-2,-2)); line.addView(Popup.icon(this,"ic_upright","Back to upright",this::finish),edge); right.addView(line,new LinearLayout.LayoutParams(-1,-2)); top.addView(right,new LinearLayout.LayoutParams(-2,-2));
        screen.addView(top,new LinearLayout.LayoutParams(-1,-2)); android.view.View rule=new android.view.View(this); rule.setBackgroundColor(Md.OUTLINE_VARIANT); LinearLayout.LayoutParams thin=new LinearLayout.LayoutParams(-1,dp(1)); thin.setMargins(dp(Md.MARGIN),0,dp(Md.MARGIN),0); screen.addView(rule,thin); head=top; greet(); screen.addView(home,new LinearLayout.LayoutParams(-1,0,1)); setContentView(screen);
        // Clear of the camera's hole, whichever end it is at.
        screen.setOnApplyWindowInsetsListener((view,insets)->{ if(Build.VERSION.SDK_INT>=28) { android.view.DisplayCutout hole=insets.getDisplayCutout(); int side=hole==null?0:Math.max(hole.getSafeInsetLeft(),hole.getSafeInsetRight()); view.setPadding(side,0,side,0); } return insets; });
    }
    private TextView greeting,under; private LinearLayout head;
    private void greet() { String now=Profile.greeting(this); if(!now.contentEquals(greeting.getText())) { greeting.setText(now); under.setText(Profile.under(this)); } }
    private void leave(boolean tasks) { setResult(RESULT_OK,new Intent().putExtra(TASKS,tasks)); finish(); }
    private void backUp() { lastBackup=System.currentTimeMillis(); DailyBackup.run(this); }

    @Override public void onConfigurationChanged(android.content.res.Configuration now) { super.onConfigurationChanged(now); Look.follow(this); }
    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has); Look.follow(this); if(!has) return; androidx.core.view.WindowInsetsControllerCompat bars=new androidx.core.view.WindowInsetsControllerCompat(getWindow(),screen); bars.setSystemBarsBehavior(androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); bars.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
    }
    @Override protected void onStart() { super.onStart(); registerReceiver(power,new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); PomodoroTimer.restore(this); lastBackup=System.currentTimeMillis(); home.refresh(); handler.post(tick); }
    @Override protected void onStop() { handler.removeCallbacks(tick); unregisterReceiver(power); super.onStop(); }
    @Override protected void onDestroy() { outside.close(); super.onDestroy(); }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

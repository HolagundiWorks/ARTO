package local.dashboard;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** ARTO on the phone's home screen: today, the open tasks, what is coming up, and the tools. */
public abstract class Widgets extends AppWidgetProvider {
    /** In the intent that a widget opens ARTO with: the place to open. */
    static final String OPEN="local.arto.widget.OPEN", PLACE="place";
    private static final String DONE="local.arto.widget.DONE";
    private static final int HEAD=44, ROW=36, SHOWN=3;
    private static final DateTimeFormatter CLOCK=DateTimeFormatter.ofPattern("h:mm a",Locale.ENGLISH), DAY=DateTimeFormatter.ofPattern("EEE, d MMM",Locale.ENGLISH);

    public static final class Today extends Widgets {
        @Override RemoteViews made(Context context,int rows) { return today(context); }
        /** Draws what is known, and again once the weather has come. */
        @Override public void onUpdate(Context context,AppWidgetManager manager,int[] ids) {
            super.onUpdate(context,manager,ids); BroadcastReceiver.PendingResult waiting=goAsync(); Outside[] news={null}; boolean[] over={false};
            news[0]=new Outside(context.getApplicationContext(),()->{ if(over[0]) return; over[0]=true; super.onUpdate(context,manager,ids); news[0].close(); if(waiting!=null) waiting.finish(); }); news[0].refresh();
        }
    }
    public static final class Tasks extends Widgets {
        @Override RemoteViews made(Context context,int rows) { return tasks(context,rows); }
        @Override public void onReceive(Context context,Intent intent) {
            if(!DONE.equals(intent.getAction())) { super.onReceive(context,intent); return; }
            Uri which=intent.getData(); if(which==null || which.getLastPathSegment()==null) return; new PersonalData(context).done(which.getLastPathSegment(),true);
            if(App.host!=null) App.host.planChanged(); else update(context);
        }
    }
    public static final class Schedule extends Widgets { @Override RemoteViews made(Context context,int rows) { return schedule(context,rows); } }
    public static final class Tools extends Widgets { @Override RemoteViews made(Context context,int rows) { return tools(context); } }

    abstract RemoteViews made(Context context,int rows);

    @Override public void onUpdate(Context context,AppWidgetManager manager,int[] ids) { for(int id:ids) draw(context,manager,id); }
    @Override public void onAppWidgetOptionsChanged(Context context,AppWidgetManager manager,int id,Bundle size) { draw(context,manager,id); }
    private void draw(Context context,AppWidgetManager manager,int id) {
        City.chosen(context).use(); int tall=manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,0); manager.updateAppWidget(id,made(context,tall<=0?SHOWN:Math.max(1,Math.min(12,(tall-HEAD)/ROW))));
    }

    /** All of them again, after something in ARTO has changed. */
    static void update(Context context) {
        AppWidgetManager manager=AppWidgetManager.getInstance(context); if(manager==null) return;
        for(Widgets one:new Widgets[]{new Today(),new Tasks(),new Schedule()}) for(int id:manager.getAppWidgetIds(new ComponentName(context,one.getClass()))) one.draw(context,manager,id);
    }

    // What they show

    private static RemoteViews today(Context context) {
        RemoteViews all=views(context,"widget_today"); Outside known=new Outside(context.getApplicationContext(),()->{ }); double degrees=known.temperature(),index=known.aqi(); String sky=known.sky(); known.close();
        all.setTextViewText(id(context,"place"),Place.name); boolean warm=!Double.isNaN(degrees),air=!Double.isNaN(index); int number=(int)Math.round(index);
        all.setTextViewText(id(context,"heat"),warm?Math.round(degrees)+"°C":""); all.setTextViewText(id(context,"sky"),warm?sky:""); all.setTextViewText(id(context,"air"),air?"AQI "+number:"");
        if(warm) color(all,id(context,"heat"),WeatherWords.heat(degrees)); if(air) color(all,id(context,"air"),number<=50?1:number<=100?2:number<=150?3:4);
        all.setOnClickPendingIntent(android.R.id.background,open(context,"home")); return all;
    }
    private static RemoteViews tasks(Context context,int rows) {
        RemoteViews all=list(context,"Tasks","plan_checklist","tasks","task","Add a task"); PersonalData data=new PersonalData(context); List<PersonalData.Entry> open=new ArrayList<>(data.tasks()); open.addAll(data.followUps()); open.removeIf(one->data.done(one.id));
        for(int i=0;i<Math.min(rows,open.size());i++) {
            PersonalData.Entry one=open.get(i); RemoteViews row=row(context,one.text,"","tasks"); int tick=id(context,"tick"); row.setContentDescription(tick,"Done: "+one.text);
            row.setOnClickPendingIntent(tick,PendingIntent.getBroadcast(context,0,new Intent(context,Tasks.class).setAction(DONE).setData(new Uri.Builder().scheme("arto").authority("done").appendPath(one.id).build()),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)); all.addView(id(context,"rows"),row);
        }
        return all;
    }
    private static RemoteViews schedule(Context context,int rows) {
        RemoteViews all=list(context,"Coming up","carbon_calendar","schedule","meeting","Add to the schedule"); long now=System.currentTimeMillis(); int shown=0; LocalDate today=LocalDate.now(PersonalData.HOSPET);
        for(PersonalData.Entry one:new PersonalData(context).appointments()) if(one.time>=now && shown<rows) {
            shown++; ZonedDateTime at=Instant.ofEpochMilli(one.time).atZone(PersonalData.HOSPET); RemoteViews row=row(context,one.text,(at.toLocalDate().equals(today)?"Today":at.format(DAY))+" · "+at.format(CLOCK),"schedule"); row.setViewVisibility(id(context,"tick"),View.GONE); all.addView(id(context,"rows"),row);
        }
        return all;
    }
    private static RemoteViews tools(Context context) { RemoteViews all=views(context,"widget_tools"); for(String one:new String[]{"projects","notes","measure","calculator"}) all.setOnClickPendingIntent(id(context,one),open(context,one)); return all; }

    private static RemoteViews list(Context context,String name,String icon,String place,String add,String adding) {
        RemoteViews all=views(context,"widget_list"); all.setTextViewText(id(context,"name"),name); all.setImageViewResource(id(context,"sign"),resource(context,icon,"drawable")); all.setContentDescription(id(context,"add"),adding);
        all.setOnClickPendingIntent(android.R.id.background,open(context,place)); all.setOnClickPendingIntent(id(context,"add"),open(context,add)); all.removeAllViews(id(context,"rows")); return all;
    }
    private static RemoteViews row(Context context,String words,String when,String place) { RemoteViews row=views(context,"widget_row"); row.setTextViewText(id(context,"words"),words); row.setTextViewText(id(context,"when"),when); row.setViewVisibility(id(context,"when"),when.isEmpty()?View.GONE:View.VISIBLE); row.setOnClickPendingIntent(id(context,"row"),open(context,place)); return row; }

    private static PendingIntent open(Context context,String place) { return PendingIntent.getActivity(context,0,new Intent(context,ArtoActivity.class).setAction(OPEN).setData(Uri.parse("arto://open/"+place)).putExtra(PLACE,place).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE); }
    private static int resource(Context context,String name,String kind) { return context.getResources().getIdentifier(name,kind,context.getPackageName()); }
    private static int id(Context context,String name) { return resource(context,name,"id"); }
    private static RemoteViews views(Context context,String layout) { return new RemoteViews(context.getPackageName(),resource(context,layout,"layout")); }

    /** From 0, cold, to 4, an alert. The home screen has the phone's theme, whichever ARTO itself is set to. */
    private static void color(RemoteViews in,int view,int grade) {
        int light=grade(Tokens.LIGHT,grade),dark=grade(Tokens.DARK,grade); if(Build.VERSION.SDK_INT>=31) in.setColorInt(view,"setTextColor",light,dark); else in.setTextColor(view,Look.dark(android.content.res.Resources.getSystem().getConfiguration())?dark:light);
    }
    private static int grade(Tokens of,int grade) { return new int[]{of.link,of.successText,of.warningText,of.cautionText,of.error}[grade]; }

    // The page in Settings

    /** Each widget as it will look, with a button that puts it on the home screen. */
    static void show(Activity activity) {
        float density=activity.getResources().getDisplayMetrics().density; LinearLayout list=new LinearLayout(activity); list.setOrientation(LinearLayout.VERTICAL); AppWidgetManager manager=AppWidgetManager.getInstance(activity);
        boolean able=manager!=null && manager.isRequestPinAppWidgetSupported(); android.content.Context plain=activity.getApplicationContext().createConfigurationContext(activity.getResources().getConfiguration()); // The home screen draws them with the phone's own views, not those of AndroidX.
        String[] names={"Today","Tasks","Coming up","Tools"}; Widgets[] all={new Today(),new Tasks(),new Schedule(),new Tools()}; int[] tall={144,HEAD+2*ROW,HEAD+2*ROW,68};
        if(!able) { TextView none=Popup.text(activity,"The home screen now in use cannot hold widgets. Choose another in the phone’s settings, under Apps, Choose default apps, Home app.",Type.BODY,Md.ON_SURFACE); none.setPadding(0,Math.round(4*density),0,Math.round(8*density)); list.addView(none); }
        for(int i=0;i<all.length;i++) {
            Widgets one=all[i]; LinearLayout line=new LinearLayout(activity); line.setGravity(android.view.Gravity.CENTER_VERTICAL); TextView name=Popup.text(activity,names[i],Type.TITLE,Md.ON_SURFACE); line.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            if(able) line.addView(Popup.icon(activity,"ic_add","Add "+names[i]+" to the home screen",()->manager.requestPinAppWidget(new ComponentName(activity,one.getClass()),null,null)),new LinearLayout.LayoutParams(Math.round(Md.TOUCH*density),Math.round(Md.TOUCH*density))); list.addView(line,new LinearLayout.LayoutParams(-1,Math.round(Md.TOUCH*density)));
            FrameLayout frame=new FrameLayout(activity) { @Override public boolean onInterceptTouchEvent(android.view.MotionEvent event) { return true; } }; frame.addView(one.made(activity,2).apply(plain,frame),new FrameLayout.LayoutParams(-1,-1)); frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,Math.round(tall[i]*density)); size.setMargins(0,0,0,Math.round(8*density)); list.addView(frame,size);
        }
        ScrollView scroll=new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.addView(list); Popup.page(activity,"Widgets",scroll,Popup.close("Back"));
    }
}

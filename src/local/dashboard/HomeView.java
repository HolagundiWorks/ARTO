package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;

/** ARTO's dashboard, in cards one under the other, or in three columns while the phone stands on a desk. */
final class HomeView extends ScrollView {
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("h:mm",Locale.ENGLISH), HALF=DateTimeFormatter.ofPattern("a",Locale.ENGLISH);
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("EEE, d MMMM yyyy",Locale.ENGLISH), NEXT=DateTimeFormatter.ofPattern("EEE, d MMM · h:mm a",Locale.ENGLISH);
    private final Activity activity; private final PersonalData data; private final Outside outside;
    private final TextView time,half,date,place,sunTimes,temperature,sky,range,aqi,quality,dust,damp,rise,set,tithi,paksha,until;
    private final ImageView moon,arrow; private final LinearLayout days,lunar; private boolean open;
    final PomodoroView focus; private final LinearLayout you,next; private final Runnable plan,tasks;
    private Almanac almanac; private String almanacFor="",told=""; private JSONArray path; private String pathFor=""; private long minute;

    /** `plan` opens Schedule, `city` the choice of the place, `changed` runs after the timer was touched. */
    HomeView(Activity activity,Outside outside,Runnable plan,Runnable tasks,Runnable city) { this(activity,outside,plan,tasks,city,false); }
    HomeView(Activity activity,Outside outside,Runnable plan,Runnable tasks,Runnable city,boolean desk) {
        super(activity); this.desk=desk; this.activity=activity; this.outside=outside; data=new PersonalData(activity);
        setVerticalScrollBarEnabled(false); LinearLayout all=column(); all.setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),desk?dp(Md.MARGIN):dp(Md.below)); addView(all); LinearLayout middle=all,last=all;
        if(desk) { setFillViewport(true); LinearLayout whole=all; whole.setOrientation(LinearLayout.HORIZONTAL); all=side(whole,1.25f); middle=side(whole,1); last=side(whole,1); last.setGravity(Gravity.TOP); }

        LinearLayout card=card(all),line=row(); time=label("",desk?80:40,Md.ON_SURFACE,400); half=label("",Type.TITLE,Md.ON_SURFACE_VARIANT,500); time.setSingleLine(true); half.setSingleLine(true); half.setPadding(dp(4),0,0,dp(desk?14:6)); line.setGravity(Gravity.BOTTOM); line.addView(time); line.addView(half); line.addView(new View(activity),new LinearLayout.LayoutParams(0,1,1));
        place=label("",Type.TITLE,Md.PRIMARY,500); place.setCompoundDrawablesWithIntrinsicBounds(icon("carbon_location",Md.ICON,Md.PRIMARY),null,null,null); place.setCompoundDrawablePadding(dp(4)); place.setSingleLine(true); place.setEllipsize(TextUtils.TruncateAt.END); place.setMaxWidth(dp(150)); place.setMinHeight(dp(40)); if(!desk) { place.setOnClickListener(v->city.run()); line.addView(place); } card.addView(line);
        date=label("",Type.TITLE,Md.ON_SURFACE,500); line=row(); line.addView(date,new LinearLayout.LayoutParams(0,-2,1)); sunTimes=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); line.addView(desk?place:sunTimes); card.addView(line,above(2));
        lunar=row(); lunar.setMinimumHeight(dp(Md.TOUCH)); moon=new ImageView(activity) { @Override protected void onDraw(Canvas canvas) { Path disk=new Path(); disk.addCircle(getWidth()/2f,getHeight()/2f,getWidth()*.485f,Path.Direction.CW); canvas.save(); canvas.clipPath(disk); super.onDraw(canvas); canvas.restore(); } };
        android.graphics.ColorMatrix gray=new android.graphics.ColorMatrix(); gray.setSaturation(0); moon.setColorFilter(new android.graphics.ColorMatrixColorFilter(gray)); LinearLayout.LayoutParams disk=new LinearLayout.LayoutParams(dp(36),dp(36)); disk.setMargins(0,0,dp(12),0); lunar.addView(moon,disk);
        LinearLayout words=column(); tithi=label("",Type.HEADLINE,Md.ON_SURFACE,600); words.addView(tithi); paksha=label("",Type.BODY,Md.ON_SURFACE_VARIANT,400); words.addView(paksha,above(4)); lunar.addView(words,new LinearLayout.LayoutParams(0,-2,1)); until=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); until.setGravity(Gravity.RIGHT); lunar.addView(until);
        arrow=new ImageView(activity); arrow.setImageDrawable(icon("ic_expand",Md.ICON,Md.ON_SURFACE_VARIANT)); arrow.setScaleType(ImageView.ScaleType.CENTER); lunar.addView(arrow,new LinearLayout.LayoutParams(dp(24),dp(24))); lunar.setOnClickListener(v->{ open=!open; fold(); }); card.addView(rule(),line(8)); card.addView(lunar,above(4)); days=column(); card.addView(days);


        // The weather at the left and the air at the right, with the sun's hours under them.
        card=card(middle); line=row(); line.setGravity(Gravity.TOP); LinearLayout side=column(); temperature=label("",Type.DISPLAY,Md.ON_SURFACE,600); side.addView(temperature); sky=label("",Type.BODY,Md.ON_SURFACE,400); side.addView(sky,above(4)); range=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); side.addView(range,above(4)); line.addView(side,new LinearLayout.LayoutParams(0,-2,1));
        side=column(); aqi=label("",Type.DISPLAY,Md.ON_SURFACE,600); aqi.setGravity(Gravity.RIGHT); side.addView(aqi,above(0)); quality=label("",Type.BODY,Md.ON_SURFACE,400); quality.setGravity(Gravity.RIGHT); side.addView(quality,above(4)); dust=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); dust.setGravity(Gravity.RIGHT); side.addView(dust,above(4)); line.addView(side,new LinearLayout.LayoutParams(0,-2,1)); card.addView(line);
        line=row(); rise=label("",Type.CAPTION,Md.ON_SURFACE,500); mark(rise,"carbon_sunrise",Md.WARNING); line.addView(rise); set=label("",Type.CAPTION,Md.ON_SURFACE,500); mark(set,"carbon_sunset",Md.CAUTION); LinearLayout.LayoutParams apart=new LinearLayout.LayoutParams(-2,-2); apart.setMargins(dp(16),0,dp(12),0); line.addView(set,apart); damp=label("",Type.CAPTION,Md.PRIMARY,400); damp.setGravity(Gravity.RIGHT); card.addView(line,above(12)); if(desk) { damp.setGravity(Gravity.LEFT); card.addView(damp,above(8)); } else line.addView(damp,new LinearLayout.LayoutParams(0,-2,1));


        // The focus timer, and beside it who the architect is; then what is to be done and what comes next.
        card=card(middle); line=row(); line.setGravity(Gravity.TOP); LinearLayout left=column(); left.addView(heading("carbon_timer","Daily focus"),new LinearLayout.LayoutParams(-2,dp(24))); focus=new PomodoroView(activity,()->{}); left.addView(focus,new LinearLayout.LayoutParams(dp(132),dp(132))); line.addView(left); you=column(); LinearLayout.LayoutParams beside=new LinearLayout.LayoutParams(0,-1,1); beside.setMargins(dp(16),0,0,0); card.addView(line); you();
        // On the desk the timer has its card to itself; the greeting over it all names the architect.
        if(!desk) line.addView(you,beside); else { line.setGravity(Gravity.CENTER_HORIZONTAL); left.setGravity(Gravity.CENTER_HORIZONTAL); }
        next=card(last); this.plan=plan; this.tasks=tasks;

        update();
    }

    private final boolean desk;
    /** One of the columns, its cards in the middle of its height, with a rule before it unless it is the first. */
    private LinearLayout side(LinearLayout whole,float share) {
        if(whole.getChildCount()>0) { LinearLayout.LayoutParams rule=new LinearLayout.LayoutParams(dp(1),-1); rule.setMargins(dp(16),dp(8),dp(16),0); whole.addView(rule(),rule); }
        LinearLayout side=column(); side.setGravity(Gravity.CENTER_VERTICAL); whole.addView(side,new LinearLayout.LayoutParams(0,-1,share)); return side;
    }

    /** The architect and the company; a tap opens the profile. */
    private void you() {
        you.removeAllViews(); String[] all=Profile.card(activity); Runnable open=()->Profile.show(activity,this::you); boolean none=(all[0]+all[1]+all[2]+all[3]).isEmpty(); android.graphics.Bitmap logo=Profile.logo(activity);
        LinearLayout words=you; if(!desk) { you.setBackground(Md.press(activity,0)); you.setOnClickListener(v->open.run()); } you.addView(heading("ic_person","Profile"),new LinearLayout.LayoutParams(-2,dp(24))); if(logo!=null) { LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(72),dp(36)); size.setMargins(0,dp(4),0,dp(8)); you.addView(Profile.picture(activity,logo),size); }
        if(none) words.addView(label("Add your name and company, for here and for your PDFs",Type.BODY,Md.ON_SURFACE_VARIANT,400),above(4));
        for(int i=0;i<4;i++) if(!all[i].isEmpty()) { TextView text=label(all[i],i%2==0?Type.TITLE:Type.BODY,i%2==0?Md.ON_SURFACE:Md.ON_SURFACE_VARIANT,i%2==0?500:400); text.setMaxLines(2); text.setEllipsize(TextUtils.TruncateAt.END); words.addView(text,above(i==2?8:4)); }
        you.setContentDescription(none?"Add your profile":"Profile, "+all[0]+", "+all[2]);
    }

    /** The next few tasks and appointments, each opening its page. */
    private void next(ZonedDateTime now) {
        java.util.List<String[]> open=new java.util.ArrayList<>(),coming=new java.util.ArrayList<>(); for(PersonalData.Entry task:data.tasks()) if(!data.done(task.id)) open.add(new String[]{task.text,""}); for(PersonalData.Entry one:data.appointments()) if(one.time>=now.toInstant().toEpochMilli()) coming.add(new String[]{one.text,NEXT.format(Instant.ofEpochMilli(one.time).atZone(PersonalData.HOSPET))});
        StringBuilder of=new StringBuilder(); for(java.util.List<String[]> all:Arrays.asList(open,coming)) { of.append('|').append(all.size()); for(int i=0;i<Math.min(few(),all.size());i++) of.append('/').append(all.get(i)[0]).append(all.get(i)[1]); } if(of.toString().equals(listed)) return; listed=of.toString();
        next.removeAllViews(); list("plan_checklist","Tasks",open,tasks); View rule=rule(); next.addView(rule,line(8)); list("carbon_calendar","Coming up",coming,plan);
    }
    private String listed="";
    /** How many of a list show; the desk has room for more. */
    private int few() { return desk?5:3; }
    private void list(String icon,String name,java.util.List<String[]> all,Runnable open) {
        LinearLayout part=column(); part.setBackground(Md.press(activity,0)); part.setOnClickListener(v->open.run()); part.addView(heading(icon,name+(all.size()>few()?"  "+all.size():"")),new LinearLayout.LayoutParams(-2,dp(28)));
        for(int i=0;i<Math.min(few(),all.size());i++) { LinearLayout line=row(); TextView words=label(all.get(i)[0],Type.BODY,Md.ON_SURFACE,400); words.setSingleLine(true); words.setEllipsize(TextUtils.TruncateAt.END); line.addView(words,new LinearLayout.LayoutParams(0,-1,1)); if(!all.get(i)[1].isEmpty()) line.addView(label(all.get(i)[1],Type.CAPTION,Md.ON_SURFACE_VARIANT,400)); part.addView(line,new LinearLayout.LayoutParams(-1,dp(24))); }
        next.addView(part,above(next.getChildCount()==0?0:4));
    }

    /** Everything again, after another place or other settings were chosen. */
    void moved() { you(); almanacFor=""; told=""; pathFor=""; minute=0; refresh(); }

    /** Once a second while the screen shows. */
    void update() {
        ZonedDateTime now=ZonedDateTime.now(PersonalData.HOSPET); time.setText(now.format(TIME)); half.setText(now.format(HALF)); focus.update();
        if(now.toEpochSecond()/60!=minute) refresh();
    }

    /** What changes with the minute, or with news from outside. */
    void refresh() {
        ZonedDateTime now=ZonedDateTime.now(PersonalData.HOSPET); LocalDate today=now.toLocalDate(); minute=now.toEpochSecond()/60; int[] solar=Almanac.sun(today);
        date.setText(now.format(DATE)); place.setText(Place.name); place.setContentDescription("City: "+Place.name+". Change"); int light=solar[1]-solar[0]; sunTimes.setText("Daylight "+light/60+" h "+light%60+" min"); next(now);
        double degrees=outside.temperature(); temperature.setText(Double.isNaN(degrees)?"--":Math.round(degrees)+"°C"); temperature.setTextColor(WeatherWords.heatColor(degrees)); sky.setText(outside.sky()); range.setText(range(outside.range())); range.setContentDescription(outside.range());
        double index=outside.aqi(); boolean known=!Double.isNaN(index); int number=(int)Math.round(index),color=!known?Md.ON_SURFACE_VARIANT:number<=50?Md.SUCCESS:number<=100?Md.WARNING:number<=150?Md.CAUTION:Md.ERROR; android.text.SpannableString figure=new android.text.SpannableString("AQI  "+(known?""+number:"--")); figure.setSpan(new android.text.style.RelativeSizeSpan(.5f),0,5,0); aqi.setText(figure); aqi.setTextColor(color); quality.setText(known?WeatherWords.air(number):"Unavailable"); quality.setTextColor(color); dust.setText("PM2.5 "+outside.dust().replace(" µg/m³","")); dust.setContentDescription("PM2.5 "+outside.dust());
        rise.setText(Almanac.clock(solar[0])); set.setText(Almanac.clock(solar[1])); damp.setText("Humidity "+outside.humidity()+"  Rain "+outside.rain());
        MoonDisplay.Snapshot shown=outside.moon.snapshot(now.toInstant()); moon.setImageBitmap(shown.image); moon.setVisibility(shown.image==null?GONE:VISIBLE);
        panchanga(today,shown);
    }

    /** The Panchanga of today, or null while it is switched off. */
    private Almanac almanac(LocalDate today) {
        if(!Almanac.on(activity)) return null;
        String of=today.toString(); if(!of.equals(almanacFor)) { almanac=Almanac.of(activity,today); almanacFor=of; }
        return almanac;
    }
    /** Of the Panchanga only the tithi shows, until it is opened. Switched off, the moon stands there by itself. */
    private void panchanga(LocalDate today,MoonDisplay.Snapshot shown) {
        Almanac now=almanac(today); String light=(shown.estimated?"~":"")+shown.illumination+"% illuminated",of=(now==null?"off":almanacFor+Place.name)+shown.phase+light; if(of.equals(told)) return;
        told=of; days.removeAllViews(); lunar.setClickable(now!=null); arrow.setVisibility(now==null?GONE:VISIBLE); until.setText("");
        if(now==null) { tithi.setText(shown.phase); paksha.setText(light); lunar.setContentDescription(shown.phase+", "+light); fold(); return; }
        String[] p=now.parts; tithi.setText(p[0]); paksha.setText(p[1]); until.setText(p[2].replace(", then ","\nthen ")); fold();
        cells("Nakshatra",p[3],now.nakshatraEnds,"Yoga",p[4],now.yogaEnds); cells("Karana",p[5],now.karanaEnds,"Rutu",p[6],"");
        LinearLayout line=row(); line.setBackground(Md.shape(activity,Md.NOTICE)); line.setPadding(dp(12),dp(8),dp(12),dp(8)); line.addView(label("Rahu Kala",Type.BODY,Md.WARNING,500),new LinearLayout.LayoutParams(0,-2,1)); line.addView(label(now.rahu,Type.BODY,Md.WARNING,600)); days.addView(line,above(12)); days.addView(label("Moon: "+shown.phase+", "+light,Type.BODY,Md.ON_SURFACE,400),above(12));
        days.addView(label(p[7],Type.BODY,Md.ON_SURFACE,400),above(4)); days.addView(label(p[8],Type.BODY,Md.ON_SURFACE,400),above(4)); days.addView(label("National calendar: "+now.national,Type.BODY,Md.ON_SURFACE_VARIANT,400),above(4));
        days.addView(rule(),line(12)); if(!now.today.isEmpty()) days.addView(label("Today · "+now.today,Type.BODY,Md.ON_SURFACE,600),above(8));
        for(int i=0;i<now.coming.size();i++) days.addView(label(now.coming.get(i),Type.BODY,Md.ON_SURFACE_VARIANT,400),above(i==0 && now.today.isEmpty()?10:7));
        days.addView(label(now.source,Type.CAPTION,Md.OUTLINE,400),above(12)); fold();
    }
    private void fold() { boolean shown=open && lunar.isClickable(); days.setVisibility(shown?VISIBLE:GONE); arrow.setRotation(shown?180:0); if(lunar.isClickable()) lunar.setContentDescription(tithi.getText()+", "+paksha.getText()+". "+(shown?"Hide":"Show")+" the Panchanga"); }
    private void cells(String... six) {
        LinearLayout line=new LinearLayout(activity); line.setBaselineAligned(false);
        for(int i=0;i<6;i+=3) { LinearLayout cell=column(); cell.addView(label(six[i],Type.CAPTION,Md.OUTLINE,400)); cell.addView(label(six[i+1],Type.TITLE,Md.ON_SURFACE,500),above(4)); if(!six[i+2].isEmpty()) cell.addView(label(six[i+2],Type.CAPTION,Md.ON_SURFACE_VARIANT,400),above(4)); line.addView(cell,new LinearLayout.LayoutParams(0,-2,1)); }
        days.addView(line,above(12));
    }

    /** The same as ARLU gives its page, with the place, and without the Panchanga while that is switched off. */
    JSONObject day(int battery,String charging) throws JSONException {
        ZonedDateTime now=ZonedDateTime.now(PersonalData.HOSPET); LocalDate today=now.toLocalDate(); int[] solar=Almanac.sun(today); JSONObject day=new JSONObject().put("place",Place.name).put("greeting",Profile.greeting(activity)); double degrees=outside.temperature(),index=outside.aqi();
        if(!Double.isNaN(degrees)) day.put("weather",new JSONObject().put("temperature",Math.round(degrees)+"°C").put("sky",outside.sky()).put("range",outside.range()).put("humidity",outside.humidity()).put("rain",outside.rain()).put("wind",outside.wind()));
        if(!Double.isNaN(index)) day.put("air",new JSONObject().put("aqi",Math.round(index)).put("quality",WeatherWords.air((int)Math.round(index))).put("dust",outside.dust()));
        String of=today+Place.name+Place.latitude;
        if(!of.equals(pathFor)) {
            JSONArray points=new JSONArray(); ZonedDateTime midnight=today.atStartOfDay(PersonalData.HOSPET);
            for(int at=solar[0];;at=Math.min(solar[1],at+10)) {
                SkyProjection.Horizontal up=new SkyProjection.SkyTime(midnight.plusMinutes(at).toInstant()).sun(); points.put(new JSONArray().put(at).put(Math.max(0,Math.round(up.altitude()*10)/10.0)).put(Math.round((Math.toDegrees(Math.atan2(up.east,up.north))+360)%360))); if(at>=solar[1]) break;
            }
            path=points; pathFor=of;
        }
        MoonDisplay.Snapshot lunar=outside.moon.snapshot(now.toInstant()); Almanac p=almanac(today); JSONArray coming=new JSONArray(); if(p!=null) for(String one:p.coming) coming.put(one);
        return day.put("sun",path).put("rahu",Almanac.rahu(today)).put("moon",new JSONObject().put("phase",lunar.phase).put("lit",(lunar.estimated?"~":"")+lunar.illumination+"% illuminated").put("picture",lunar.image!=null))
            .put("panchanga",p!=null).put("almanac",p==null?JSONObject.NULL:new JSONArray(Arrays.asList(p.parts))).put("festival",p==null?"":p.today).put("coming",coming).put("battery",battery<0?"--":battery+"%").put("charging",charging);
    }

    private float sp(float size) { return size*getResources().getDisplayMetrics().scaledDensity; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private View rule() { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); return view; }
    private LinearLayout.LayoutParams line(int over) { LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,dp(1)); size.setMargins(0,dp(over),0,0); return size; }
    private LinearLayout.LayoutParams above(int over) { LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2); size.setMargins(0,dp(over),0,0); return size; }
    private LinearLayout card(LinearLayout all) { LinearLayout card=column(); card.setPadding(0,dp(8),0,dp(8)); if(all.getChildCount()>0) all.addView(rule(),line(0)); all.addView(card,above(0)); return card; }
    private TextView label(String value,float size,int color,int weight) { TextView text=new TextView(activity); text.setText(value); text.setTextSize(size); text.setTextColor(color); Md.face(text,weight); text.setIncludeFontPadding(false); text.setGravity(Gravity.CENTER_VERTICAL); return text; }
    private Drawable icon(String name,int size,int color) { Drawable icon=activity.getDrawable(getResources().getIdentifier(name,"drawable",activity.getPackageName())).mutate(); icon.setTint(color); android.graphics.drawable.LayerDrawable sized=new android.graphics.drawable.LayerDrawable(new Drawable[]{icon}); sized.setLayerSize(0,dp(size),dp(size)); return sized; }
    /** The day's high and low, each in its own colour. */
    private static CharSequence range(String words) {
        android.text.SpannableStringBuilder both=new android.text.SpannableStringBuilder(); for(String one:words.split(" · ")) { String figure=one.substring(one.indexOf(' ')+1); if(both.length()>0) both.append(" / "); int from=both.length(); both.append(figure); if(figure.matches("-?\\d+°")) both.setSpan(new android.text.style.ForegroundColorSpan(WeatherWords.heatColor(Double.parseDouble(figure.replace("°","")))),from,both.length(),0); } return both;
    }
    private void mark(TextView text,String name,int color) { text.setCompoundDrawablesWithIntrinsicBounds(icon(name,16,color),null,null,null); text.setCompoundDrawablePadding(dp(4)); }
    private View heading(String icon,String name) { return heading(icon,label(name,Type.TITLE,Md.ON_SURFACE,600)); }
    private View heading(String icon,TextView text) { text.setCompoundDrawablesWithIntrinsicBounds(icon(icon,Md.ICON,Md.PRIMARY),null,null,null); text.setCompoundDrawablePadding(dp(8)); return text; }
}

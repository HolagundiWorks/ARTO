package local.dashboard;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.slider.Slider;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The sun and the wind at the chosen place on any day of the year, chosen with two sliders that stay above the page. */
final class SunWindView extends LinearLayout {
    private static final DateTimeFormatter DAY=DateTimeFormatter.ofPattern("d MMMM",Locale.ENGLISH), MONTH=DateTimeFormatter.ofPattern("MMMM",Locale.ENGLISH), DATE=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH);
    private static final String PLACE="climate-place", DATA="climate"; private static final int YEARS=5;
    private final Activity activity; private final SharedPreferences cache; private LocalDate day=today(); private final Outside outside; private Climate climate; private String known="", asked=""; private boolean failed;
    private final TextView monthName,dayName,facts,wind,winds; private final Slider month,date; private final ScrollView scroll; private final LinearLayout tables; private final SunView sun; private final YearView year; private final Rose rose;

    SunWindView(Activity activity,Outside outside) {
        super(activity); this.activity=activity; this.outside=outside; cache=activity.getSharedPreferences("climate",Activity.MODE_PRIVATE); setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),0);
        monthName=label("",Type.BODY,Md.ON_SURFACE,500); dayName=label("",Type.BODY,Md.ON_SURFACE,500); month=slider(12,at->{ day=day.withDayOfMonth(1).withMonth(at); day=day.withDayOfMonth(Math.min(date()==0?1:date(),day.lengthOfMonth())); show(); }); date=slider(31,at->{ day=day.withDayOfMonth(Math.min(at,day.lengthOfMonth())); show(); });
        month.setContentDescription("Month"); date.setContentDescription("Date"); addView(line(monthName,month),new LayoutParams(-1,dp(Md.TOUCH))); addView(line(dayName,date),new LayoutParams(-1,dp(Md.TOUCH))); addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout body=column(); scroll=new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.setClipToPadding(false); scroll.setPadding(0,0,0,dp(Md.below)); scroll.addView(body); addView(scroll,new LayoutParams(-1,0,1));
        sun=new SunView(); LayoutParams over=new LayoutParams(-1,-2); over.setMargins(0,dp(8),0,0); body.addView(sun,over); facts=label("",Type.BODY,Md.ON_SURFACE,400); facts.setGravity(Gravity.CENTER); facts.setPadding(0,dp(8),0,dp(12)); body.addView(facts,new LayoutParams(-1,-2));
        body.addView(rule(),new LayoutParams(-1,dp(1))); LinearLayout edit=Popup.item(activity,"tool_model","Edit the model","Storeys and shape, and the buildings and trees around it",()->ModelPage.show(activity,day,sun.minute,sun::remodel)); android.widget.ImageView next=new android.widget.ImageView(activity); next.setImageDrawable(Popup.drawable(activity,"ic_next",Md.ICON,Md.ON_SURFACE_VARIANT)); edit.addView(next,new LayoutParams(dp(Md.ICON),dp(Md.ICON))); body.addView(edit,new LayoutParams(-1,-2));
        body.addView(rule(),new LayoutParams(-1,dp(1))); body.addView(Popup.section(activity,"Sun paths of the year")); year=new YearView(); body.addView(year,new LayoutParams(-1,-2));
        LinearLayout key=new LinearLayout(activity); key.setPadding(0,0,0,dp(12)); int[] tells={12,2,3,4,5,6}; String[] names={"Dec","Feb, Oct","Mar, Sep","Apr, Aug","May, Jul","Jun"}; for(int i=0;i<6;i++) { TextView one=label(names[i],Type.CAPTION,season(tells[i]),400); one.setGravity(Gravity.CENTER); key.addView(one,new LayoutParams(0,-2,names[i].length()>3?1.5f:1)); } key.setContentDescription("Colours of the months, from blue in December to red in June"); body.addView(key);
        body.addView(rule(),new LayoutParams(-1,dp(1))); body.addView(Popup.section(activity,"Wind around this day")); wind=label("",Type.BODY,Md.ON_SURFACE,400); wind.setLineSpacing(dp(2),1); body.addView(wind); rose=new Rose(); body.addView(rose,new LayoutParams(-1,dp(232))); winds=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); winds.setLineSpacing(dp(2),1); winds.setPadding(0,0,0,dp(12)); body.addView(winds);
        tables=column(); body.addView(tables,new LayoutParams(-1,-2)); read(); show(); tables();
    }
    private static LocalDate today() { return LocalDate.now(PersonalData.HOSPET); }
    private int date() { return Math.round(date.getValue()); }
    private static String place() { return String.format(Locale.US,"%.4f,%.4f,%d",Place.latitude,Place.longitude,today().getYear()); }

    void remodel() { sun.remodel(); }
    /** Called when it comes on show, and after another city was chosen. */
    void open() { sun.moved(); if(!known.equals(place())) { climate=null; read(); } show(); tables(); if(climate==null) fetch(); }

    private void show() {
        int days=day.lengthOfMonth(); month.setValue(day.getMonthValue()); if(date.getValue()>days) date.setValue(days); date.setValueTo(days); date.setValue(day.getDayOfMonth()); monthName.setText(day.format(MONTH)); dayName.setText("Date "+day.getDayOfMonth());
        int[] solar=Almanac.sun(day); SkyProjection.Horizontal high=null; int noon=(solar[0]+solar[1])/2; high=at(day,noon); double up=Math.toDegrees(Math.asin(high.up)); int light=solar[1]-solar[0];
        facts.setText(paint(paint(paint("Sunrise "+Almanac.clock(solar[0])+"   Sunset "+Almanac.clock(solar[1])+"\nHighest "+Math.round(up)+"° in the "+(high.north<0?"south":"north")+", "+Almanac.clock(noon)+"\nDaylight "+light/60+" h "+light%60+" min",Almanac.clock(solar[0]),Md.WARNING),Almanac.clock(solar[1]),Md.CAUTION),Math.round(up)+"°",season(day.getMonthValue()))); facts.setLineSpacing(dp(4),1);
        Climate.Usual usual=climate==null?null:climate.around(day.getMonthValue(),day.getDayOfMonth()); boolean blows=usual!=null && usual.days>0 && !Double.isNaN(usual.from);
        String fast=blows?Math.round(usual.wind)+" km/h in":"",warm=blows?Math.round(usual.high)+"°C and":"",cool=blows?Math.round(usual.low)+"°C.":"";
        wind.setText(paint(paint(paint((outside.wind().equals("--")?"":"Now "+(outside.wind().equals("Calm")?"calm":"from "+outside.wind())+".\n")+(blows?"Mostly from the "+name(usual.most())+", up to "+Math.round(usual.wind)+" km/h in a day.\nDays reach "+Math.round(usual.high)+"°C and nights fall to "+Math.round(usual.low)+"°C.":climate==null?failed?"The past weather could not be fetched. Tap to try again.":"Fetching the weather of the last "+YEARS+" years…":"The wind of this time is not known."),fast,blows?WeatherWords.forceColor(usual.wind):0),warm,blows?WeatherWords.heatColor(usual.high):0),cool,blows?WeatherWords.heatColor(usual.low):0)); wind.setOnClickListener(climate==null && failed?v->fetch():null); wind.setClickable(climate==null && failed);
        winds.setText(blows?"On how many days the wind came from each side, from "+day.minusDays(Climate.AROUND).format(DAY)+" to "+day.plusDays(Climate.AROUND).format(DAY)+" in "+span()+".":""); rose.setVisibility(blows?VISIBLE:GONE); rose.show(blows?usual:null); sun.show(day,solar,blows?usual:null); year.show(day);
    }
    /** These words of a text in this colour. */
    private static CharSequence paint(CharSequence all,String words,int color) { int at=words.isEmpty()?-1:all.toString().lastIndexOf(words); if(at<0) return all; android.text.SpannableStringBuilder made=new android.text.SpannableStringBuilder(all); made.setSpan(new android.text.style.ForegroundColorSpan(color),at,at+words.length(),0); return made; }
    private static CharSequence heat(double degrees,int color) { String words=Math.round(degrees)+"°"; return paint(words,words,color); }
    /** By how high the sun is in that month: red in June, orange, yellow and green on the way, and blue in December. */
    private static int season(int month) { int away=Math.min(Math.abs(month-6),12-Math.abs(month-6)); return away==0?Md.ERROR:away==1?Md.CAUTION:away==2?Md.WARNING:away==3?Md.SUCCESS:away==4?Md.TERTIARY:Md.PRIMARY; }
    private static String name(int side) { return new String[]{"north","north-east","east","south-east","south","south-west","west","north-west"}[side]; }
    private static String span() { int last=today().getYear()-1; return (last-YEARS+1)+" to "+last; }
    private static SkyProjection.Horizontal at(LocalDate day,int minute) { return new SkyProjection.SkyTime(day.atStartOfDay(PersonalData.HOSPET).plusMinutes(minute).toInstant()).sun(); }

    private void tables() {
        tables.removeAllViews(); if(climate==null) return;
        table("Hottest days",climate.hottest(5),true); table("Coldest days",climate.coldest(5),false); TextView from=label("Of "+Place.name+" in "+span()+". Tap a day to see its sun and wind. Weather: Open-Meteo.com, ERA5.",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); from.setPadding(0,dp(8),0,dp(12)); from.setLineSpacing(dp(2),1); tables.addView(from);
    }
    /** The figure that the table is about stands in the red of an alert, or in blue. */
    private void table(String name,List<Climate.Day> days,boolean hot) {
        tables.addView(rule(),new LayoutParams(-1,dp(1))); Table table=new Table(activity,new float[]{2.2f,1.1f,1.1f,2},"lrrr").title(paint(name,name,hot?Md.ERROR:Md.PRIMARY),"").head("Date","High","Low","Wind, km/h");
        for(Climate.Day one:days) table.row(Md.ON_SURFACE,()->{ day=LocalDate.of(day.getYear(),one.date.getMonthValue(),Math.min(one.date.getDayOfMonth(),LocalDate.of(day.getYear(),one.date.getMonthValue(),1).lengthOfMonth())); show(); scroll.smoothScrollTo(0,0); },one.date.format(DATE),heat(one.high,hot?Md.ERROR:Md.ON_SURFACE),heat(one.low,hot?Md.ON_SURFACE:Md.PRIMARY),Double.isNaN(one.wind)?"--":paint((Double.isNaN(one.from)?"":WeatherWords.direction(one.from)+" ")+Math.round(one.wind),""+Math.round(one.wind),WeatherWords.forceColor(one.wind)));
        tables.addView(table,new LayoutParams(-1,-2));
    }

    // The weather of the past, fetched once for a place and year

    private void read() { known=place(); try { climate=known.equals(cache.getString(PLACE,""))?climate(new JSONObject(cache.getString(DATA,""))):null; } catch(JSONException | RuntimeException damaged) { climate=null; } }
    private static Climate climate(JSONObject all) throws JSONException {
        JSONObject daily=all.getJSONObject("daily"); JSONArray dates=daily.getJSONArray("time"),high=daily.getJSONArray("temperature_2m_max"),low=daily.getJSONArray("temperature_2m_min"),wind=daily.getJSONArray("wind_speed_10m_max"),from=daily.getJSONArray("wind_direction_10m_dominant"); List<Climate.Day> days=new ArrayList<>();
        for(int i=0;i<dates.length();i++) if(!high.isNull(i) && !low.isNull(i)) days.add(new Climate.Day(LocalDate.parse(dates.getString(i)),high.getDouble(i),low.getDouble(i),wind.isNull(i)?Double.NaN:wind.getDouble(i),from.isNull(i)?Double.NaN:from.getDouble(i)));
        if(days.size()<300) throw new JSONException("Too few days"); return new Climate(days);
    }
    private void fetch() {
        String place=place(); if(asked.equals(place)) return; asked=place; failed=false; show(); int last=today().getYear()-1; String[] at=place.split(",");
        String address="https://archive-api.open-meteo.com/v1/archive?latitude="+at[0]+"&longitude="+at[1]+"&start_date="+(last-YEARS+1)+"-01-01&end_date="+last+"-12-31&daily=temperature_2m_max,temperature_2m_min,wind_speed_10m_max,wind_direction_10m_dominant&timezone=Asia%2FKolkata";
        new Thread(()->{
            String text=null; Climate made=null; try { text=Outside.fetch(address); made=climate(new JSONObject(text)); } catch(Exception offline) { android.util.Log.w(App.NAME,"Could not fetch the past weather",offline); }
            String kept=text; Climate now=made; post(()->{ asked=""; if(!place.equals(place())) { fetch(); return; } failed=now==null; if(now!=null) { climate=now; known=place; cache.edit().putString(PLACE,place).putString(DATA,kept).apply(); } show(); tables(); });
        },"arto-climate").start();
    }

    // Pictures

    /** The sun's path over a house on that day, with its shadow and the usual wind. Drag along it for another time. */
    private final class SunView extends FrameLayout {
        /** The part of ARLU's screen that the picture is drawn in. */
        private static final float LEFT=-24, TOP=438, WIDE=593, HIGH=244;
        private SunPathDiagram diagram=new SunPathDiagram(Md.font(400)); private final View still,moving; private final TextView told; private int minute=600; private Climate.Usual usual; private float downX,downY; private boolean dragging; private final Runnable frame=this::frame;
        SunView() {
            super(SunWindView.this.activity); ZonedDateTime now=ZonedDateTime.now(PersonalData.HOSPET); minute=now.getHour()*60+now.getMinute(); int[] solar=Almanac.sun(day); if(minute<=solar[0] || minute>=solar[1]) minute=600; diagram.prepare(day,solar[0],solar[1]); diagram.model(ModelPage.read(SunWindView.this.activity));
            still=new View(getContext()) { @Override protected void onDraw(Canvas c) { fit(c); diagram.drawScene(c,minute); c.restore(); } }; still.setLayerType(LAYER_TYPE_HARDWARE,null);
            moving=new View(getContext()) { @Override protected void onDraw(Canvas c) { fit(c); diagram.drawMoving(c,minute,usual==null?Double.NaN:usual.from,usual==null?Double.NaN:usual.wind,usual==null?Double.NaN:usual.high,SystemClock.elapsedRealtime()); c.restore(); frame(); } };
            addView(still); addView(moving); told=label("",Type.CAPTION,Md.ON_SURFACE_VARIANT,500); addView(told,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT)); setContentDescription("Path of the sun over a house on the chosen day, with its shadow and the usual wind");
        }
        private void fit(Canvas c) { float s=getWidth()/WIDE; c.save(); c.scale(s,s); c.translate(-LEFT,-TOP); }
        private void frame() { removeCallbacks(frame); if(!isShown() || usual==null) return; if(getGlobalVisibleRect(new Rect())) moving.postInvalidateDelayed(60); else postDelayed(frame,500); }
        void moved() { diagram=new SunPathDiagram(Md.font(400)); diagram.model(ModelPage.read(SunWindView.this.activity)); }
        void remodel() { diagram.model(ModelPage.read(SunWindView.this.activity)); redraw(); }
        void show(LocalDate day,int[] solar,Climate.Usual usual) { this.usual=usual; diagram.prepare(day,solar[0],solar[1]); minute=Math.max(solar[0],Math.min(solar[1],minute)); redraw(); }
        private void redraw() { still.invalidate(); moving.invalidate(); told.setText(Almanac.clock(minute)+"\n"+diagram.readout(minute)); }
        @Override protected void onMeasure(int width,int height) { int wide=MeasureSpec.getSize(width); super.onMeasure(MeasureSpec.makeMeasureSpec(wide,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.round(wide*HIGH/WIDE),MeasureSpec.EXACTLY)); }
        @Override public boolean onTouchEvent(MotionEvent event) {
            float x=event.getX(),y=event.getY();
            switch(event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: downX=x; downY=y; dragging=false; return true;
                case MotionEvent.ACTION_MOVE: if(!dragging && Math.abs(x-downX)>ViewConfiguration.get(getContext()).getScaledTouchSlop() && Math.abs(x-downX)>Math.abs(y-downY)) { dragging=true; getParent().requestDisallowInterceptTouchEvent(true); } break;
                case MotionEvent.ACTION_UP: if(!dragging) { dragging=true; performClick(); } break;
                default: return true;
            }
            if(dragging) { float s=getWidth()/WIDE; minute=diagram.nearestMinute(x/s+LEFT,y/s+TOP); redraw(); } return true;
        }
        @Override public boolean performClick() { return super.performClick(); }
    }

    /** The sky from below, north at the top: a line for the 21st of each month, dotted ones for the hours, and the chosen day in bold. The edge is the horizon and the middle is overhead. */
    private final class YearView extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG); private final Path[] months=new Path[12]; private final Path hours=new Path(),chosen=new Path(); private String of="",whole=""; private LocalDate day; private float cx,cy,r;
        YearView() { super(SunWindView.this.activity); }
        void show(LocalDate day) { this.day=day; of=""; setContentDescription("Sun paths of the whole year at "+Place.name+", with "+day.format(DAY)+" in bold"); invalidate(); }
        @Override protected void onMeasure(int width,int height) { int wide=MeasureSpec.getSize(width); setMeasuredDimension(wide,Math.min(wide,dp(340))); }
        private float[] spot(SkyProjection.Horizontal sun) { double low=1-Math.toDegrees(Math.asin(Math.max(0,sun.up)))/90,flat=Math.hypot(sun.east,sun.north); return flat<1e-9?new float[]{cx,cy}:new float[]{cx+(float)(sun.east/flat*low*r),cy-(float)(sun.north/flat*low*r)}; }
        private void trace(Path path,LocalDate day) { int[] solar=Almanac.sun(day); for(int at=solar[0];;at=Math.min(solar[1],at+10)) { float[] p=spot(SunWindView.at(day,at)); if(at==solar[0]) path.moveTo(p[0],p[1]); else path.lineTo(p[0],p[1]); if(at>=solar[1]) break; } }
        private void prepare() {
            String now=day+place()+getWidth(); if(now.equals(of)) return; of=now; cx=getWidth()/2f; cy=getHeight()/2f; r=Math.min(cx,cy)-dp(24); chosen.reset(); trace(chosen,day); int year=day.getYear(); String all=year+place()+getWidth(); if(all.equals(whole)) return; whole=all; hours.reset(); for(int i=1;i<=12;i++) trace(months[i-1]=new Path(),LocalDate.of(year,i,21));
            for(int hour=6;hour<=18;hour++) { boolean on=false; for(LocalDate one=LocalDate.of(year,1,1);one.getYear()==year;one=one.plusDays(8)) { SkyProjection.Horizontal sun=SunWindView.at(one,hour*60); if(sun.up<0) { on=false; continue; } float[] p=spot(sun); if(on) hours.lineTo(p[0],p[1]); else hours.moveTo(p[0],p[1]); on=true; } }
        }
        @Override protected void onDraw(Canvas c) {
            prepare(); paint.setTypeface(Md.font(500)); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(1)); paint.setColor(Md.OUTLINE_VARIANT); for(int i=1;i<=3;i++) c.drawCircle(cx,cy,r*i/3,paint); c.drawLine(cx-r,cy,cx+r,cy,paint); c.drawLine(cx,cy-r,cx,cy+r,paint);
            for(int i=1;i<=12;i++) { paint.setColor(season(i)); c.drawPath(months[i-1],paint); } paint.setColor(Md.OUTLINE); paint.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(2),dp(3)},0)); c.drawPath(hours,paint); paint.setPathEffect(null);
            paint.setColor(Md.ON_SURFACE); paint.setStrokeWidth(dp(2.5f)); c.drawPath(chosen,paint); paint.setStyle(Paint.Style.FILL); paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(sp(Type.CAPTION)); float low=paint.getTextSize()*.36f; int[] solar=Almanac.sun(day);
            // The hours are told along the chosen path.
            for(int hour=6;hour<=18;hour+=3) if(hour*60>solar[0] && hour*60<solar[1]) { float[] p=spot(SunWindView.at(day,hour*60)); paint.setColor(Md.WARNING); c.drawCircle(p[0],p[1],dp(4),paint); paint.setColor(Md.ON_SURFACE); boolean under=SunWindView.at(day,hour*60).north<0; c.drawText(hour==12?"12":hour<12?hour+" am":hour-12+" pm",p[0],p[1]+(under?dp(8)+2*low:-dp(8)),paint); }
            paint.setColor(Md.ON_SURFACE_VARIANT); float out=r+dp(12); c.drawText("N",cx,cy-out+low,paint); c.drawText("S",cx,cy+out+low,paint); c.drawText("E",cx+out,cy+low,paint); c.drawText("W",cx-out,cy+low,paint);
        }
    }

    /** From which sides the wind came, and on how many of the days. */
    private final class Rose extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG); private Climate.Usual usual;
        Rose() { super(SunWindView.this.activity); }
        void show(Climate.Usual usual) { this.usual=usual; if(usual!=null) { StringBuilder says=new StringBuilder("Wind rose"); for(int i=0;i<8;i++) if(usual.winds[i]>0) says.append(", ").append(name(i)).append(' ').append(usual.winds[i]).append(" days"); setContentDescription(says); } invalidate(); }
        @Override protected void onDraw(Canvas c) {
            if(usual==null) return; float cx=getWidth()/2f,cy=getHeight()/2f,r=getHeight()/2f-dp(28); int most=1; for(int one:usual.winds) most=Math.max(most,one);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(1)); paint.setColor(Md.OUTLINE_VARIANT); for(int i=1;i<4;i++) c.drawCircle(cx,cy,r*i/3,paint); for(int i=0;i<8;i++) { double a=Math.toRadians(i*45-90); c.drawLine(cx,cy,cx+r*(float)Math.cos(a),cy+r*(float)Math.sin(a),paint); }
            paint.setTypeface(Md.font(500)); paint.setTextSize(sp(Type.CAPTION)); paint.setTextAlign(Paint.Align.CENTER); float low=paint.getTextSize()*.36f,out=r+dp(14); paint.setStyle(Paint.Style.FILL); String[] sides={"N","NE","E","SE","S","SW","W","NW"};
            for(int i=0;i<8;i++) { if(usual.winds[i]>0) { float l=r*usual.winds[i]/most; paint.setColor(i==usual.most()?WeatherWords.forceColor(usual.wind):Md.OUTLINE); c.drawArc(cx-l,cy-l,cx+l,cy+l,i*45-110,40,true,paint); } double a=Math.toRadians(i*45-90); paint.setColor(Md.ON_SURFACE_VARIANT); c.drawText(sides[i],cx+out*(float)Math.cos(a),cy+out*(float)Math.sin(a)+low,paint); }
        }
    }

    private Slider slider(int most,java.util.function.IntConsumer take) { Slider made=new Slider(activity); made.setValueFrom(1); made.setValueTo(most); made.setStepSize(1); made.setValue(1); made.setTickVisible(false); made.setLabelBehavior(com.google.android.material.slider.LabelFormatter.LABEL_GONE); Md.style(made); made.addOnChangeListener((which,value,user)->{ if(user) take.accept(Math.round(value)); }); return made; }
    private LinearLayout line(TextView name,Slider slider) { LinearLayout line=new LinearLayout(activity); line.setGravity(Gravity.CENTER_VERTICAL); line.addView(name,new LayoutParams(dp(88),-2)); LayoutParams rest=new LayoutParams(0,dp(Md.TOUCH),1); rest.setMargins(0,0,-dp(8),0); line.addView(slider,rest); return line; }
    private TextView label(String words,float size,int color,int weight) { TextView text=new TextView(activity); text.setText(words); text.setTextSize(size); text.setTextColor(color); Md.face(text,weight); return text; }
    private View rule() { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); return view; }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    private float sp(float size) { return size*getResources().getDisplayMetrics().scaledDensity; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

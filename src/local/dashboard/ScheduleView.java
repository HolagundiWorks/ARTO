package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Meetings and site visits: the month, the day chosen in it, and what comes next. */
final class ScheduleView extends LinearLayout {
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("h:mm a",Locale.ENGLISH), MONTH=DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH), DAY=DateTimeFormatter.ofPattern("EEE, d MMM",Locale.ENGLISH), WHOLE=DateTimeFormatter.ofPattern("EEE, dd MMM yyyy",Locale.ENGLISH);
    private final Activity activity; private final PersonalData data; final CalendarSync google; private final Runnable permit; private YearMonth month; private LocalDate chosen; private ScrollView scroll;

    /** @param permit asks for the phone's calendar and then calls `permitted` */
    ScheduleView(Activity activity,Runnable permit) {
        super(activity); this.activity=activity; this.permit=permit; data=new PersonalData(activity); google=new CalendarSync(activity,data); chosen=today(); month=YearMonth.from(chosen);
        setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),0); draw();
    }
    private static LocalDate today() { return LocalDate.now(PersonalData.HOSPET); }
    private static ZonedDateTime when(long time) { return Instant.ofEpochMilli(time).atZone(PersonalData.HOSPET); }

    /** Shows what is stored now, after bringing in what changed in Google. */
    void reload() { google.sync(); draw(); }
    void toToday() { chosen=today(); month=YearMonth.from(chosen); reload(); }

    /** Opens the minutes of a meeting, or begins them. */
    java.util.function.Consumer<PersonalData.Entry> minutes=one->{ }; private final ReportStore reports=new ReportStore(getContext());
    private void draw() {
        int at=scroll==null?0:scroll.getScrollY(); removeAllViews(); LinearLayout body=column(); List<PersonalData.Entry> own=data.appointments(); List<CalendarSync.Event> others=google.others(month.atDay(1),month.atEndOfMonth());
        LinearLayout head=row(); TextView name=text(MONTH.format(month),Type.TITLE,Md.ON_SURFACE,600); Md.heading(name); head.addView(name,new LayoutParams(0,-2,1));
        if(!chosen.equals(today()) || !month.equals(YearMonth.from(today()))) { View back=Popup.button(activity,"Today",Popup.PLAIN,this::toToday); head.addView(back,new LayoutParams(-2,dp(Md.TOUCH))); }
        View before=Popup.icon(activity,"ic_next","Month before",()->turn(-1)); before.setRotation(180); head.addView(before,new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH))); LayoutParams last=new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); last.setMargins(0,0,-dp(Md.EDGE),0); head.addView(Popup.icon(activity,"ic_next","Month after",()->turn(1)),last); body.addView(head);
        body.addView(grid(own,others)); body.addView(rule(),new LayoutParams(-1,dp(1)));

        head(body,chosen.equals(today())?"Today, "+DAY.format(chosen):WHOLE.format(chosen)); List<Object> list=new ArrayList<>();
        for(PersonalData.Entry one:own) if(when(one.time).toLocalDate().equals(chosen)) list.add(one); for(CalendarSync.Event one:others) if(when(one.time).toLocalDate().equals(chosen)) list.add(one);
        list.sort(java.util.Comparator.comparingLong(one->one instanceof PersonalData.Entry?((PersonalData.Entry)one).time:((CalendarSync.Event)one).time));
        for(Object one:list) if(one instanceof PersonalData.Entry) entry(body,(PersonalData.Entry)one,false); else other(body,(CalendarSync.Event)one);

        int count=0; long now=System.currentTimeMillis(); for(PersonalData.Entry one:own) if(one.time>=now && !when(one.time).toLocalDate().equals(chosen) && count++<20) { if(count==1) head(body,"Coming up"); entry(body,one,true); }
        head(body,"Google Calendar"); LinearLayout line=Popup.item(activity,"carbon_calendar",google.connected()?google.about():"Sync with Google Calendar","",this::connect); body.addView(line,new LayoutParams(-1,-2));
        scroll=new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.setClipToPadding(false); scroll.setPadding(0,0,0,dp(Md.below+Popup.UNDER)); scroll.addView(body);
        addView(Popup.floating(activity,scroll,Popup.fab(activity,"ic_add","New meeting or site visit",()->edit(null,"")),0),new LayoutParams(-1,0,1)); ScrollView shown=scroll; if(at>0) shown.post(()->shown.scrollTo(0,at));
    }
    private void turn(int months) { month=month.plusMonths(months); chosen=month.equals(YearMonth.from(today()))?today():month.atDay(1); draw(); }

    private View grid(List<PersonalData.Entry> own,List<CalendarSync.Event> others) {
        int[] busy=new int[32]; for(PersonalData.Entry one:own) { LocalDate day=when(one.time).toLocalDate(); if(YearMonth.from(day).equals(month)) busy[day.getDayOfMonth()]++; } for(CalendarSync.Event one:others) { LocalDate day=when(one.time).toLocalDate(); if(YearMonth.from(day).equals(month)) busy[day.getDayOfMonth()]++; }
        LinearLayout grid=column(),names=row(); for(String one:new String[]{"Mo","Tu","We","Th","Fr","Sa","Su"}) { TextView name=text(one,Type.CAPTION,Md.ON_SURFACE_VARIANT,400); name.setGravity(Gravity.CENTER); names.addView(name,new LayoutParams(0,dp(24),1)); } grid.addView(names);
        int blank=month.atDay(1).getDayOfWeek().getValue()-1,weeks=(blank+month.lengthOfMonth()+6)/7;
        for(int week=0;week<weeks;week++) {
            LinearLayout line=row();
            for(int i=0;i<7;i++) {
                int number=week*7+i-blank+1; FrameLayout cell=new FrameLayout(activity); line.addView(cell,new LayoutParams(0,dp(Md.TOUCH),1)); if(number<1 || number>month.lengthOfMonth()) continue;
                LocalDate day=month.atDay(number); boolean on=day.equals(chosen),now=day.equals(today()); TextView figure=text(""+number,Type.BODY,on?Md.onAction:now?Md.PRIMARY:Md.ON_SURFACE,on || now?600:400); figure.setGravity(Gravity.CENTER); figure.setLineSpacing(0,1); figure.setIncludeFontPadding(false);
                if(on) figure.setBackground(Md.shape(activity,Md.action,14)); FrameLayout.LayoutParams size=new FrameLayout.LayoutParams(dp(28),dp(28),Gravity.CENTER_HORIZONTAL|Gravity.TOP); cell.addView(figure,size);
                if(busy[number]>0) { View dot=new View(activity); dot.setBackground(Md.shape(activity,Md.PRIMARY,2)); FrameLayout.LayoutParams low=new FrameLayout.LayoutParams(dp(4),dp(4),Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM); low.bottomMargin=dp(2); cell.addView(dot,low); }
                cell.setContentDescription(WHOLE.format(day)+(busy[number]==0?"":", "+busy[number]+(busy[number]==1?" entry":" entries"))); cell.setSelected(on); cell.setOnClickListener(v->{ chosen=day; draw(); });
            }
            grid.addView(line);
        }
        grid.setPadding(0,0,0,dp(8)); return grid;
    }

    private void entry(LinearLayout body,PersonalData.Entry one,boolean dated) { ZonedDateTime at=when(one.time); LinearLayout line=Popup.item(activity,"",one.text,(dated?DAY.format(at)+" · ":"")+TIME.format(at),()->edit(one,one.text)); boolean written=reports.minutes(one.id)!=null; com.google.android.material.button.MaterialButton note=Popup.icon(activity,"ic_note",(written?"Open the minutes of ":"Write minutes of ")+one.text,()->minutes.accept(one)); if(written) note.setIconTint(android.content.res.ColorStateList.valueOf(Md.PRIMARY)); LayoutParams end=new LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); end.setMargins(0,0,-dp(Md.EDGE),0); line.addView(note,end); body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1))); }
    /** Of the calendar itself: it opens there. */
    private void other(LinearLayout body,CalendarSync.Event one) {
        body.addView(Popup.item(activity,"",one.title,(one.allDay?"All day":TIME.format(when(one.time)))+" · Google Calendar",()->{ try { activity.startActivity(new Intent(Intent.ACTION_VIEW,CalendarSync.place(one))); } catch(ActivityNotFoundException none) { Md.toast(this,"This phone has no calendar app"); } }),new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
    }

    /** Opens the page for a new one with these words already in it; nothing is stored until Save. */
    void begin(String words) { edit(null,words); }
    private void edit(PersonalData.Entry one,String words) {
        ZonedDateTime[] at={one!=null?when(one.time):chosen.equals(today()) || chosen.isBefore(today())?ZonedDateTime.now(PersonalData.HOSPET).plusHours(1).withMinute(0).withSecond(0).withNano(0):chosen.atTime(10,0).atZone(PersonalData.HOSPET)}; LinearLayout controls=row();
        TextView date=Popup.button(activity,WHOLE.format(at[0]),Popup.TONAL,()->{ }),time=Popup.button(activity,TIME.format(at[0]),Popup.TONAL,()->{ });
        date.setOnClickListener(v->DateTimePopup.date(activity,at[0].toLocalDate(),picked->{ at[0]=ZonedDateTime.of(picked,at[0].toLocalTime(),PersonalData.HOSPET); date.setText(WHOLE.format(at[0])); }));
        time.setOnClickListener(v->DateTimePopup.time(activity,at[0].toLocalTime(),picked->{ at[0]=at[0].with(picked).withSecond(0).withNano(0); time.setText(TIME.format(at[0])); }));
        controls.addView(date,new LayoutParams(0,-1,1)); LayoutParams second=new LayoutParams(0,-1,1); second.setMargins(dp(8),0,0,0); controls.addView(time,second);
        TasksView.entry(activity,one==null?"New meeting or visit":"Edit meeting or visit",words,"Site or meeting","Enter a title",controls,typed->{ data.appointment(one==null?null:one.id,typed,at[0].toInstant().toEpochMilli()); chosen=at[0].toLocalDate(); month=YearMonth.from(chosen); return true; },one==null?null:()->data.removeAppointment(one.id),this::reload);
    }

    // Google Calendar

    private void connect() {
        if(!google.allowed()) { Popup.show(activity,"Sync with Google Calendar",Popup.text(activity,"ARTO needs to use the phone's calendar for this. Choose Allow on the next screen, and then the calendar.\n\nThe phone itself carries it to Google, so sign in to your Google account on this phone first. ARTO sends nothing.",Type.BODY,Md.ON_SURFACE),560,Popup.close("Cancel"),Popup.run("Continue",Popup.FILLED,permit)); return; }
        if(google.connected()) { Popup.show(activity,"Google Calendar",Popup.text(activity,google.about()+"\n\nWhat you add, change or delete here goes to that calendar, and your changes there come here. One deleted there stays in ARTO.",Type.BODY,Md.ON_SURFACE),560,Popup.run("Disconnect",Popup.DANGER,()->{ google.disconnect(); draw(); }),Popup.run("Sync now",Popup.FILLED,()->{ boolean done=google.sync(); draw(); Md.toast(this,done?"Synced":"The calendar could not be reached"); })); return; }
        permitted();
    }
    void permitted() {
        if(!google.allowed()) { Md.toast(this,"ARTO cannot use the calendar without permission. Allow it in the phone's settings."); return; }
        if(google.connected()) { reload(); return; }
        List<CalendarSync.Calendar> all=google.calendars(); if(all.isEmpty()) { Popup.show(activity,"No Google calendar on this phone",Popup.text(activity,"Add your Google account in the phone's settings and turn on its calendar sync. Then connect it here.",Type.BODY,Md.ON_SURFACE),560,Popup.close("Close")); return; }
        LinearLayout list=column(); Dialog[] page={null}; for(CalendarSync.Calendar one:all) { list.addView(Popup.item(activity,"",one.name,one.account,()->{ page[0].dismiss(); google.connect(one); reload(); Md.toast(this,"Google Calendar connected"); }),new LayoutParams(-1,-2)); list.addView(rule(),new LayoutParams(-1,dp(1))); }
        ScrollView whole=new ScrollView(activity); whole.addView(list); page[0]=Popup.page(activity,"Which calendar?",whole,Popup.close("Cancel"));
    }

    private void head(LinearLayout body,String name) { body.addView(Popup.section(activity,name)); body.addView(rule(),new LayoutParams(-1,dp(1))); }
    private TextView text(String words,float size,int color,int weight) { TextView text=Popup.text(activity,words,size,color); Md.face(text,weight); return text; }
    private View rule() { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); return view; }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

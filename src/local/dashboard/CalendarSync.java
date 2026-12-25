package local.dashboard;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Keeps the schedule and one Google Calendar the same, through the calendars that the phone itself holds: Android carries
 * them to Google and back. Nothing is sent from here. What was in the calendar before is shown and never changed.
 */
final class CalendarSync {
    static final String[] ASK={Manifest.permission.READ_CALENDAR,Manifest.permission.WRITE_CALENDAR};
    private static final long HOUR=3600000L;
    /** Not in the backup: the numbers of calendars and events are this phone's own. */
    private static final String STORE="google-calendar", CALENDAR="calendar", ACCOUNT="account", TITLE="title", LINK="event-";

    static final class Calendar { final long id; final String name,account; Calendar(long id,String name,String account) { this.id=id; this.name=name; this.account=account; } }
    /** An event of the calendar that did not come from ARTO. */
    static final class Event { final long id,time; final String title; final boolean allDay; Event(long id,long time,String title,boolean allDay) { this.id=id; this.time=time; this.title=title; this.allDay=allDay; } }
    enum Do { NOTHING, PUSH, PULL }

    private final Context context; private final SharedPreferences data; private final PersonalData plan;
    CalendarSync(Context context,PersonalData plan) { this.context=context; this.plan=plan; data=Vault.open(context,STORE); }

    boolean allowed() { for(String one:ASK) if(context.checkSelfPermission(one)!=PackageManager.PERMISSION_GRANTED) return false; return true; }
    boolean connected() { return data.contains(CALENDAR); }
    String about() { return !connected()?"Not connected":!allowed()?"ARTO may not use the calendar. Tap to allow it":data.getString(TITLE,"")+", "+data.getString(ACCOUNT,""); }

    /** The Google calendars on this phone that can be written to. */
    List<Calendar> calendars() {
        List<Calendar> all=new ArrayList<>(); String[] want={CalendarContract.Calendars._ID,CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,CalendarContract.Calendars.ACCOUNT_NAME};
        try(Cursor row=context.getContentResolver().query(CalendarContract.Calendars.CONTENT_URI,want,CalendarContract.Calendars.ACCOUNT_TYPE+"='com.google' AND "+CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL+">="+CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR,null,CalendarContract.Calendars.IS_PRIMARY+" DESC")) {
            while(row!=null && row.moveToNext()) all.add(new Calendar(row.getLong(0),""+row.getString(1),""+row.getString(2)));
        } catch(RuntimeException error) { Log.w(App.NAME,"Could not read the calendars",error); }
        return all;
    }
    void connect(Calendar one) { data.edit().clear().putLong(CALENDAR,one.id).putString(TITLE,one.name).putString(ACCOUNT,one.account).apply(); }
    /** Both sides keep what they have. */
    void disconnect() { data.edit().clear().apply(); plan.forgetRemoved(); }

    /** Which way a change goes, from what both sides had when they last agreed. ARTO's own change comes first. */
    static Do way(String text,long time,String lastText,long lastTime,String theirText,long theirTime) {
        if(!text.equals(lastText) || time!=lastTime) return text.equals(theirText) && time==theirTime?Do.NOTHING:Do.PUSH;
        return !theirText.equals(lastText) || theirTime!=lastTime?Do.PULL:Do.NOTHING;
    }

    /** Brings both to the same. False if it could not. */
    boolean sync() {
        if(!connected() || !allowed()) return false;
        try {
            long calendar=data.getLong(CALENDAR,-1); if(!there(calendar)) { Log.w(App.NAME,"The calendar is no longer on this phone"); return false; }
            ContentResolver files=context.getContentResolver(); SharedPreferences.Editor edit=data.edit(); long now=System.currentTimeMillis();
            for(String id:plan.removed()) { JSONObject link=link(id); if(link!=null && link.getLong("event")>=0) files.delete(at(link.getLong("event")),null,null); edit.remove(LINK+id); } plan.forgetRemoved();
            for(PersonalData.Entry one:plan.appointments()) {
                JSONObject link=link(one.id);
                // What was over before it was connected is not brought to Google.
                if(link==null) { if(one.time<now) continue; Uri made=files.insert(CalendarContract.Events.CONTENT_URI,event(one,calendar,HOUR)); if(made!=null) edit.putString(LINK+one.id,link(ContentUris.parseId(made),one.text,one.time)); continue; }
                long event=link.getLong("event"); if(event<0) continue;
                try(Cursor row=files.query(at(event),new String[]{CalendarContract.Events.TITLE,CalendarContract.Events.DTSTART,CalendarContract.Events.DTEND,CalendarContract.Events.DELETED},null,null,null)) {
                    // Deleted in Google: it stays in ARTO's schedule, by itself.
                    if(row==null || !row.moveToFirst() || row.getInt(3)!=0) { edit.putString(LINK+one.id,link(-1,one.text,one.time)); continue; }
                    String title=row.isNull(0)?"":row.getString(0); long start=row.getLong(1),length=row.isNull(2)?HOUR:Math.max(0,row.getLong(2)-start);
                    switch(way(one.text,one.time,link.getString("text"),link.getLong("time"),title,start)) {
                        case PUSH: files.update(at(event),event(one,0,length),null,null); edit.putString(LINK+one.id,link(event,one.text,one.time)); break;
                        case PULL: if(!title.trim().isEmpty()) { plan.appointment(one.id,title,start); edit.putString(LINK+one.id,link(event,title,start)); } break;
                        default: if(!one.text.equals(link.getString("text")) || one.time!=link.getLong("time")) edit.putString(LINK+one.id,link(event,one.text,one.time));
                    }
                }
            }
            edit.apply(); return true;
        } catch(JSONException | RuntimeException error) { Log.w(App.NAME,"Could not sync the calendar",error); return false; }
    }
    private boolean there(long calendar) { for(Calendar one:calendars()) if(one.id==calendar && one.account.equals(data.getString(ACCOUNT,""))) return true; return false; }
    private static Uri at(long event) { return ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI,event); }
    private static ContentValues event(PersonalData.Entry one,long calendar,long length) {
        ContentValues values=new ContentValues(); values.put(CalendarContract.Events.TITLE,one.text); values.put(CalendarContract.Events.DTSTART,one.time); values.put(CalendarContract.Events.DTEND,one.time+length);
        if(calendar>0) { values.put(CalendarContract.Events.CALENDAR_ID,calendar); values.put(CalendarContract.Events.EVENT_TIMEZONE,PersonalData.HOSPET.getId()); } return values;
    }
    private JSONObject link(String id) throws JSONException { String text=data.getString(LINK+id,null); return text==null?null:new JSONObject(text); }
    private static String link(long event,String text,long time) throws JSONException { return new JSONObject().put("event",event).put("text",text).put("time",time).toString(); }

    /** The other events of the calendar, from the first of these days to the last. */
    List<Event> others(LocalDate from,LocalDate to) {
        List<Event> all=new ArrayList<>(); if(!connected() || !allowed()) return all;
        try {
            Set<Long> own=new HashSet<>(); for(java.util.Map.Entry<String,?> one:data.getAll().entrySet()) if(one.getKey().startsWith(LINK)) own.add(new JSONObject((String)one.getValue()).getLong("event"));
            Uri.Builder days=CalendarContract.Instances.CONTENT_URI.buildUpon(); ContentUris.appendId(days,from.atStartOfDay(PersonalData.HOSPET).toInstant().toEpochMilli()); ContentUris.appendId(days,to.plusDays(1).atStartOfDay(PersonalData.HOSPET).toInstant().toEpochMilli()-1);
            try(Cursor row=context.getContentResolver().query(days.build(),new String[]{CalendarContract.Instances.EVENT_ID,CalendarContract.Instances.BEGIN,CalendarContract.Instances.TITLE,CalendarContract.Instances.ALL_DAY},CalendarContract.Instances.CALENDAR_ID+"="+data.getLong(CALENDAR,-1),null,CalendarContract.Instances.BEGIN)) {
                while(row!=null && row.moveToNext()) if(!own.contains(row.getLong(0))) {
                    boolean allDay=row.getInt(3)!=0; long time=row.getLong(1);
                    // A whole day begins at midnight in Greenwich, wherever one is.
                    if(allDay) time=java.time.Instant.ofEpochMilli(time).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(PersonalData.HOSPET).toInstant().toEpochMilli();
                    all.add(new Event(row.getLong(0),time,row.isNull(2)?"No title":row.getString(2),allDay));
                }
            }
        } catch(JSONException | RuntimeException error) { Log.w(App.NAME,"Could not read the calendar",error); }
        return all;
    }
    static Uri place(Event event) { return at(event.id); }
}

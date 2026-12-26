package local.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** What is written down in a project: the minutes of a meeting, a site visit, or its list of snags. */
final class Report {
    enum Part {
        NOTE("Discussed","point"), DECISION("Decisions","decision"), ACTION("Actions","action"), SEEN("Observations","observation"), ORDER("Instructions to the contractor","instruction"), SNAG("Snags","snag");
        final String many,one;
        Part(String many,String one) { this.many=many; this.one=one; }
        /** Somebody has to do it, by some day. */
        boolean owed() { return this==ACTION || this==ORDER || this==SNAG; }
        boolean pictured() { return this==SEEN || this==ORDER || this==SNAG; }
    }
    enum Kind {
        MINUTES("Minutes of meeting","minutes",Part.NOTE,Part.DECISION,Part.ACTION), VISIT("Site visit report","site visit",Part.SEEN,Part.ORDER), SNAGS("Snag list","snag list",Part.SNAG);
        final String title,one; final Part[] parts;
        Kind(String title,String one,Part... parts) { this.title=title; this.one=one; this.parts=parts; }
    }
    /** A photo, by the name of its file. The time is 0 and the place empty where they are not known. */
    static final class Photo {
        final String id,place; final long at; final int near; /** What is drawn on it: see Stroke. */ String marks="";
        Photo(String id,long at,String place,int near) { this.id=id; this.at=at; this.place=place; this.near=near; }
        String caption() {
            String when=at==0?"":STAMP.format(Instant.ofEpochMilli(at).atZone(PersonalData.HOSPET)); if(place.isEmpty()) return when;
            return (when.isEmpty()?"":when+"\n")+place.replace(",",", ")+" ±"+near+" m";
        }
    }
    static final class Item {
        final String id; final Part part; final long made; String text="",who="",room="",due="",task="",/** "Attention" or "Critical"; empty for the rest. */ grade="",/** What the office answered in Esti. */ office=""; long closed; final List<Photo> photos=new ArrayList<>();
        Item(String id,Part part,long made) { this.id=id; this.part=part; this.made=made; }
        LocalDate by() { try { return due.isEmpty()?null:LocalDate.parse(due); } catch(DateTimeParseException damaged) { return null; } }
        boolean late(LocalDate today) { LocalDate by=by(); return closed==0 && by!=null && by.isBefore(today); }
        boolean mine() { return who.isEmpty() || who.equals(ME); }
        String name() { return text.isEmpty()?"Photo only":text; }
        String owner(String me) { return who.equals(ME)?me:who; }
    }
    /** Whoever uses the app, however the profile names them. */
    static final String ME="@me";
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a",Locale.ENGLISH),DAY=DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH),YEAR=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH);

    /** Of the project it is kept in. */
    final String id,project; final Kind kind; long at;
    /** "title", "place", and "meeting": the one in the schedule it was begun from. */
    final Map<String,String> facts=new LinkedHashMap<>(); final List<String> people=new ArrayList<>(); final List<Item> items=new ArrayList<>();
    Report(String id,String project,Kind kind,long at) { this.id=id; this.project=project; this.kind=kind; this.at=at; }

    String get(String fact) { return facts.getOrDefault(fact,""); }
    void set(String fact,String value) { if(value.isEmpty()) facts.remove(fact); else facts.put(fact,value); }
    String name() { return get("title").isEmpty()?kind.title:get("title"); }
    boolean blank() { return facts.isEmpty() && people.isEmpty() && items.isEmpty(); }
    Item find(String item) { for(Item one:items) if(one.id.equals(item)) return one; return null; }
    List<Item> of(Part part) { List<Item> found=new ArrayList<>(); for(Item one:items) if(one.part==part) found.add(one); return found; }
    int open() { int count=0; for(Item one:items) if(one.part.owed() && one.closed==0) count++; return count; }
    int closed() { int count=0; for(Item one:items) if(one.part.owed() && one.closed!=0) count++; return count; }
    int photos() { int count=0; for(Item one:items) count+=one.photos.size(); return count; }

    /** The snags by room, by the room's name, and those of no room last. `who` limits it to one contractor, unless null. */
    Map<String,List<Item>> rooms(boolean open,boolean closed,String who) {
        java.util.TreeMap<String,List<Item>> sorted=new java.util.TreeMap<>(); Map<String,String> called=new java.util.HashMap<>();
        for(Item one:items) {
            if(one.closed==0?!open:!closed) continue; if(who!=null && !one.who.equals(who)) continue;
            String key=one.room.isEmpty()?"\uffff":one.room.toLowerCase(Locale.ROOT); called.putIfAbsent(key,one.room); sorted.computeIfAbsent(key,none->new ArrayList<>()).add(one);
        }
        Map<String,List<Item>> found=new LinkedHashMap<>(); for(Map.Entry<String,List<Item>> one:sorted.entrySet()) { one.getValue().sort((a,b)->Long.compare(a.closed==0?0:1,b.closed==0?0:1)); found.put(called.get(one.getKey()),one.getValue()); } return found;
    }
    /** Every room named so far, the last used first. */
    List<String> rooms() { List<String> found=new ArrayList<>(); for(int i=items.size()-1;i>=0;i--) { String room=items.get(i).room; if(!room.isEmpty() && found.stream().noneMatch(room::equalsIgnoreCase)) found.add(room); } return found; }
    /** Everyone with an open snag. */
    List<String> owners() { List<String> found=new ArrayList<>(); for(Item one:items) if(one.closed==0 && !one.who.isEmpty() && !found.contains(one.who)) found.add(one.who); java.util.Collections.sort(found); return found; }

    static String day(LocalDate day,LocalDate today) { return (day.getYear()==today.getYear()?DAY:YEAR).format(day); }
    /** Who does it and by when, as far as is known. */
    static String owed(Item one,String me,LocalDate today) { LocalDate by=one.by(); String who=one.owner(me); return who+(by==null?"":(who.isEmpty()?"By ":" · by ")+day(by,today)); }
    /** An action as it stands among the tasks. */
    static String task(Item one,String project) {
        LocalDate by=one.by(); StringBuilder words=new StringBuilder(one.text); if(!one.mine()) words.append(" · ").append(one.who); if(by!=null) words.append(" · by ").append(YEAR.format(by)); return (project.isEmpty()?words:words.append(" · ").append(project)).toString();
    }
}

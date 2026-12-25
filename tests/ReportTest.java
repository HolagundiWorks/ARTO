package local.dashboard;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** The snags by room, an action in words, and the photos in their file and out again. */
public final class ReportTest {
    private static void yes(String what,boolean so) { if(!so) throw new AssertionError(what); }
    private static void same(String what,Object is,Object should) { if(!should.equals(is)) throw new AssertionError(what+": "+is+", not "+should); }
    private static Report.Item snag(Report in,String text,String room,String who,boolean closed) { Report.Item one=new Report.Item(text,Report.Part.SNAG,1000); one.text=text; one.room=room; one.who=who; one.closed=closed?2000:0; in.items.add(one); return one; }

    public static void main(String[] none) throws Exception {
        Report list=new Report("a","p",Report.Kind.SNAGS,0); yes("blank",list.blank());
        snag(list,"crack","Kitchen","Ravi",false); snag(list,"loose","","Ravi",false); snag(list,"tile","bath","Mani",true); snag(list,"leak","kitchen ".trim(),"Mani",false); snag(list,"door","Bath","",false); snag(list,"paint","Kitchen","Ravi",true);
        same("open",list.open(),4); same("closed",list.closed(),2);
        same("rooms",new ArrayList<>(list.rooms(true,true,null).keySet()),Arrays.asList("bath","Kitchen","")); same("one room however it is written",list.rooms(true,true,null).get("Kitchen").size(),3);
        same("open before closed",list.rooms(true,true,null).get("bath").get(0).text,"door"); same("open ones",new ArrayList<>(list.rooms(true,false,null).keySet()),Arrays.asList("Bath","Kitchen","")); same("closed ones",count(list.rooms(false,true,null)),2);
        same("of one contractor",count(list.rooms(true,false,"Ravi")),2); same("rooms named",list.rooms(),Arrays.asList("Kitchen","Bath")); same("with open ones",list.owners(),Arrays.asList("Mani","Ravi"));

        LocalDate today=LocalDate.of(2026,12,25); Report.Item act=new Report.Item("x",Report.Part.ACTION,0); act.text="Send the drawings";
        same("nobody",Report.owed(act,"Me",today),""); same("words",Report.task(act,"Villa"),"Send the drawings · Villa"); yes("one's own",act.mine()); act.due="2027-01-03"; same("a date alone",Report.owed(act,"Me",today),"By 3 Jan 2027"); act.due="2026-12-31"; same("this year",Report.owed(act,"Me",today),"By 31 Dec");
        act.who=Report.ME; same("me",Report.owed(act,"Me",today),"Me · by 31 Dec"); same("me in the tasks",Report.task(act,"Villa"),"Send the drawings · by 31 Dec 2026 · Villa"); act.who="Ravi"; yes("another's",!act.mine()); same("another in the tasks",Report.task(act,""),"Send the drawings · Ravi · by 31 Dec 2026");
        yes("not late",!act.late(today) && !act.late(LocalDate.of(2026,12,31))); yes("late",act.late(LocalDate.of(2027,1,1))); act.closed=5; yes("finished is not late",!act.late(LocalDate.of(2027,1,1))); act.due="soon"; yes("a damaged date",act.by()==null);
        same("place and time",new Report.Photo("p",1798191000000L,"15.268900,76.390900",8).caption(),"25 Dec 2026, 3:00 PM\n15.268900, 76.390900 ±8 m"); same("nothing known",new Report.Photo("p",0,"",0).caption(),"");
        for(Report.Kind kind:Report.Kind.values()) for(Report.Part part:kind.parts) for(Report.Kind other:Report.Kind.values()) yes("in one kind only",kind==other || !Arrays.asList(other.parts).contains(part));

        List<Stroke> marks=new ArrayList<>(Arrays.asList(new Stroke(Stroke.DRAW,"").add(.1f,.2f).add(.3f,.45f).add(1.4f,-1),new Stroke(Stroke.ARROW,"").add(0,0).add(1,1),new Stroke(Stroke.CIRCLE,"").add(.5f,.5f).add(.25f,.75f),new Stroke(Stroke.TEXT,"Crack | 3 mm\nwide").add(.5f,.1f)));
        String kept=Stroke.write(marks); List<Stroke> again=Stroke.read(kept); same("marks",Stroke.write(again),kept); same("how many",again.size(),4); same("words",again.get(3).words,"Crack | 3 mm wide"); same("within the photo",again.get(0).at.subList(4,6),Arrays.asList(1f,0f)); same("none",Stroke.read("").size(),0);
        same("damaged ones passed over",Stroke.read("x 1 2 3 4\nd 5\na 1 2\no 1 b 3 4\nt|no place\n"+kept).size(),4); yes("a slip of the finger",new Stroke(Stroke.ARROW,"").add(.5f,.5f).add(.505f,.5f).slight() && !again.get(1).slight());
        byte[] plain={(byte)0xff,(byte)0xd8,1,2,3,(byte)0xff,(byte)0xd9},tagged=Exif.with(plain,1798191000000L,"-15.268900,76.390900",8,"Villa · one","Asha"); String inside=new String(tagged,StandardCharsets.ISO_8859_1); int length=((tagged[4]&255)<<8)+(tagged[5]&255);
        yes("still a picture",tagged[0]==plain[0] && tagged[1]==plain[1] && Arrays.equals(Arrays.copyOfRange(tagged,4+length,tagged.length),new byte[]{1,2,3,(byte)0xff,(byte)0xd9})); yes("the time and the maker",inside.contains("2026:12:25 15:00:00\0") && inside.contains("+05:30\0") && inside.contains("Asha\0")); yes("south",inside.contains("S\0") && inside.contains("WGS-84"));
        String bare=new String(Exif.with(plain,0,"",0,"",""),StandardCharsets.ISO_8859_1); yes("nothing made up",!bare.contains("WGS-84") && !bare.contains("2026") && bare.contains("ARTO")); if(none.length>1) java.nio.file.Files.write(java.nio.file.Paths.get(none[1]),Exif.with(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(none[2])),1798191000000L,"15.268900,76.390900",8,"Villa","Asha"));
        Random random=new Random(3); Map<String,byte[]> photos=new LinkedHashMap<>(); for(int i=0;i<12;i++) { byte[] one=new byte[3+random.nextInt(60000)]; random.nextBytes(one); one[0]=(byte)0xff; one[1]=(byte)0xd8; photos.put(UUID.randomUUID().toString(),one); }
        for(String password:new String[]{"","a long password"}) {
            ByteArrayOutputStream file=new ByteArrayOutputStream(); PhotoPack.write(file,photos.keySet().toArray(new String[0]),photos::get,password); byte[] bytes=file.toByteArray(); yes("a zip",PhotoPack.is(bytes)); String lock=PhotoPack.lock(new ByteArrayInputStream(bytes)); same("locked",!lock.isEmpty(),!password.isEmpty());
            String key=password.isEmpty()?"":Crypt.unlock(password,lock); Map<String,byte[]> back=new LinkedHashMap<>(); same("all of them",PhotoPack.read(new ByteArrayInputStream(bytes),key,back::put),12); for(String name:photos.keySet()) yes("the same photo",Arrays.equals(photos.get(name),back.get(name)));
            if(!password.isEmpty()) { try { Crypt.unlock("another",lock); throw new AssertionError("a wrong password"); } catch(GeneralSecurityException right) { } try { PhotoPack.read(new ByteArrayInputStream(bytes),"",back::put); throw new AssertionError("without the key"); } catch(GeneralSecurityException right) { } }
        }
        // A file made by somebody else reaches nothing but photos.
        ByteArrayOutputStream file=new ByteArrayOutputStream(); try(ZipOutputStream zip=new ZipOutputStream(file)) { for(String name:new String[]{"../../shared_prefs/vault.jpg","holiday.jpg","notes.xml",UUID.randomUUID()+".jpg"}) { zip.putNextEntry(new ZipEntry(name)); zip.write("no picture".getBytes(StandardCharsets.UTF_8)); zip.closeEntry(); } }
        List<String> taken=new ArrayList<>(); same("nothing taken",PhotoPack.read(new ByteArrayInputStream(file.toByteArray()),"",(name,jpeg)->taken.add(name)),0); yes("nothing put",taken.isEmpty()); yes("not a zip",!PhotoPack.is("{\"app\"".getBytes(StandardCharsets.UTF_8)));
        System.out.println("ReportTest: snags by room, actions in words, 24 photos out and in again");
    }
    private static int count(Map<String,List<Report.Item>> rooms) { int count=0; for(List<Report.Item> one:rooms.values()) count+=one.size(); return count; }
}

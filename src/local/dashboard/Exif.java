package local.dashboard;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Writes into a JPEG when and where it was taken, for which project and by whom, as other programs read it. By hand, as
 * Android's own class works only on a file, where the photo would lie open. A time of 0 and an empty place are left out.
 */
final class Exif {
    private static final int TEXT=2,SHORT=3,LONG=4,RATIO=5,BYTE=1;
    private Exif() { }

    private static final class Field { final int tag,type,count; final byte[] value; Field(int tag,int type,int count,byte[] value) { this.tag=tag; this.type=type; this.count=count; this.value=value; } }
    private static Field text(int tag,String words) { byte[] own=(words+"\0").getBytes(StandardCharsets.UTF_8); return new Field(tag,TEXT,own.length,own); }
    private static Field ratios(int tag,long... pairs) { ByteArrayOutputStream all=new ByteArrayOutputStream(); for(long one:pairs) four(all,(int)one); return new Field(tag,RATIO,pairs.length/2,all.toByteArray()); }
    private static void two(ByteArrayOutputStream to,int value) { to.write(value>>8); to.write(value); }
    private static void four(ByteArrayOutputStream to,int value) { two(to,value>>>16); two(to,value); }
    private static byte[] four(int value) { ByteArrayOutputStream all=new ByteArrayOutputStream(); four(all,value); return all.toByteArray(); }

    /** A directory of fields, which must be in the order of their tags; what is longer than four bytes stands behind it. */
    private static byte[] directory(List<Field> fields,int from) {
        ByteArrayOutputStream table=new ByteArrayOutputStream(),rest=new ByteArrayOutputStream(); int behind=from+2+fields.size()*12+4; two(table,fields.size());
        for(Field one:fields) {
            two(table,one.tag); two(table,one.type); four(table,one.count);
            if(one.value.length<=4) { table.write(one.value,0,one.value.length); for(int i=one.value.length;i<4;i++) table.write(0); } else { four(table,behind+rest.size()); rest.write(one.value,0,one.value.length); if(rest.size()%2==1) rest.write(0); }
        }
        four(table,0); byte[] own=rest.toByteArray(); table.write(own,0,own.length); return table.toByteArray();
    }
    /** Degrees, minutes, and seconds to a thousandth. */
    private static Field angle(int tag,double value) { long all=Math.round(Math.abs(value)*3600000); return ratios(tag,all/3600000,1,all/60000%60,1,all%60000,1000); }

    static byte[] with(byte[] jpeg,long at,String place,int near,String project,String by) {
        if(jpeg.length<4 || jpeg[0]!=(byte)0xff || jpeg[1]!=(byte)0xd8) return jpeg; String when=""; ZonedDateTime taken=null;
        if(at!=0) { taken=Instant.ofEpochMilli(at).atZone(PersonalData.HOSPET); when=DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss",Locale.ENGLISH).format(taken); }
        List<Field> first=new ArrayList<>(),photo=new ArrayList<>(),gps=new ArrayList<>(); photo.add(new Field(0x9000,7,4,"0231".getBytes(StandardCharsets.US_ASCII)));
        if(taken!=null) { photo.add(text(0x9003,when)); photo.add(text(0x9011,DateTimeFormatter.ofPattern("xxx",Locale.ENGLISH).format(taken))); }
        if(!place.isEmpty()) {
            String[] parts=place.split(","); double north=Double.parseDouble(parts[0]),east=Double.parseDouble(parts[1]); gps.add(new Field(0,BYTE,4,new byte[]{2,3,0,0})); gps.add(text(1,north<0?"S":"N")); gps.add(angle(2,north)); gps.add(text(3,east<0?"W":"E")); gps.add(angle(4,east));
            if(at!=0) { ZonedDateTime world=Instant.ofEpochMilli(at).atZone(ZoneOffset.UTC); gps.add(ratios(7,world.getHour(),1,world.getMinute(),1,world.getSecond(),1)); gps.add(text(0x12,"WGS-84")); gps.add(text(0x1d,DateTimeFormatter.ofPattern("yyyy:MM:dd",Locale.ENGLISH).format(world))); } else gps.add(text(0x12,"WGS-84")); gps.add(ratios(0x1f,near,1));
        }
        // Twice: the first time only to learn how long it is, as the others begin behind it.
        byte[] head=null; for(int round=0,photoAt=0,gpsAt=0;round<2;round++) {
            first.clear(); if(!project.isEmpty()) first.add(text(0x10e,project)); first.add(text(0x131,App.NAME)); if(!when.isEmpty()) first.add(text(0x132,when)); if(!by.isEmpty()) first.add(text(0x13b,by)); first.add(new Field(0x8769,LONG,1,four(photoAt))); if(!gps.isEmpty()) first.add(new Field(0x8825,LONG,1,four(gpsAt)));
            head=directory(first,8); photoAt=8+head.length; gpsAt=photoAt+directory(photo,photoAt).length;
        }
        ByteArrayOutputStream tiff=new ByteArrayOutputStream(); tiff.write('M'); tiff.write('M'); two(tiff,42); four(tiff,8); tiff.write(head,0,head.length); byte[] own=directory(photo,tiff.size()); tiff.write(own,0,own.length); if(!gps.isEmpty()) { own=directory(gps,tiff.size()); tiff.write(own,0,own.length); }
        ByteArrayOutputStream all=new ByteArrayOutputStream(); all.write(jpeg,0,2); if(tiff.size()+8>65535) return jpeg; all.write(0xff); all.write(0xe1); two(all,tiff.size()+8); all.write('E'); all.write('x'); all.write('i'); all.write('f'); two(all,0); byte[] body=tiff.toByteArray(); all.write(body,0,body.length); all.write(jpeg,2,jpeg.length-2); return all.toByteArray();
    }
}

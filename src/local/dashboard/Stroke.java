package local.dashboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One thing drawn on a photo. It is kept beside the photo, which itself stays as it was taken. */
final class Stroke {
    static final char DRAW='d',ARROW='a',CIRCLE='o',TEXT='t';
    final char kind; final String words;
    /** Points as x and y in turn, each as a part of the photo's width and height: a line, both ends of an arrow, two corners round a circle, or where words begin. */
    final List<Float> at=new ArrayList<>();
    Stroke(char kind,String words) { this.kind=kind; this.words=words.replace('\n',' '); }
    Stroke add(float x,float y) { at.add(Math.max(0,Math.min(1,x))); at.add(Math.max(0,Math.min(1,y))); return this; }
    /** Too small to have been meant. */
    boolean slight() { if(kind==TEXT) return words.isEmpty(); float most=0; for(int i=2;i+1<at.size();i+=2) most=Math.max(most,Math.max(Math.abs(at.get(i)-at.get(0)),Math.abs(at.get(i+1)-at.get(1)))); return most<.015f; }

    /** One to a line: its kind, its points, and its words behind a bar. */
    static String write(List<Stroke> marks) {
        StringBuilder all=new StringBuilder(); for(Stroke one:marks) { if(all.length()>0) all.append('\n'); all.append(one.kind); for(float at:one.at) all.append(' ').append(Math.round(at*10000)); if(one.kind==TEXT) all.append('|').append(one.words); } return all.toString();
    }
    /** What cannot be read is passed over. */
    static List<Stroke> read(String text) {
        List<Stroke> found=new ArrayList<>();
        for(String line:text.split("\n")) try {
            if(line.isEmpty()) continue; int bar=line.indexOf('|'); char kind=line.charAt(0); Stroke one=new Stroke(kind,bar<0?"":line.substring(bar+1)); String[] points=(bar<0?line:line.substring(0,bar)).substring(1).trim().split(" "); if("daot".indexOf(kind)<0 || points.length%2==1 || points.length<(kind==TEXT?2:4)) continue;
            for(int i=0;i<points.length;i+=2) one.add(Integer.parseInt(points[i])/10000f,Integer.parseInt(points[i+1])/10000f); found.add(one);
        } catch(NumberFormatException damaged) { /* the others are still there */ }
        return found;
    }
}

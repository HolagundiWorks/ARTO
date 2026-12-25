package local.dashboard;

import java.util.ArrayList;
import java.util.List;

import local.dashboard.BuildingWindFlow.Box;

/** The building the sun and the wind are shown on, and what stands on its four sides, in metres. */
final class SiteModel {
    /** Floor to floor. */
    static final int STOREY=3;
    static final int RECTANGLE=0, L=1, U=2, COURTYARD=3, OPEN=0, BUILDING=1, TREES=2;
    static final String[] SHAPES={"Rectangle","L shape","U shape","Courtyard"}, KINDS={"Open","Building","Trees"}, SIDES={"North","East","South","West"}, CORNERS={"North-east","South-east","South-west","North-west"};
    /** How deep a building next door is, as its real depth is seldom known. */
    private static final double DEEP=8;

    int shape=L, storeys=2, width=15, depth=12, faces;
    static final class Side { int kind, storeys=2, height=6, distance=6; }
    final Side[] sides={new Side(),new Side(),new Side(),new Side()};

    static final class Tree { final double east,north,height; Tree(double east,double north,double height) { this.east=east; this.north=north; this.height=height; } double crown() { return height*.3; } }

    /** Kept as numbers; one that cannot be read gives null. */
    String write() { StringBuilder all=new StringBuilder(shape+","+storeys+","+width+","+depth+","+faces); for(Side one:sides) all.append(',').append(one.kind).append(',').append(one.storeys).append(',').append(one.height).append(',').append(one.distance); return all.toString(); }
    static SiteModel read(String text) {
        String[] all=text.split(","); if(all.length!=21) return null;
        try {
            int[] n=new int[21]; for(int i=0;i<21;i++) n[i]=Integer.parseInt(all[i]); SiteModel made=new SiteModel(); made.shape=in(n[0],0,3); made.storeys=in(n[1],1,10); made.width=in(n[2],6,30); made.depth=in(n[3],6,30); made.faces=in(n[4],0,3);
            for(int i=0;i<4;i++) { Side one=made.sides[i]; one.kind=in(n[5+i*4],0,2); one.storeys=in(n[6+i*4],1,10); one.height=in(n[7+i*4],3,15); one.distance=in(n[8+i*4],2,15); } return made;
        } catch(NumberFormatException damaged) { return null; }
    }
    private static int in(int value,int least,int most) { return Math.max(least,Math.min(most,value)); }

    String about() { return SHAPES[shape]+", "+width+" × "+depth+" m, "+storeys+(storeys==1?" storey, ":" storeys, ")+storeys*STOREY+" m high"; }

    /** The parts of the building. It is laid out with its open side to the north and then turned. */
    List<Box> own() {
        List<Box> all=new ArrayList<>(); boolean across=shape!=RECTANGLE && shape!=COURTYARD && faces%2==1; double w=(across?depth:width)/2.0,d=(across?width:depth)/2.0,x=2*w*.32,y=2*d*.36;
        if(shape==RECTANGLE) add(all,-w,w,-d,d);
        else if(shape==L) { add(all,-w,w,-d,-d+2*d*.45); add(all,-w,-w+2*w*.45,-d+2*d*.45,d); }
        else if(shape==U) { add(all,-w,w,-d,-d+y); add(all,-w,-w+x,-d+y,d); add(all,w-x,w,-d+y,d); }
        else { add(all,-w,w,-d,-d+y); add(all,-w,-w+x,-d+y,d-y); add(all,w-x,w,-d+y,d-y); add(all,-w,w,d-y,d); }
        return all;
    }
    private void add(List<Box> all,double e0,double e1,double n0,double n1) {
        for(int i=0;shape!=RECTANGLE && shape!=COURTYARD && i<faces;i++) { double a=n0,b=n1; n0=-e1; n1=-e0; e0=a; e1=b; } all.add(new Box(e0,e1,n0,n1,0,storeys*STOREY));
    }
    /** What stands on a side, as wide as the building: a building, or the crowns of the trees. Null where it is open. */
    Box beside(int side) {
        Side one=sides[side]; if(one.kind==OPEN) return null; boolean trees=one.kind==TREES; double w=width/2.0,d=depth/2.0,thick=trees?one.height*.6:DEEP,low=trees?one.height*.4:0,high=trees?one.height:one.storeys*STOREY,from=one.distance;
        switch(side) { case 0: return new Box(-w,w,d+from,d+from+thick,low,high); case 1: return new Box(w+from,w+from+thick,-d,d,low,high); case 2: return new Box(-w,w,-d-from-thick,-d-from,low,high); default: return new Box(-w-from-thick,-w-from,-d,d,low,high); }
    }
    List<Tree> trees(int side) {
        List<Tree> all=new ArrayList<>(); if(sides[side].kind!=TREES) return all; Box row=beside(side); boolean along=side%2==0; double from=along?row.e0:row.n0,length=along?width:depth,middle=along?(row.n0+row.n1)/2:(row.e0+row.e1)/2; int count=Math.max(1,(int)Math.floor(length/(sides[side].height*.7)));
        for(int i=0;i<count;i++) { double at=from+length*(i+.5)/count; all.add(new Tree(along?at:middle,along?middle:at,sides[side].height)); } return all;
    }
    /** Units of the picture for a metre, so that all of it stands on the ground that is drawn and clear of the top. */
    double scale() {
        double far=1,high=storeys*STOREY; List<Box> all=own(); for(int i=0;i<4;i++) if(beside(i)!=null) all.add(beside(i));
        for(Box one:all) { far=Math.max(far,Math.hypot(Math.max(Math.abs(one.e0),Math.abs(one.e1)),Math.max(Math.abs(one.n0),Math.abs(one.n1)))); high=Math.max(high,one.top); } return Math.min(.3,Math.min(4.5/far,4.1/high));
    }
    static Box scaled(Box one,double by) { return new Box(one.e0*by,one.e1*by,one.n0*by,one.n1*by,one.bottom*by,one.top*by); }

    /** From the farthest to the nearest, for a viewer in the north-east and above: each stands before those it can hide. */
    static List<Box> order(List<Box> boxes) {
        List<Box> left=new ArrayList<>(boxes),done=new ArrayList<>();
        while(!left.isEmpty()) { Box next=null; for(Box one:left) { boolean free=true; for(Box other:left) if(other!=one && behind(other,one) && !behind(one,other)) { free=false; break; } if(free) { next=one; break; } } if(next==null) next=left.get(0); left.remove(next); done.add(next); }
        return done;
    }
    private static boolean behind(Box one,Box other) { double e=1e-6; return one.e1<=other.e0+e || one.n1<=other.n0+e || one.top<=other.bottom+e; }
}

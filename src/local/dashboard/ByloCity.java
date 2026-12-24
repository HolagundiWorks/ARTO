package local.dashboard;

import java.math.BigDecimal;

import static local.dashboard.ByloSite.*;
import static local.dashboard.Dec.*;

/** One dwelling on a residential plot under eight city master plans of Karnataka. Ported from Bylo.Core. */
final class ByloCity {
    enum Plan { MYSURU, MANGALURU, TUMAKURU, BIDAR, KARWAR, GADAG, BALLARI, VIJAYAPURA }

    static final class Result {
        final BigDecimal far,coverage; BigDecimal[] setbacks; BigDecimal centreline; Integer spaces; double bay; String storeys;
        /** `coverage` is null where the plan states none. */
        Result(double far,Double coverage,BigDecimal line,BigDecimal front,BigDecimal rear,BigDecimal left,BigDecimal right) { this.far=n(far); this.coverage=coverage==null?null:n(coverage); setbacks=new BigDecimal[]{front.max(line),rear,left,right}; }
        /** All sides by the height of the building, where the table sets a minimum. */
        Result tall(double least,BigDecimal line) { if(least>0) { setbacks=four(n(least)); setbacks[0]=setbacks[0].max(line); } return this; }
    }

    /** Width, front setback and centreline distance of Mangaluru's Table 3. */
    private static final double[][] MANGALURU={{6,1.5,4.5},{7.5,2,5.75},{9,2,6.5},{12,3.5,9.5},{18,3.5,12.5},{24,3.5,15.5},{30,4,19},{45,6,28.5},{60,6,36}};
    private static final double[][] BIDAR_DEPTH={{1,0},{1,1},{1,1},{1.5,1},{2,1.5},{2.5,2}}, BIDAR_WIDTH={{0,1},{1,1},{1,1},{1.5,2},{2,3},{2.5,3}};
    private static final double[][] GADAG_DEPTH={{1,1},{1.5,1},{1.75,1.25},{2,1.5},{2.5,1.75},{3.5,2},{4,2.25},{5,2.75},{5.75,3.5},{7.5,4},{9,4.5}}, GADAG_WIDTH={{0,1},{1,1},{1,1.5},{1.25,2.5},{1.5,3},{2,3},{2.5,3.5},{3,4},{3.75,5},{4.5,6}};
    private ByloCity() { }

    /** `farArea` is the plot before any road cut, which Mysuru's FAR is worked on. */
    static Result calculate(Plan plan,BigDecimal depth,BigDecimal width,BigDecimal height,BigDecimal road,BigDecimal proposed,BigDecimal floor,BigDecimal line,boolean moderate,BigDecimal farArea,BigDecimal area) {
        if(depth.signum()<=0 || width.signum()<=0 || height.signum()<=0 || road.signum()<=0 || (plan==Plan.MYSURU || plan==Plan.MANGALURU) && floor.signum()<=0 || line.signum()<0) throw no("Enter positive site dimensions, building height, road width and dwelling floor area.");
        if(area.signum()<=0) throw no("Enter a positive surveyed net plot area.");
        switch(plan) {
            case MYSURU: return mysuru(depth,width,area,height,road,floor,line,farArea);
            case MANGALURU: return mangaluru(width,area,height,road,proposed,floor,line);
            case TUMAKURU: return tumakuru(depth,width,area,height,road,line);
            case BIDAR: return bidar(depth,width,area,height,road,line);
            case KARWAR: return karwar(depth,width,area,height,road,line);
            case GADAG: return gadag(depth,width,area,height,road,line);
            case BALLARI: return ballari(depth,width,area,height,road,line);
            default: return vijayapura(depth,width,area,height,road,line,moderate);
        }
    }

    private static Result mysuru(BigDecimal depth,BigDecimal width,BigDecimal area,BigDecimal height,BigDecimal road,BigDecimal floor,BigDecimal line,BigDecimal farArea) {
        if(gt(area,4000) || gt(farArea,4000) || farArea.compareTo(area)<0 || gt(height,11.5) && lt(road,9)) throw no("Mysuru requires a separate review above 4,000 m² or above 11.5 m with a road narrower than 9 m.");
        double far=new double[]{1.5,1.75,2.25,2.5}[Math.min(band(farArea,360,1000,2000),band(road,12,18,24))], coverage=new double[]{75,65,60,55}[band(area,360,1000,2000)];
        BigDecimal side=le(width,9)?n(1):atLeast(times(width,.08),1);
        Result made=new Result(far,coverage,line,le(depth,9)?n(1):atLeast(times(depth,.12),1),le(depth,6)?ZERO:le(depth,9)?n(1):atLeast(times(depth,.08),1),le(width,6)?ZERO:side,side);
        // One bay from 100 m², one more for each 100 m² above 150 and for a remainder over half of that.
        BigDecimal[] extra=floor.subtract(n(150)).max(ZERO).divideAndRemainder(n(100));
        made.spaces=lt(floor,100)?0:1+extra[0].intValueExact()+(gt(extra[1],50)?1:0); made.bay=13.75;
        return made.tall(le(height,11.5)?0:le(height,15)?5:tall(height,13,14),line);
    }
    private static Result tumakuru(BigDecimal depth,BigDecimal width,BigDecimal area,BigDecimal height,BigDecimal road,BigDecimal line) {
        if(gt(area,5000)) throw no("Tumakuru standard plot screening is limited to 5,000 m².");
        int band=band(area,250,1000); BigDecimal side=le(width,9)?n(.5):times(width,.08);
        Result made=new Result(new double[]{1.5,2,2.5}[Math.min(band,band(road,9,12))],new double[]{70,65,55}[band],line,le(depth,9)?n(1):times(depth,.12),le(depth,6)?ZERO:le(depth,9)?n(.5):times(depth,.08),le(width,6)?ZERO:side,side).tall(le(height,11.5)?0:le(height,15)?5:tall(height,13,15),line);
        made.bay=13.75; return made;
    }
    private static Result mangaluru(BigDecimal width,BigDecimal area,BigDecimal height,BigDecimal road,BigDecimal proposed,BigDecimal floor,BigDecimal line) {
        if(proposed.compareTo(road)<0 || proposed.compareTo(times(road,2))>=0) throw no("This Mangaluru screen covers standard frontages without the double-width widening provision.");
        if(lt(road,6) || ge(height,18) && (lt(road,9) || lt(proposed,12)) || ge(height,15) && le(road,6) || ge(height,12) && lt(proposed,9) || lt(height,12) && lt(proposed,6)) throw no("The road dimensions do not meet the screened access conditions. Check sections 8.7 and 12.");
        double[] row=null; for(double[] one:MANGALURU) if(eq(proposed,one[0])) row=one;
        if(row==null) throw no("Choose a proposed road width listed in Table 3.");
        double far=ge(road,12) && ge(proposed,12)?2.1:ge(road,9) && ge(proposed,12)?1.9:ge(road,9) && ge(proposed,9)?1.6:ge(proposed,9)?1.5:1.4;
        if(eq(area,250) && lt(height,7)) throw no("Table 4 omits exactly 250 m² at heights below 7 m. Confirm the applicable setback.");
        double[][] byHeight={{lt(area,250)?1.5:2,1,75},{2,1.5,75},{3,2.5,70},{4,3,70},{5,5,65},{5,6,65},{6,7,60},{6,8,60},{7,9,55},{7,10,55},{8,11,50},{8,12,50},{9,13,45},{9,14,40},{10,16,35}}; double[] own=byHeight[below(height,7,10,12,15,18,21,24,27,30,35,40,45,50,55)];
        if(lt(proposed,le(area,2000)?6:le(area,4000)?9:12) || lt(road,le(area,3000)?6:9)) throw no("The Table 1 frontage is below the standard width for this plot. Confirm reduced FAR with the authority.");
        BigDecimal side=lt(height,18) && lt(area,125) && lt(width,7)?times(width,.1):n(own[1]);
        Result made=new Result(far,own[2],line,n(Math.max(own[0],row[1])),n(own[1]),side,side); made.centreline=n(row[2]); made.spaces=eq(floor,100)?null:lt(floor,100)?0:le(floor,200)?1:2; made.bay=12.5; return made;
    }
    private static Result bidar(BigDecimal depth,BigDecimal width,BigDecimal area,BigDecimal height,BigDecimal road,BigDecimal line) {
        double[] d=BIDAR_DEPTH[band(depth,6,9,12,18,24)],w=BIDAR_WIDTH[band(width,6,9,12,18,24)]; int band=band(area,240,500,750,1000);
        return new Result(new double[]{1.25,1.5,1.75,1.75,2}[Math.min(band,band(road,9,12,18,24))],new double[]{70,60,50,50,45}[band],line,n(d[0]),n(d[1]),n(w[0]),n(w[1])).tall(le(height,10)?0:le(height,12)?4.5:le(height,15)?5:tall(height,13,14),line);
    }
    private static Result karwar(BigDecimal depth,BigDecimal width,BigDecimal area,BigDecimal height,BigDecimal road,BigDecimal line) {
        if(gt(area,4000)) throw no("Karwar standard plot screening is limited to 4,000 m².");
        int band=band(area,240,500,750,1000), byRoad=le(road,6)?0:lt(road,9)?2:lt(road,12)?3:4; BigDecimal side=le(width,6)?n(.5):le(width,9)?n(1):times(width,.08);
        return new Result(new double[]{1.55,2,2.25,2.5,3}[Math.min(band,byRoad)],new double[]{70,65,55,50,50}[band],line,le(depth,9)?n(1):times(depth,.12),le(depth,6)?n(.5):le(depth,9)?n(1):times(depth,.08),side,side).tall(gt(height,15)?tall(height,14,15):0,line);
    }
    private static Result gadag(BigDecimal depth,BigDecimal width,BigDecimal area,BigDecimal height,BigDecimal road,BigDecimal line) {
        if(gt(height,15)) throw no("The Gadag–Betageri Table 6 residential height limit is at most 15 m.");
        int band=band(area,120,240,500,750,1000);
        if(le(road,new double[]{6,9,12,12,15,15}[band])) throw no("Confirm access with the authority. The standard frontage check excludes the legacy narrow-road exception.");
        if((band==2 || band==3) && gt(height,11)) throw no("The Gadag–Betageri plot band limits building height to 11 m.");
        if(band<=1 && gt(height,7)) throw no("Confirm the optional G+2 case separately. The standard Table 6 row is limited to 7 m.");
        double[] d=GADAG_DEPTH[band(depth,10,13,16,19,22,25,28,31,37,45)],w=GADAG_WIDTH[band(width,7,10,13,16,19,22,25,28,31)];
        Result made=new Result(new double[]{1.25,1.25,1.25,1.5,1.5,1.75}[band],new double[]{80,75,70,65,65,60}[band],line,n(d[0]),n(d[1]),n(w[0]),n(w[1])); made.storeys=band<=1?"G+1":band<=3?"G+2":"G+3";
        return made.tall(le(height,10)?0:le(height,12)?4.5:5,line);
    }
    private static Result ballari(BigDecimal depth,BigDecimal width,BigDecimal area,BigDecimal height,BigDecimal road,BigDecimal line) {
        if(gt(area,10000)) throw no("Ballari standard plot screening is limited to 10,000 m².");
        int band=band(area,240,500,750,1000,4000), byRoad=new int[]{0,1,2,4,5}[band(road,6,9,12,18)]; BigDecimal side=le(width,9)?n(.5):times(width,.08);
        return new Result(new double[]{1.5,1.6,1.7,1.8,1.9,2}[Math.min(band,byRoad)],new double[]{70,65,60,55,55,50}[band],line,le(depth,9)?n(1):times(depth,.12),le(depth,6)?ZERO:le(depth,9)?n(.75):times(depth,.08),le(width,6)?ZERO:side,side).tall(le(height,11.5)?0:le(height,15)?5:tall(height,13,15),line);
    }
    private static Result vijayapura(BigDecimal depth,BigDecimal width,BigDecimal area,BigDecimal height,BigDecimal road,BigDecimal line,boolean moderate) {
        if(gt(area,4000)) throw no("Vijayapura standard plot screening is limited to 4,000 m².");
        int band=Math.min(band(area,250,500,750),lt(road,9)?0:lt(road,12)?1:le(road,15)?2:3); BigDecimal side=le(width,9)?n(1):atLeast(times(width,.08),1);
        Result made=new Result((moderate?new double[]{2,2.75,3,3.25}:new double[]{1.75,2.5,2.75,3})[band],null,line,le(depth,9)?n(1):atLeast(times(depth,.12),1),le(depth,6)?ZERO:le(depth,9)?n(1):atLeast(times(depth,.08),1),le(width,6)?ZERO:side,side);
        if(lt(height,12)) return made;
        if(lt(height,15)) { for(int i=0;i<4;i++) made.setbacks[i]=atLeast(made.setbacks[i],4); return made; }
        return made.tall(tall(13,14)[below(height,18,21,24,27,30,35,40,45,50)],line);
    }
    private static double[] tall(double at45,double at50) { return new double[]{6,7,8,9,10,11,12,at45,at50,16}; }
    private static double tall(BigDecimal height,double at45,double at50) { return tall(at45,at50)[band(height,18,21,24,27,30,35,40,45,50)]; }
}

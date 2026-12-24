package local.dashboard;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static local.dashboard.ByloSite.*;
import static local.dashboard.Dec.*;

/** Bengaluru: RMP 2015 with the January and October 2026 amendments, on plots up to 4,000 m². Ported from Bylo.Core. */
final class ByloBengaluru {
    enum Zone {
        MAIN("Residential (Main)"), MIXED("Residential (Mixed)"), CENTRAL("Commercial (Central)"), BUSINESS("Commercial (Business)");
        final String label; Zone(String label) { this.label=label; }
    }
    enum Use {
        HOUSE("Single-family dwelling"), APARTMENT("Apartment building"), RETAIL("Retail shop"), OFFICE("Office building"), RESTAURANT("Restaurant"), HOTEL("Non-star hotel or lodge"), MIXED("Mixed development (dwellings with permitted uses)");
        final String label; Use(String label) { this.label=label; }
    }
    enum Ring { I, II, III }

    private static final double[] FAR={1.75,2.25,2.5,3,3.25};
    private ByloBengaluru() { }

    /** How many dwellings an apartment building may have here: 0 for none, null for no limit. */
    static BigDecimal dwellings(Ring ring,BigDecimal area,BigDecimal road) {
        if(lt(road,9) || le(area,200) || ring==Ring.III && eq(area,360)) return ZERO;
        if(lt(area,360)) return n(6);
        return ring==Ring.III && le(area,750)?n(8):null;
    }

    static List<Use> uses(Zone zone,Ring ring,BigDecimal area,BigDecimal road,BigDecimal frontage) {
        List<Use> uses=new ArrayList<>(); if(area.signum()<=0 || road.signum()<=0 || frontage.signum()<=0) return uses;
        uses.add(Use.HOUSE); BigDecimal limit=dwellings(ring,area,road);
        if(zone==Zone.MAIN && (limit==null || limit.signum()!=0)) uses.add(Use.APARTMENT);
        boolean commercial=zone==Zone.CENTRAL || zone==Zone.BUSINESS, main=zone==Zone.MAIN && gt(area,240) && ge(frontage,10) && gt(road,18);
        boolean mixed=zone==Zone.MIXED && (le(area,240) && ge(road,15) || gt(area,240) && le(area,1000) && ge(road,18));
        if(commercial || main || mixed) { uses.add(Use.RETAIL); uses.add(Use.MIXED); }
        if((commercial || mixed && gt(area,240)) && ge(area,300) && ge(road,12)) uses.add(Use.OFFICE);
        if(commercial && (zone==Zone.CENTRAL || ge(area,240) || ge(road,12))) uses.add(Use.RESTAURANT);
        if(commercial && ge(area,500) && ge(road,12)) uses.add(Use.HOTEL);
        return uses;
    }

    /** Null on a road of exactly 9 m in Commercial (Business), which the table leaves open. */
    static BigDecimal far(Zone zone,BigDecimal area,BigDecimal road) {
        if(area.signum()<=0 || gt(area,4000) || road.signum()<=0) throw no("Enter a site area up to 4,000 m² and a positive public road width.");
        int band=band(road,12,18,24,30);
        switch(zone) {
            case MAIN: return n(FAR[Math.min(band,band(area,360,1000,2000))]);
            case MIXED: return n(FAR[band]);
            case CENTRAL: return n(2.5);
            default: return lt(road,9)?n(1.5):eq(road,9)?null:n(FAR[band]);
        }
    }

    /** Front, rear, left, right. `height` is above the parking stilt. */
    static BigDecimal[] setbacks(BigDecimal area,BigDecimal depth,BigDecimal width,BigDecimal height,BigDecimal stilt,boolean left,BigDecimal line) {
        if(area.signum()<=0 || gt(area,4000) || depth.signum()<=0 || width.signum()<=0 || height.signum()<=0 || stilt.signum()<0 || gt(stilt,3) || line.signum()<0) throw no("Check the site dimensions, building height and parking stilt height.");
        if(gt(height,12) && le(area,250)) throw no("This proposal exceeds the supported height for the plot size or parking stilt configuration.");
        BigDecimal total=height.add(stilt); BigDecimal[] in;
        if(le(area,60)) in=all(.75,0,left?.6:0,left?0:.6);
        else if(le(area,150)) in=all(.9,.7,left?.7:0,left?0:.7);
        else if(le(area,250)) in=all(1,.8,.8,.8);
        else in=new BigDecimal[]{times(depth,.12),times(depth,.08),times(width,.08),times(width,.08)};
        if(gt(total,15)) in=four(n(new double[]{6,7,8,9,10,11,12,13,14,16}[band(total,18,21,24,27,30,35,40,45,50)]));
        else if(gt(total,12) && gt(area,250)) in=stilt.signum()>0?new BigDecimal[]{atLeast(in[0],1.5),atLeast(in[1],1),atLeast(in[2],1),atLeast(in[3],1)}:four(n(5));
        in[0]=in[0].max(line); return in;
    }

    private static final double[][] HOME_DEPTH={{1,0},{1,1},{1.5,1.5},{3,1.5},{4,3},{5,3.5}}, SHOP_DEPTH={{1,0},{1.5,0},{1.5,1.5},{3,1.5},{3.5,3},{4.5,3}};
    private static final double[][] HOME_WIDTH={{0,1},{1,1},{1.5,1.5},{1.5,3},{2.5,3.5},{3,4}}, SHOP_WIDTH={{0,0},{0,1.5},{1.5,1.5},{1.5,3},{2.5,4},{3,4.5}};
    /** The 2003 building byelaws, for comparison; null above 9.5 m. */
    static BigDecimal[] byelaws2003(Use use,BigDecimal depth,BigDecimal width,BigDecimal total) {
        if(gt(total,9.5)) return null;
        if(use==Use.MIXED) { BigDecimal[] shop=byelaws2003(Use.RETAIL,depth,width,total); shop[0]=shop[0].max(byelaws2003(Use.HOUSE,depth,width,total)[0]); return shop; }
        boolean home=use==Use.HOUSE || use==Use.APARTMENT; int d=band(depth,6,9,12,18,24),w=band(width,6,9,12,18,24);
        double[] fr=(home?HOME_DEPTH:SHOP_DEPTH)[d],lr=(home?HOME_WIDTH:SHOP_WIDTH)[w]; return all(fr[0],fr[1],lr[0],lr[1]);
    }

    static BigDecimal parking(Use use,BigDecimal floor) {
        if(floor.signum()<=0) throw no("Enter a positive parking assessment floor area.");
        return blocks(floor,use==Use.RESTAURANT?75:use==Use.HOTEL?80:50);
    }
    /** Spaces for residents and for visitors. */
    static BigDecimal[] apartments(BigDecimal small,BigDecimal regular) {
        if(small.signum()<0 || regular.signum()<0 || small.add(regular).signum()==0 || !whole(small) || !whole(regular)) throw no("Enter whole dwelling counts for the two apartment size bands.");
        BigDecimal resident=blocks(small,2).add(regular); return new BigDecimal[]{resident,blocks(resident,10)};
    }
}

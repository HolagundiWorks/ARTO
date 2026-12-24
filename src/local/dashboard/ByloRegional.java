package local.dashboard;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static local.dashboard.ByloSite.*;
import static local.dashboard.Dec.*;

/** Belagavi (Belgaum Master Plan 2021 Revision II) and Hubballi–Dharwad (Master Plan 2031 Revision II). Ported from Bylo.Core. */
final class ByloRegional {
    enum Use {
        HOUSE("Single-family dwelling"), RETAIL("Retail shop"), OFFICE("Office building"), RESTAURANT("Restaurant"), APARTMENTS("Apartments"), MIXED("Mixed development (dwellings with permitted uses)");
        final String label; Use(String label) { this.label=label; }
        boolean home() { return this==HOUSE || this==APARTMENTS; }
    }
    static final class Result { BigDecimal far,coverage,spaces,bays,premium=ZERO; BigDecimal[] setbacks; String reference; }
    static final class Homes {
        final BigDecimal small,regular,other;
        Homes(BigDecimal small,BigDecimal regular,BigDecimal other) { this.small=small; this.regular=regular; this.other=other; }
    }

    private static final double[][] BELAGAVI_FAR={{1,1.25,1.5,1.5,1.5},{1.25,1.5,1.75,1.75,1.75},{1.5,1.75,2,2.25,2.5},{1.5,2,2.25,2.5,2.75},{1.5,2,2.5,2.75,3}};
    private static final double[][] BELAGAVI_HOME={{1,0,0,1},{1,1,1,1},{1.5,1,1,1.5},{2,1.5,1.25,2.5},{2.5,2,2,3},{3.5,2.5,2.5,3.5}}, BELAGAVI_SHOP={{1,0,0,0},{1,0,0,1},{1.5,1,1,1.5},{2,1.5,1.25,2.25},{2.25,2,1.75,2.75},{3.25,2.5,2.25,3.25}};
    private ByloRegional() { }

    static List<Use> uses(boolean belagavi,boolean commercial,BigDecimal area,BigDecimal road,boolean primary) {
        List<Use> uses=new ArrayList<>(); if(area.signum()<=0 || road.signum()<=0) return uses;
        if(!commercial) {
            uses.add(Use.HOUSE); if(belagavi || ge(road,9)) uses.add(Use.APARTMENTS);
            if(!belagavi && ge(road,9) && primary && (le(area,240)?ge(road,15):le(area,1000) && ge(road,18))) uses.add(Use.MIXED);
            return uses;
        }
        if(lt(road,9)) return uses;
        uses.add(Use.RETAIL); if(belagavi || ge(road,12) && ge(area,300)) uses.add(Use.OFFICE); uses.add(Use.RESTAURANT); uses.add(Use.MIXED);
        return uses;
    }
    /** The commercial items a mixed development may list here. */
    static List<Use> items(boolean belagavi,boolean commercial,BigDecimal area,BigDecimal road) {
        List<Use> items=new ArrayList<>(); if(!commercial) { items.add(Use.RETAIL); items.add(Use.OFFICE); return items; }
        for(Use use:uses(belagavi,true,area,road,true)) if(!use.home() && use!=Use.MIXED) items.add(use); return items;
    }

    /** `floor` is assessed for parking and null for dwellings; `parts` are a mixed development's. */
    static Result calculate(boolean belagavi,Use use,boolean primary,BigDecimal area,BigDecimal depth,BigDecimal width,BigDecimal road,BigDecimal height,BigDecimal line,BigDecimal floor,Homes homes,Map<Use,BigDecimal> parts,boolean residentialZone) {
        if(area.min(road).min(depth.min(width)).signum()<=0 || height.signum()<=0 || line.signum()<0) throw no("Enter positive dimensions, area, height and public road width.");
        if(!uses(belagavi,!use.home(),area,road,primary).contains(use)) throw no("The proposal requires separate plot and road-width review.");
        boolean mixed=use==Use.MIXED, home=use.home() || mixed && residentialZone; Map<Use,BigDecimal> list=mixed && parts!=null?parts:new EnumMap<>(Use.class);
        if(mixed) { BigDecimal sum=ZERO; for(BigDecimal part:list.values()) { if(part.signum()<0) throw no("Enter the floor area of at least one permitted commercial use."); sum=sum.add(part); } if(sum.signum()<=0) throw no("Enter the floor area of at least one permitted commercial use."); }
        else if(!use.home() && (floor==null || floor.signum()<=0)) throw no("Enter the floor area assessed for parking.");
        Result made=new Result();
        if(belagavi) {
            int byRoad=below(road,6,9,12,15), byArea=byRoad<2?band(area,150,300):band(area,150,300,450,750); double[][] table=home?BELAGAVI_HOME:BELAGAVI_SHOP; double[] d=table[band(depth,7,10,13,19,25)],w=table[band(width,7,10,13,19,25)];
            made.setbacks=gt(height,15)?tall(line,band(height,18,21,24,27,30,33,36,40,45,50),5,6,7,8,9,10,11,12,13,14,16):all(d[0],d[1],w[2],w[3]); made.setbacks[0]=made.setbacks[0].max(line);
            if(use==Use.APARTMENTS) made.spaces=apartments(new Homes(homes.small,homes.regular,ZERO));
            else if(mixed) { made.spaces=dwellings(new Homes(homes.small,homes.regular,ZERO)); for(Map.Entry<Use,BigDecimal> part:list.entrySet()) made.spaces=made.spaces.add(belagaviSpaces(part.getKey(),part.getValue())); }
            else if(!use.home()) made.spaces=belagaviSpaces(use,floor);
            made.far=n(BELAGAVI_FAR[byRoad][byArea]); if(!primary) made.far=made.far.add(n(.25)); made.coverage=n(75);
            made.bays=times(made.spaces==null?ZERO:made.spaces,18); made.reference="Belgaum Master Plan 2021 Revision II · Tables "+(gt(height,15)?3:2)+", 4 and 11"; return made;
        }
        if(gt(area,4000) || home && lt(road,9)) throw no("This workflow covers plots up to 4,000 m². Residential access below 9 m requires separate height and storey review.");
        int plot=band(area,250,500), access=below(road,9,12);
        made.coverage=n((home?new double[]{75,65,55}:new double[]{80,75,65})[plot]);
        made.far=n((home?primary?new double[]{1.75,2,2.5}:new double[]{2,2.5,2.75}:primary?new double[]{1.75,2.25,2.5}:new double[]{2,2.5,2.75})[Math.min(plot,access)]);
        BigDecimal front=le(depth,10)?n(1):times(depth,.12), rear=le(depth,7)?ZERO:le(depth,10)?n(.5):atLeast(times(depth,.08),1), left=le(width,7)?ZERO:le(width,10)?n(.75):atLeast(times(width,.08),1), right=le(width,10)?n(.75):atLeast(times(width,.08),1);
        boolean flats=use==Use.APARTMENTS;
        if(flats && (le(area,400) && gt(height,12) || gt(height,15) && (le(area,1000) || lt(road,12)))) throw no("The apartment proposal exceeds the height permitted for its plot and road band in Table 11-1(A).");
        if(flats) made.spaces=apartments(homes);
        else if(mixed) { made.spaces=dwellings(homes); for(Map.Entry<Use,BigDecimal> part:list.entrySet()) made.spaces=made.spaces.add(blocks(part.getValue(),part.getKey()==Use.RETAIL?75:50)); }
        else if(!use.home()) made.spaces=blocks(floor,use==Use.RETAIL?75:50);
        boolean own=flats && le(height,15);
        if(ge(height,15) && !own) made.setbacks=tall(line,band(height,18,21,24,27,30,35,40,45,50),6,7,8,9,10,11,12,13,14,16);
        else if(gt(height,12) && !own || flats && gt(area,1000)) made.setbacks=new BigDecimal[]{atLeast(front.max(line),4),atLeast(rear,4),atLeast(left,4),atLeast(right,4)};
        else made.setbacks=new BigDecimal[]{front.max(line),rear,left,right};
        made.bays=times(made.spaces==null?ZERO:made.spaces,13.75); made.reference="Hubballi–Dharwad Master Plan 2031 Revision II · Tables "+(own?"11-1(A)":gt(height,12)?"10-3 (as amended)":"10-1")+", 11-1, 11-3 and 11-10";
        if(plot==2 && access==2) made.premium=n(.25);
        return made;
    }
    private static BigDecimal[] tall(BigDecimal line,int band,double... setbacks) { BigDecimal[] in=four(n(setbacks[band])); in[0]=in[0].max(line); return in; }
    /** 100 m² is free; then one for each full rate and for a remainder over half of it. */
    private static BigDecimal belagaviSpaces(Use use,BigDecimal amount) { double rate=use==Use.RESTAURANT?50:75; return le(amount,100)?ZERO:blocks(amount.subtract(n(rate/2)),rate); }
    private static BigDecimal dwellings(Homes homes) { return homes.small.add(homes.regular).add(homes.other).signum()==0?ZERO:apartments(homes); }
    private static BigDecimal apartments(Homes homes) {
        if(homes.small.signum()<0 || homes.regular.signum()<0 || homes.other.signum()<0 || homes.small.add(homes.regular).add(homes.other).signum()==0 || !whole(homes.small) || !whole(homes.regular) || !whole(homes.other)) throw no("Enter whole dwelling counts and any confirmed parking spaces for the larger units.");
        return blocks(homes.small,2).add(homes.regular).add(homes.other);
    }
}

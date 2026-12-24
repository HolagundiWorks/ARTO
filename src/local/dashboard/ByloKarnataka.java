package local.dashboard;

import local.dashboard.ByloSite.Road;
import local.dashboard.ByloSite.Side;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static local.dashboard.ByloSite.*;
import static local.dashboard.Dec.*;

/** Karnataka outside any Local Planning Area: UDD 16 TTP 2023 (E), 19 May 2025. Ported from Bylo.Core. */
final class ByloKarnataka {
    static final String GAZETTE="UDD 16 TTP 2023 (E) · Karnataka Gazette, 19 May 2025";
    enum Use {
        DWELLING("Single dwelling"), DWELLINGS("Multiple dwellings"), GROUP("Group housing"), RETAIL("Retail / mercantile"), OFFICE("Private office"), PUBLIC_OFFICE("Public or semi-public office"), RESTAURANT("Restaurant"), HOTEL("Hotel or lodge"), STAR_HOTEL("Star hotel (up to 3 stars)"), HIGHER_STAR_HOTEL("Star hotel (above 3 stars)"), SCHOOL("Middle or high school"), COLLEGE("College or higher education"), PRIVATE_HOSPITAL("Private hospital"), PUBLIC_HOSPITAL("Public hospital"), NURSING_HOME("Nursing home / polyclinic"), ASSEMBLY("Assembly hall"), COMMUNITY("Community hall"), MARRIAGE("Marriage hall / Kalyana Mantapa"), STADIUM("Stadium or exhibition centre"), WAREHOUSE("Warehouse"), INDUSTRIAL("Industrial"), MIXED("Mixed development (dwellings with permitted uses)");
        final String label; Use(String label) { this.label=label; }
        /** What its parking is worked out from: one or two quantities, or none. */
        String[] parking() {
            switch(this) {
                case DWELLING: return new String[]{"Dwelling built-up area (m²)"};
                case DWELLINGS: case GROUP: case MIXED: return new String[]{"Dwellings 101–200 m²","Dwellings above 200 m²"};
                case HOTEL: case STAR_HOTEL: case HIGHER_STAR_HOTEL: return new String[]{"Guest rooms"};
                case SCHOOL: case COLLEGE: return new String[]{"Administrative and public service area (m²)","Auditorium seats"};
                case PRIVATE_HOSPITAL: case PUBLIC_HOSPITAL: case NURSING_HOME: return new String[]{"Beds"};
                case ASSEMBLY: case RESTAURANT: case STADIUM: return new String[]{"Seats"};
                case WAREHOUSE: return new String[0];
                default: return new String[]{"Area assessed for parking (m²)"};
            }
        }
    }
    static final class Court { final BigDecimal width,depth,wall; Court(BigDecimal width,BigDecimal depth,BigDecimal wall) { this.width=width; this.depth=depth; this.wall=wall; } }
    static final class Result { BigDecimal area,far,coverage,road=ZERO,heightLimit,envelope,cars; String storeys,parkingPlace,source; Side front; BigDecimal[] setbacks; final List<String> findings=new ArrayList<>(); }

    /** Up to this height: setback, then the road it needs. */
    private static final double[] HEIGHTS={18,21,24,27,30,35,40,45,50,55}, TALL_SETBACK={6,7,8,9,10,11,12,13,14,16}, TALL_ROAD={12,12,15,15,18,18,24,24,30,30};
    /** By plot area: front, other sides, FAR and road. */
    private static final double[][] INDUSTRY={{3,1.5,1.5,9},{3,2.5,1.5,9},{4.5,3,1.75,12},{8,4.5,1.75,12},{9,6,2,12},{10,8,2,12},{10,8,2.25,18},{10,8,2.5,18}};
    private ByloKarnataka() { }

    static Result calculate(Use use,BigDecimal northSouth,BigDecimal eastWest,BigDecimal height,List<Road> frontages,Side preferred,BigDecimal parking,BigDecimal more,boolean swap,Court court,BigDecimal surveyed,Map<Use,BigDecimal> parts,boolean residentialZone) {
        if(northSouth.signum()<=0 || eastWest.signum()<=0 || height.signum()<=0) throw no("Select a building use and enter positive dimensions and height.");
        List<Road> roads=widestFirst(frontages,preferred); boolean bad=roads.isEmpty() || !distinct(roads); for(Road road:roads) bad|=road.width.signum()<=0 || road.line.signum()<0;
        if(bad) throw no("Enter a positive road width for each applicable boundary and a non-negative building line.");
        Road primary=roads.get(0); BigDecimal width=primary.width; List<String> findings; Result made=new Result(); findings=made.findings; made.front=primary.side;
        if(preferred!=null && primary.side!=preferred) throw no("The preferred front must face a widest road.");
        if(roads.size()>1 && same(width,roads.get(1).width) && preferred==null) throw no("Select the primary front when the widest roads tie.");
        if(roads.size()>2 && same(roads.get(1).width,roads.get(2).width)) throw no("Confirm the two controlling frontages with the authority when secondary roads tie.");
        BigDecimal area=made.area=surveyed==null?northSouth.multiply(eastWest):surveyed; if(area.signum()<=0) throw no("Enter a positive surveyed net plot area.");
        boolean mixed=use==Use.MIXED, home=use==Use.DWELLING || use==Use.DWELLINGS || use==Use.GROUP || mixed && residentialZone, tall=ge(height,15), note=false;
        if(mixed) { BigDecimal sum=ZERO; if(parts!=null) for(Map.Entry<Use,BigDecimal> each:parts.entrySet()) { BigDecimal part=each.getValue(); Use item=each.getKey(); if(part.signum()<0 || item!=Use.RETAIL && item!=Use.OFFICE && item!=Use.RESTAURANT) throw no("Enter the quantity of at least one permitted commercial use."); sum=sum.add(part); } if(sum.signum()<=0) throw no("Enter the quantity of at least one permitted commercial use."); }
        BigDecimal[] in; String source="";
        if(court!=null) {
            if(use==Use.INDUSTRIAL || le(area,300) || court.wall.signum()<=0) throw no("Table 7 requires a non-industrial site over 300 m² and a positive courtyard wall height.");
            BigDecimal least=atLeast(times(court.wall.multiply(court.wall),.04),9);
            if(lt(court.width,2) || lt(court.depth,2) || court.width.multiply(court.depth).compareTo(least)<0) throw no("The open courtyard needs sides of at least 2 m and an area of at least "+fixed(least)+" m².");
            findings.add("Table 7 courtyard minimum: "+fixed(least)+" m². Keep it open for the full building height.");
        }
        if(use==Use.INDUSTRIAL) {
            int band=band(area,255,510,1020,2025,4050,8100,12200); double[] row=INDUSTRY[band]; in=all(row[0],row[1],row[1],row[1]); made.road=n(row[3]); source="Table 6 row "+(band+1);
            if(!tall) { made.far=n(row[2]); made.coverage=n(65); } else findings.add("Confirm FAR and coverage for high-rise industrial use. Table 6 expressly supplies the setback comparison.");
        } else if(tall) in=four(ZERO);
        else {
            boolean narrow=lt(width,9);
            if(gt(area,4000) && (eq(width,9) || !home && narrow)) throw no("Confirm the applicable setback row for a site over 4,000 m² at this road width.");
            if(home) {
                int band=band(area,100,150,300,500,4000)+1; double side=narrow?1:1.2, other=narrow?1:band==4?1.5:2.5;
                in=band==1?all(1.25,0,0,.75):band==2?all(1.25,1,0,.75):band==3?all(1.5,1,side,side):band==6?all(6,5,5,5):new BigDecimal[]{front(area,width,true),n(other),n(other),n(other)}; source="Table 4 row "+band;
            } else {
                int band=band(area,150,300,500,4000)+1; double other=band==3?1.5:narrow?2:2.5;
                in=band==1?all(1.5,0,0,0):band==2?all(2,0,1,1):band==5?all(6,5,5,5):new BigDecimal[]{front(area,width,false),n(other),n(other),n(other)}; source="Table 4A row "+band;
                if(gt(area,500) && (use==Use.SCHOOL || use==Use.COLLEGE || use==Use.PRIVATE_HOSPITAL || use==Use.PUBLIC_HOSPITAL || use==Use.NURSING_HOME || use==Use.WAREHOUSE)) { note=true; for(int i=0;i<4;i++) in[i]=atLeast(in[i],4.5); source+=" and note 1"; }
            }
            if(court!=null) { double least=le(area,500)?1:le(area,4000)?1.5:2.5; in[1]=in[2]=in[3]=n(note?Math.max(least,4.5):least); source+=" and Table 7"; }
            boolean low=narrow || home && le(area,150), basement=!narrow && gt(area,300); made.heightLimit=n(low?11.5:15);
            made.storeys=low?"Stilt + 3":basement?"Stilt + 4 or basement + ground + 3":"Stilt + 4"; made.parkingPlace=basement?"Basement or stilt":"Stilt";
            if(height.compareTo(made.heightLimit)>=0) findings.add("Proposed height must be below "+brief(made.heightLimit)+" m under "+source+".");
        }
        if(tall) {
            int band=band(height,HEIGHTS); boolean beyond=band==HEIGHTS.length; BigDecimal setback=beyond?blocks(height.subtract(n(55)),5).multiply(n(2)).add(n(16)):n(TALL_SETBACK[band]);
            if(beyond) findings.add("Confirm the minimum road width above 55 m. Table 5 row 11 specifies additional setbacks only."); else made.road=atLeast(made.road,TALL_ROAD[band]);
            for(int i=0;i<4;i++) in[i]=in[i].max(setback);
            source="Table 5 row "+(band+1)+(source.isEmpty()?"":" and "+source); findings.add("Confirm high-rise fire access and mechanical vertical circulation.");
        }
        double road=0,plot=0;
        switch(use) { case GROUP: plot=500; break; case HOTEL: road=12; plot=500; break; case STAR_HOTEL: road=15; plot=2000; break; case HIGHER_STAR_HOTEL: road=15; plot=4000; break; case SCHOOL: road=12; break; case COLLEGE: road=18; break; case NURSING_HOME: road=12; plot=1000; break; case COMMUNITY: road=12; plot=750; break; case MARRIAGE: road=18; plot=2000; break; default: break; }
        made.road=atLeast(made.road,road); if(road>0) source+=" and Table 9";
        if(width.compareTo(made.road)<0) findings.add("Road width is below the "+brief(made.road)+" m minimum.");
        if(lt(area,plot)) findings.add("Plot area is below the "+brief(n(plot))+" m² minimum for this use.");
        if(use==Use.SCHOOL || use==Use.COLLEGE) findings.add("Confirm the minimum plot area with the competent authority under Table 9.");
        if(use==Use.GROUP) findings.add("Group housing requires additional checks, including at least one-third of the taller block’s height between blocks.");
        if(mixed) findings.add(residentialZone?"Mixed development in a residential zone: setbacks follow the residential table. Confirm the permitted commercial items, FAR and coverage with the authority.":"Mixed development in a commercial zone: setbacks follow the commercial table. Confirm FAR and coverage with the authority.");
        if(gt(area,100)) findings.add("Check rainwater harvesting requirements under Regulation 16 and Annexure I.");
        if(swap && home && !tall && le(area,150)) { BigDecimal left=in[2]; in[2]=in[3]; in[3]=left; findings.add("Left and right swapped at the applicant's request, subject to approval under Table 4 note (i)."); }
        BigDecimal[] by=new BigDecimal[4]; Side front=primary.side; by[front.ordinal()]=in[0].max(primary.line); by[front.turn(1).ordinal()]=in[2]; by[front.turn(2).ordinal()]=in[1]; by[front.turn(3).ordinal()]=in[3];
        for(int i=1;i<roads.size();i++) {
            Road other=roads.get(i); int at=other.side.ordinal(); BigDecimal own=by[at];
            // The second frontage takes a front setback of its own; any further one keeps its side's.
            if(i==1) { own=in[0]; if(use!=Use.INDUSTRIAL && !tall) { own=front(area,other.width,home); if(note) own=atLeast(own,4.5); } }
            by[at]=own.max(other.line);
        }
        made.setbacks=by; BigDecimal[] room=inside(northSouth,eastWest,by); made.envelope=room[0].multiply(room[1]);
        if(court!=null) {
            if(!(court.width.compareTo(room[1])<0 && court.depth.compareTo(room[0])<0 || court.depth.compareTo(room[1])<0 && court.width.compareTo(room[0])<0)) throw no("The proposed courtyard does not fit inside the setback envelope.");
            made.envelope=made.envelope.subtract(court.width.multiply(court.depth)).max(ZERO);
        }
        if(made.envelope.signum()==0) findings.add("The required setbacks leave no rectangular building envelope.");
        if(mixed) { made.cars=ZERO; for(Map.Entry<Use,BigDecimal> part:parts.entrySet()) made.cars=made.cars.add(cars(part.getKey(),part.getValue(),null)); if(parking!=null || more!=null) made.cars=made.cars.add(cars(Use.DWELLINGS,parking==null?ZERO:parking,more==null?ZERO:more)); }
        else made.cars=cars(use,parking,more);
        made.source=source+" · Regulations 16–17, 21–22"; return made;
    }

    private static BigDecimal cars(Use use,BigDecimal amount,BigDecimal more) {
        if(amount!=null && amount.signum()<0 || more!=null && more.signum()<0) throw no("Parking inputs cannot be negative.");
        if(amount==null || use==Use.WAREHOUSE) return null;
        switch(use) {
            case DWELLING: return gt(amount,100)?n(1):ZERO;
            case DWELLINGS: case GROUP: return more==null?null:blocks(count(amount),2).add(count(more));
            case SCHOOL: case COLLEGE: return more==null?null:blocks(amount,70).add(blocks(count(more),120));
            case HOTEL: case STAR_HOTEL: case HIGHER_STAR_HOTEL: return blocks(count(amount),6);
            case PRIVATE_HOSPITAL: case NURSING_HOME: return blocks(count(amount),20);
            case PUBLIC_HOSPITAL: return blocks(count(amount),30);
            case ASSEMBLY: return blocks(count(amount),120);
            case RESTAURANT: return blocks(count(amount),60);
            case STADIUM: return blocks(count(amount),240);
            case MARRIAGE: case COMMUNITY: return blocks(amount,50);
            case PUBLIC_OFFICE: return blocks(amount,500);
            case INDUSTRIAL: return blocks(amount,400);
            default: return blocks(amount,300);
        }
    }
    private static BigDecimal count(BigDecimal value) { if(!whole(value)) throw no("Enter whole numbers for counts."); return value; }
    private static BigDecimal front(BigDecimal area,BigDecimal road,boolean home) {
        if(gt(area,4000)) { if(eq(road,9) || !home && lt(road,9)) throw no("Confirm the applicable frontage setback for a site over 4,000 m² at this road width."); return n(6); }
        double byRoad=lt(road,9)?home?2:2.5:le(road,18)?home?2.5:3:le(road,30)?home?3:4.5:6;
        return n(home?le(area,150)?1.25:le(area,300)?1.5:byRoad:le(area,150)?1.5:le(area,300)?2:byRoad);
    }
}

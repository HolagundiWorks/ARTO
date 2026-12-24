package local.dashboard;

import local.dashboard.ByloSite.Road;
import local.dashboard.ByloSite.Side;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static local.dashboard.ByloSite.*;
import static local.dashboard.Dec.*;

/** Kalaburagi Master Plan Revision III–2041, a draft. Ported from Bylo.Core. */
final class ByloKalaburagi {
    static final String PLAN="Kalaburagi Master Plan Revision III–2041 · Draft";
    enum Use {
        HOUSE("Single dwelling"), APARTMENTS("Apartments"), RETAIL("Retail / bank"), OFFICE("Office / IT"), RESTAURANT("Restaurant"), LODGING("Lodging"), PUBLIC("Public or semi-public building"), EDUCATION("Educational building"), GOVERNMENT_HOSPITAL("Government hospital"), HOSPITAL("Private hospital"), NURSING_HOME("Nursing home"), ASSEMBLY("Assembly or community hall"), INDUSTRIAL("Industrial building"), STORAGE("Storage building"), MIXED("Mixed development (dwellings with permitted uses)");
        final String label; Use(String label) { this.label=label; }
        /** What its parking is worked out from, or null. */
        String parking() { return this==HOUSE?null:this==APARTMENTS || this==MIXED?"Dwellings below 75 m²":"Floor area assessed for parking (m²)"; }
    }
    /** The road stretches of draft Table 17, with the building line from the centre of the road. */
    static final String[] STRETCHES={"Bangalore–Humnabad · Conurbation boundary to Ram Mandir Circle","Bangalore–Humnabad · Ram Mandir Circle to Venkatgiri Hotel","Bangalore–Humnabad · Venkatgiri Hotel to Overbridge","Bangalore–Humnabad · Overbridge to Godutai Nagar Swagat Kaman","Bangalore–Humnabad · Godutai Nagar Swagat Kaman to Jewargi Cross","Bangalore–Humnabad · Jewargi Cross to Sardar Vallabhbhai Patel Circle","Bangalore–Humnabad · Sardar Vallabhbhai Patel Circle to Jagat Circle","Bangalore–Humnabad · Jagat Circle to Humnabad Base","Sedam Road · Bangalore–Humnabad Road to conurbation limits","S.B. Temple Road · Sardar Vallabhbhai Patel Circle to Aland Circle","M.S.K. Mill Road · Jewargi Cross to M.S.K. Mill","M.S.K. Mill Road · M.S.K. Mill to Ring Road","M.S.K. Mill Road · Ring Road to Government Warehouse, Heerapur","M.S.K. Mill Road · Government Warehouse to conurbation limits","Old Jewargi Road · Ram Mandir to Mohan Lodge","Aland Road · Aland Circle to conurbation limits","Sulthanpur Road · Gunj Junction to Filterbed","Sulthanpur Road · Filterbed to conurbation limits","Sulthanpur Road · Filterbed to Sulthanpur","Sulthanpur Road · Filterbed to Ring Road","Darga Road · Jagat Circle to Humnabad Road","Basaveshwar Nagar Road · Sangtraswadi Cross to Ring Road","Azadapur Road · Darga Road to Azadapur","Bazar Road · Prakash Theater to National Chowk via Ganesh Mandir","Bazar Road · Tirandaza Talkies to Saraf Bazar Circle via Chappal Bazaar","Shahabazar Road · Aland Road Circle to Ring Road via Lal Hanuman Temple","Junge Brothers Road · Lalgiri Circle to Ring Road","Shahabad Road · RTO Circle to conurbation limits via Rajapur","Kusnoor Road · Ambedkar Hostel to Kusnoor Village","Kusnoor Road · Kusnoor Village to Outer Ring Road","S.B. College Road · S.B. Temple Road to Jewargi Cross","Tank Bund Road · Jagat Circle to Goa Hotel","PDA Engineering College Road · S.V.P. Circle to PDA Engineering College","PDA Engineering College Road · PDA Engineering College to Railway Station","Station Road · Railway Station to S.V.P. Circle","Hagaraga Road · National Chowk to Ring Road via KBN Darga","Hagaraga Road · Ring Road to conurbation limits","KBN College Road · Hagaraga Road to Ring Road","Udanoor Road · Jewargi Road to conurbation limits","Kesartagi Road · PDA Engineering College to conurbation limits","Jeelanabad Road · M.S.K. Mill to Ring Road","Rajapur Road · Government Polytechnic to Shahabad Road","Saw Mill Road · Prakash Theater to Aland Circle"};
    private static final double[] FROM_CENTRE={18,25.5,18,25.5,18,18,18,15,18,15,18,18,11.5,15,18,18,15,15,15,15,11.5,11.5,11.5,7.5,9,9,11.5,18,11.5,15,11.5,11.5,9,9,11.5,11.5,18,9,11.5,18,11.5,11.5,11.5};
    static BigDecimal fromCentre(int stretch) { return n(FROM_CENTRE[stretch]); }

    static final class Result { BigDecimal area,far,envelope,corridor,cars,service; Side front; BigDecimal[] setbacks; String farSource,setbackSource; final List<String> findings=new ArrayList<>(); }
    private static final double[] SHOP_FAR={2,2.25,2.5,2.6,2.75,3}, PUBLIC_FAR={1.5,1.75,2,2.25,2.5,3};
    private ByloKalaburagi() { }

    /** For a mixed development `parking` counts the dwellings below 75 m² and `large` those above, and `parts` are its commercial areas. */
    static Result calculate(Use use,BigDecimal northSouth,BigDecimal eastWest,BigDecimal height,List<Road> frontages,Side preferred,BigDecimal parking,BigDecimal large,BigDecimal surveyed,Map<Use,BigDecimal> parts,boolean residentialZone) {
        if(northSouth.signum()<=0 || eastWest.signum()<=0 || height.signum()<=0) throw no("Select a building use and enter positive dimensions and height.");
        List<Road> roads=widestFirst(frontages,preferred); boolean bad=roads.isEmpty() || !distinct(roads); for(Road road:roads) bad|=road.width.signum()<=0 || road.line.signum()<0;
        if(bad) throw no("Enter a positive existing width for each road frontage.");
        Road main=roads.get(0);
        if(preferred!=null && main.side!=preferred || roads.size()>1 && same(roads.get(1).width,main.width) && preferred==null) throw no("Select the primary frontage from the widest roads.");
        if(roads.size()>2 && same(roads.get(1).width,roads.get(2).width)) throw no("Ask the authority which second frontage controls where secondary road widths tie.");
        Result made=new Result(); made.area=surveyed==null?northSouth.multiply(eastWest):surveyed; made.front=main.side; BigDecimal area=made.area; if(area.signum()<=0) throw no("Enter a positive surveyed net plot area.");
        boolean mixed=use==Use.MIXED, home=use==Use.HOUSE || use==Use.APARTMENTS || mixed && residentialZone, industrial=use==Use.INDUSTRIAL || use==Use.STORAGE;
        boolean open=use==Use.PUBLIC || use==Use.EDUCATION || use==Use.GOVERNMENT_HOSPITAL || use==Use.HOSPITAL || use==Use.NURSING_HOME || use==Use.ASSEMBLY;
        if(mixed) { BigDecimal sum=ZERO; if(parts!=null) for(Map.Entry<Use,BigDecimal> each:parts.entrySet()) { BigDecimal part=each.getValue(); Use item=each.getKey(); if(part.signum()<0 || item!=Use.RETAIL && item!=Use.OFFICE && item!=Use.RESTAURANT && item!=Use.LODGING) throw no("Enter the floor area of at least one permitted commercial use."); sum=sum.add(part); } if(sum.signum()<=0) throw no("Enter the floor area of at least one permitted commercial use."); }
        BigDecimal[] site=dimensions(northSouth,eastWest,main.side); BigDecimal width=site[0],depth=site[1],front,rear,left,right; boolean tall=gt(height,15);
        if(industrial) {
            if(gt(area,6000) || gt(area,230) && le(area,231) || gt(area,500) && le(area,501) || gt(area,1000) && le(area,1001) || gt(area,2000) && le(area,2001)) throw no("The draft does not give an unambiguous Table 6 row for this industrial plot area.");
            double[] row=new double[][]{{1.5,1,1,9},{1.5,4.5,4.5,9},{1.25,4.5,4.5,12},{1.25,6,6,12},{1,6,6,12},{1,10,8,12}}[band(area,230,500,1000,2000,3000)];
            if(ge(main.width,row[3])) made.far=n(row[0]); else made.findings.add("Table 6 requires an existing road at least "+brief(n(row[3]))+" m wide for this industrial band.");
            if(use==Use.STORAGE) made.findings.add("Confirm the industrial classification of the storage proposal.");
            front=n(row[1]); rear=left=right=n(row[2]); made.farSource=made.setbackSource="Draft Table 6";
        } else {
            int bySite=home?band(area,250,1000,5000):band(area,250,500,750,1000,4000,6000); if(bySite==(home?3:6)) bySite=-1;
            int byRoad=home?band(main.width,9,12):new int[]{0,1,2,4,5}[band(main.width,9,12,15,18)], band=Math.min(bySite,byRoad);
            if(band>=0 && !(open && lt(main.width,9))) made.far=home?n(2+band*.5):n((open?PUBLIC_FAR:SHOP_FAR)[band]);
            made.farSource=home?"Draft Table 4(a)":open?"Draft Table 4(c)":"Draft Table 4(b)";
            if(made.far==null) made.findings.add(bySite<0?"Development-plan FAR requires separate review at this plot area.":"Confirm FAR for public or institutional use on a road narrower than 9 m.");
            else if(band<bySite) made.findings.add("FAR reduced to the existing road-width band under the Table 4 notes.");
            if(mixed) made.findings.add(residentialZone?"Mixed development in a residential zone: residential FAR applies. Confirm the permitted commercial items with KUDA.":"Mixed development in a commercial zone: commercial FAR applies.");
            if(eq(height,15)) throw no("Draft Tables 2 and 3 omit exactly 15.00 m. Confirm the setback band with the authority.");
            if(tall) { front=rear=left=right=n(new double[]{6,7,8,9,10,11,12,13,15,16}[band(height,18,21,24,27,30,35,40,45,50)]); made.setbackSource="Draft Table 3"; made.findings.add("Confirm high-rise clearances and applicable fire, airport and utility approvals."); }
            else {
                front=front(depth,open); rear=open?le(depth,9)?n(1):times(depth,.12):le(depth,9)?n(.75):times(depth,.08).min(n(4));
                left=open?le(width,9)?ZERO:times(width,.12):atLeast(times(width,.08),1); right=open?le(width,9)?n(1):times(width,.12):left; made.setbackSource=open?"Draft Table 2(b)":"Draft Table 2(a)";
            }
        }
        BigDecimal[] in=new BigDecimal[4]; in[main.side.ordinal()]=front; in[main.side.turn(1).ordinal()]=left; in[main.side.turn(2).ordinal()]=rear; in[main.side.turn(3).ordinal()]=right;
        for(int i=0;i<roads.size();i++) {
            Road road=roads.get(i); int at=road.side.ordinal();
            in[at]=(i>1?in[at]:industrial || tall?front:front(dimensions(northSouth,eastWest,road.side)[1],open)).max(road.line);
        }
        made.setbacks=in; BigDecimal[] room=inside(northSouth,eastWest,in); made.envelope=room[0].multiply(room[1]);
        if(made.envelope.signum()==0) made.findings.add("Required setbacks leave no rectangular building envelope.");
        if((use==Use.LODGING || use==Use.NURSING_HOME) && (lt(area,500) || lt(main.width,12))) made.findings.add("Draft Table 1 requires at least 500 m² of plot area and a 12 m road for ordinary lodging or nursing homes.");
        if(use==Use.EDUCATION || use==Use.ASSEMBLY) made.findings.add("Confirm the occupancy subtype, minimum plot area and minimum road width under Draft Table 1.");
        made.corridor=n(mixed?2:home?1:use==Use.GOVERNMENT_HOSPITAL?2.4:industrial || use==Use.PUBLIC?1.5:2);
        if(mixed) {
            if(parking!=null && (parking.signum()<0 || !whole(parking)) || large!=null && (large.signum()<0 || !whole(large))) throw no("Enter whole dwelling counts.");
            made.cars=(parking==null?ZERO:blocks(parking,2)).add(large==null?ZERO:large); for(Map.Entry<Use,BigDecimal> part:parts.entrySet()) made.cars=made.cars.add(blocks(part.getValue(),part.getKey()==Use.RESTAURANT || part.getKey()==Use.LODGING?100:75));
        } else park(made,use,parking,large);
        return made;
    }
    private static BigDecimal front(BigDecimal depth,boolean open) { return open?le(depth,9)?n(1.25):times(depth,.15):le(depth,9)?n(1):times(depth,.12).min(n(6)); }
    private static void park(Result made,Use use,BigDecimal amount,BigDecimal large) {
        if(amount!=null && amount.signum()<0 || large!=null && large.signum()<0) throw no("Parking inputs must be non-negative.");
        if(amount==null || use==Use.HOUSE) return;
        if(use==Use.APARTMENTS) { if(large==null) return; if(!whole(amount) || !whole(large)) throw no("Enter whole dwelling counts."); made.cars=blocks(amount,2).add(large); return; }
        double rate; switch(use) { case EDUCATION: rate=175; break; case HOSPITAL: case GOVERNMENT_HOSPITAL: rate=125; break; case ASSEMBLY: rate=50; break; case RETAIL: case OFFICE: case NURSING_HOME: rate=75; break; default: rate=100; }
        made.cars=use==Use.RETAIL && le(amount,10)?ZERO:blocks(amount,rate); if(use==Use.INDUSTRIAL || use==Use.STORAGE) made.service=blocks(amount,1000);
    }
}

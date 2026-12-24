package local.dashboard;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static local.dashboard.ByloSite.*;
import static local.dashboard.Dec.*;

/** Hampi Local Planning Area Master Plan, Part B: Tables 4, 5, 7, 14 and 15. Ported from Bylo.Core. */
final class ByloHampi {
    enum Area {
        CORE("Core zone"), SETTLEMENT("Buffer or peripheral settlement"), KONDANAYAKANAHALLI("Kondanayakanahalli–Malapanagudi development area"), HOSA_MALAPANAGUDI("Hosa Malapanagudi–Galemmanagudi development area"), AGRICULTURE("Agricultural zone"), TOURISM("Designated tourism hub");
        final String label; Area(String label) { this.label=label; }
    }
    enum Land {
        RESIDENTIAL("Residential"), COMMERCIAL("Commercial"), INSTITUTIONAL("Public or institutional"), UTILITY("Public utility"), TRANSPORT("Transport"), OPEN("Park or open space"), RESTRICTED("Monument, heritage, industrial or other restricted land");
        final String label; Land(String label) { this.label=label; }
    }
    enum Control {
        ORDINARY("Outside mapped special controls"), REGULATED("Monument regulated area"), PROHIBITED("Monument prohibited area"), HERITAGE("Heritage precinct, river buffer or eco-sensitive area"), UNCONFIRMED("Parcel status unconfirmed");
        final String label; Control(String label) { this.label=label; }
    }
    enum RoadClass {
        OTHER("Other or unlisted public road",0), RURAL_HIGHWAY("State highway · rural",40), RURAL_MAJOR("Major district road · rural",25), RURAL_OTHER("Other district road · rural",15), VILLAGE("Village road",12.5), URBAN_HIGHWAY("State highway · urban",21), URBAN_MAJOR("Major district road · urban",13);
        final String label; private final double line; RoadClass(String label,double line) { this.label=label; this.line=line; }
        /** From the road's centreline, or null. */
        BigDecimal line() { return line==0?null:n(line); }
    }
    enum Group { RESIDENTIAL, COMMERCIAL, PUBLIC }

    static final class Building {
        final String name; final Group group; double corridor=1.5,divisor,least,footprint; String parking; boolean dwellings,hospital,mixed;
        Building(String name,Group group) { this.name=name; this.group=group; }
        Building corridor(double width) { corridor=width; return this; }
        Building parking(String basis,double divisor) { parking=basis; this.divisor=divisor; return this; }
        Building least(double plot) { least=plot; return this; }
    }

    static final String[] VILLAGES={"Anegundi","Anjanahalli","Basavanadurga","Bukkasagara","Chikkarampura","Danapura","Gudiobalapura","Hampi","Hanumanahalli","Kaddirampura","Kalagatta","Kamalapura","Kondanayakanahalli","Krishnapura (Gangavati)","Krishnapura (Hospet)","Lakshmipura","Malapanagudi","Mallapura","Nagenahalli","Nimbapura","Ramadurga","Rampura","Rangapura","Sanapura","Singanagunda","Singanathanahalli","Thirumalapura","Venkatapura","Virupapuragudda"};

    private static final String ADMIN="Administrative and public-service carpet area (m²)";
    private static Building home(String name) { return new Building(name,Group.RESIDENTIAL).corridor(1); }
    private static Building trade(String name) { return new Building(name,Group.COMMERCIAL).corridor(2); }
    private static Building open(String name) { return new Building(name,Group.PUBLIC); }
    private static final Building DWELLING=home("Dwelling"), FLATS=home("Multi-family dwellings").parking("Dwellings with 75–150 m² carpet area",0), OLD_AGE=open("Old-age home"), HOSTEL=open("Educational hostel").parking("Hostel rooms",15), ORPHANAGE=open("Orphanage"), MIXED=trade("Mixed development (shop with dwellings)").parking("Shop carpet area (m²)",100), HOSPITAL=open("Government hospital").corridor(2.4).parking("Beds",15), KIOSK=open("Kiosk");
    static { FLATS.dwellings=true; MIXED.dwellings=true; MIXED.mixed=true; HOSPITAL.hospital=true; KIOSK.footprint=15; }
    private static final List<Building> RESIDENTIAL=Arrays.asList(DWELLING,FLATS,OLD_AGE,HOSTEL,ORPHANAGE,open("Anganwadi").corridor(2),open("Nursery school").least(500).corridor(2).parking(ADMIN,200),open("Lower primary school").least(1000).corridor(2).parking(ADMIN,200),new Building("Milk booth",Group.COMMERCIAL),new Building("Telephone booth",Group.COMMERCIAL));
    private static final List<Building> COMMERCIAL=Arrays.asList(trade("Shop").parking("Shop carpet area (m²)",100),trade("Service establishment"),trade("Office").parking("Office floor area (m²)",100),trade("Bank"),trade("Hostel").parking("Hostel rooms",15),trade("Restaurant or canteen").parking("Restaurant floor area (m²)",75),trade("Computer training centre"));
    private static final Building HOTEL=trade("Hotel").parking("Guest rooms",8), INTERPRETATION=open("Interpretation centre");
    private static final List<Building> INSTITUTIONAL=Arrays.asList(open("Government or institutional office").corridor(2).parking("Office carpet area (m²)",150),open("Educational institution").corridor(2).parking(ADMIN,200),HOSPITAL,open("Library or reading room"),open("Place of worship").corridor(2),open("Cultural institution"),open("Essential staff quarters"),OLD_AGE,HOSTEL,ORPHANAGE);
    private static final List<Building> UTILITY=Arrays.asList(open("Water supply installation"),open("Sanitation installation"),open("Electrical substation")), TRANSPORT=Arrays.asList(open("Bus station or depot"),open("Bus shelter"),KIOSK), OPEN=Arrays.asList(open("Public toilet"),KIOSK);

    private ByloHampi() { }

    static List<Area> areas(String village) {
        if("Kondanayakanahalli".equals(village)) return Arrays.asList(Area.KONDANAYAKANAHALLI);
        if("Malapanagudi".equals(village)) return Arrays.asList(Area.KONDANAYAKANAHALLI,Area.HOSA_MALAPANAGUDI,Area.SETTLEMENT,Area.AGRICULTURE,Area.TOURISM);
        if("Hampi".equals(village) || "Anegundi".equals(village) || "Kaddirampura".equals(village) || "Kamalapura".equals(village)) return Arrays.asList(Area.CORE,Area.SETTLEMENT,Area.AGRICULTURE,Area.TOURISM);
        return Arrays.asList(VILLAGES).contains(village)?Arrays.asList(Area.SETTLEMENT,Area.AGRICULTURE,Area.TOURISM):new ArrayList<>();
    }

    static List<Building> eligible(String village,Area area,Land land,Control control,BigDecimal plot,BigDecimal settlement,BigDecimal monument) {
        List<Building> fit=new ArrayList<>();
        if(!areas(village).contains(area) || plot.signum()<=0 || control!=Control.ORDINARY && control!=Control.REGULATED || control==Control.REGULATED && (monument==null || monument.signum()<=0)) return fit;
        List<Building> uses=new ArrayList<>();
        if(area==Area.SETTLEMENT && land==Land.RESIDENTIAL && settlement!=null && settlement.signum()>=0 && le(settlement,100)) uses.add(DWELLING);
        if((area==Area.KONDANAYAKANAHALLI || area==Area.HOSA_MALAPANAGUDI) && land==Land.RESIDENTIAL) uses.add(DWELLING);
        if(area==Area.CORE) uses.addAll(core(village,land));
        for(Building use:uses) if(ge(plot,use.least)) fit.add(use);
        return fit;
    }
    private static List<Building> core(String village,Land land) {
        boolean town="Kamalapura".equals(village), hampi="Hampi".equals(village); List<Building> uses=new ArrayList<>();
        switch(land) {
            case RESIDENTIAL: uses.addAll(RESIDENTIAL); break;
            case COMMERCIAL: if(hampi) break; uses.addAll(COMMERCIAL); uses.add(MIXED); uses.addAll(RESIDENTIAL); if(town) uses.add(HOTEL); break;
            case INSTITUTIONAL: if(hampi) break; uses.addAll(INSTITUTIONAL); if(town) uses.add(INTERPRETATION); break;
            case UTILITY: if(town) uses.addAll(UTILITY); break;
            case TRANSPORT: uses.addAll(TRANSPORT); break;
            case OPEN: uses.addAll(OPEN); break;
            default: break;
        }
        return uses;
    }

    private static final double[][] FRONT_REAR={{1,0,1,0,1.5,0},{1,1,1.5,0,1.5,1.5},{1,1,1.5,1,2,1.5},{1.5,1,2,1.5,2.5,1.5},{2,1.5,3,2.5,3,2},{2.5,2,3.5,3,4,3}};
    private static final double[][] LEFT_RIGHT={{0,1,0,0,0,1},{1,1,0,1,1,1.5},{1,1,1,1.5,1.5,1.75},{1.5,2,1.5,2,1.75,2.5},{2,3,2,2.5,2.5,3},{2.5,3,2.5,3,3,4}};
    /** By plot band, then building group: coverage, FAR and the road width to be exceeded. */
    private static final double[][][] LIMITS={{{80,1.5,0},{80,1.25,9},{60,1.25,0}},{{70,1.4,9},{70,1.3,9},{60,1.25,9}},{{65,1.3,12},{60,1.4,9},{55,1.1,9}},{{60,1.2,12},{55,1.45,9},{55,1.1,12}},{{60,1.1,12},{50,1.5,12},{50,1,12}}};

    static final class Limits {
        /** Null where the authority has to decide. */
        BigDecimal far; BigDecimal coverage,height,threshold; int storeys;
    }
    static Limits limits(Building use,Area area,BigDecimal plot,BigDecimal road,BigDecimal monument) {
        if(plot.signum()<=0 || road.signum()<=0) throw no("Enter a positive plot area and road width.");
        int band=band(plot,240,500,750,1000), column=use.group.ordinal(); double[] row=LIMITS[band][column]; boolean kondana=area==Area.KONDANAYAKANAHALLI;
        Limits made=new Limits(); made.coverage=n(row[0]); made.far=n(row[1]); made.threshold=n(row[2]); made.height=n(kondana?15:8); made.storeys=area==Area.CORE?0:kondana?4:2;
        if(area!=Area.CORE) made.far=n(kondana?2:1.5);
        else if(use.group!=Group.RESIDENTIAL && le(road,row[2])) {
            double only=0; int kinds=0;
            for(int i=0;i<=band;i++) if(gt(road,LIMITS[i][column][2]) && (kinds==0 || LIMITS[i][column][1]!=only)) { only=LIMITS[i][column][1]; kinds++; }
            made.far=kinds==1?n(Math.min(row[1],only)):null;
        }
        if(monument!=null) { made.height=monument.min(n(8)); made.storeys=2; }
        return made;
    }
    /** Front, rear, left, right. */
    static BigDecimal[] setbacks(Group group,BigDecimal depth,BigDecimal width,boolean garage) {
        if(depth.signum()<=0 || width.signum()<=0) throw no("Enter positive site dimensions.");
        double[] d=FRONT_REAR[band(depth,6,9,12,18,24)],w=LEFT_RIGHT[band(width,6,9,12,18,24)]; int c=group.ordinal()*2;
        return all(d[c],d[c+1],w[c],garage?Math.max(w[c+1],3):w[c+1]);
    }

    /** Spaces, their area and that for two-wheelers. */
    static BigDecimal[] mixed(BigDecimal shop,BigDecimal office,BigDecimal restaurant,BigDecimal dwellings,BigDecimal large) {
        if(shop.signum()<0 || office.signum()<0 || restaurant.signum()<0 || dwellings.signum()<0 || large.signum()<0 || !whole(dwellings) || !whole(large)) throw no("Enter valid floor areas and whole counts for dwellings.");
        if(shop.add(office).add(restaurant).signum()<=0) throw no("Enter the floor area of at least one permitted commercial use.");
        return bays((le(shop,100)?ZERO:blocks(shop,100)).add(blocks(office,100)).add(blocks(restaurant,75)).add(blocks(dwellings,2)).add(large));
    }
    static BigDecimal[] parking(Building use,BigDecimal amount,BigDecimal large) {
        if(use.parking==null) return null;
        boolean counted=use.dwellings || use.parking.equals("Beds") || use.parking.equals("Guest rooms") || use.parking.equals("Hostel rooms");
        if(amount.signum()<0 || large.signum()<0 || counted && !whole(amount) || use.dwellings && !whole(large)) throw no("Enter valid parking quantities and whole counts for dwellings, beds or rooms.");
        BigDecimal spaces=use.dwellings?blocks(amount,2).add(large):use.name.equals("Shop") && le(amount,100)?ZERO:blocks(amount,use.divisor);
        return bays(use.hospital?atLeast(spaces,15):spaces);
    }
    private static BigDecimal[] bays(BigDecimal spaces) { BigDecimal area=times(spaces,13.75); return new BigDecimal[]{spaces,area,times(area,.25)}; }
}

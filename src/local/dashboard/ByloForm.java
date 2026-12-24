package local.dashboard;

import local.dashboard.ByloSite.Net;
import local.dashboard.ByloSite.Road;
import local.dashboard.ByloSite.Side;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static local.dashboard.ByloSite.*;
import static local.dashboard.Dec.*;

/**
 * The questions BYLO Calc asks for each planning authority and what it answers, over values as they were typed.
 * Nothing here needs a phone, so all of it is tested on the PC. Wording follows BYLO Calc for Windows.
 */
final class ByloForm {
    enum Kind { LENGTH, AREA, COUNT, NUMBER, CHOICE, CHECK, TEXT }

    static final class Field {
        final String key,label,group; final Kind kind; final boolean needed; final String[] options; String hint="";
        Field(String key,String label,String group,Kind kind,boolean needed,String... options) { this.key=key; this.label=label; this.group=group; this.kind=kind; this.needed=needed; this.options=options; }
        boolean figure() { return kind==Kind.LENGTH || kind==Kind.AREA || kind==Kind.COUNT || kind==Kind.NUMBER; }
        String unit() { return kind==Kind.LENGTH?"m":kind==Kind.AREA?"m²":""; }
    }
    static final class Row {
        final String group,label,value; final boolean warn;
        Row(String group,String label,String value,boolean warn) { this.group=group; this.label=label; this.value=value; this.warn=warn; }
    }
    static final class Answer {
        final List<Row> rows=new ArrayList<>(); final List<String> notes=new ArrayList<>();
        /** What stands in the way of an answer, and the field it is about; both null if there is one. */
        String problem,key;
        /** The plot after its road cuts and the setbacks inside it, north, east, south, west. */
        Net site; BigDecimal[] setbacks; Side front; final BigDecimal[] roads=new BigDecimal[4];
        boolean ready() { return problem==null; }
    }
    static final class Authority {
        final String id,name,scope,rules; final String[][] links;
        Authority(String id,String name,String rules,String scope,String[]... links) { this.id=id; this.name=name; this.rules=rules; this.scope=scope; this.links=links; }
        private boolean compass() { return id.equals("hospet") || id.equals("kalaburagi") || id.equals("karnataka"); }
        private boolean regional() { return id.equals("belagavi") || id.equals("hubballi-dharwad"); }
        private ByloCity.Plan city() {
            switch(id) { case "mysuru": return ByloCity.Plan.MYSURU; case "mangaluru": return ByloCity.Plan.MANGALURU; case "tumakuru": return ByloCity.Plan.TUMAKURU; case "bidar": return ByloCity.Plan.BIDAR; case "karwar": return ByloCity.Plan.KARWAR; case "gadag-betageri": return ByloCity.Plan.GADAG; case "ballari": return ByloCity.Plan.BALLARI; case "vijayapura": return ByloCity.Plan.VIJAYAPURA; default: return null; }
        }
    }

    private static final String DWELLING="One dwelling on a rectangular plot with one public frontage, mapped residential and outside special controls. Verify local amendments and site controls with the authority.";
    private static final String MAY="https://egazette.servantsofknowledge.in/details/in.gazette.karnataka_eo.2026-05-22.10356/";
    static final List<Authority> AUTHORITIES=Arrays.asList(
        new Authority("hospet","Hospet","Hospet Master Plan (Revision 1) · Tables 1–3, 11, 12, 14 and 18","Preliminary assessment. Confirm applicable amendments and site-specific rules with HUDA.",link("Master Plan, Annexure II","https://indiapropertyregister.com/files/plans/7f073dc0cbcb0fbee5777ddde005fff396c049231e7f3f84dbf21791b5345d58.pdf#page=26"),link("Zoning amendment, 22 May 2026",MAY)),
        new Authority("hampi","Hampi","Hampi Local Planning Area Master Plan, Part B","Preliminary screening. Confirm the parcel classification and proposal with HWHAMA before filing.",link("Official parcel maps","https://hwhama.tpa.gov.in/en/LPAM"),link("Zonal regulations","https://hwhama.tpa.gov.in/en/node/118")),
        new Authority("bbmp","BBMP (Bengaluru)","RMP 2015 with the January and October 2026 Gazettes","Preliminary screening of rectangular plots up to 4,000 m². Confirm survey classification, special restrictions and parking layout with the city corporation before filing.",link("RMP 2015","https://site.bbmp.gov.in/documents/Zoning_Regulations_RMP2015f.pdf"),link("January 2026 Gazette","https://egazette.servantsofknowledge.in/details/in.gazette.karnataka_eo.2026-01-05.9676/"),link("October 2026 Gazette","https://egazette.servantsofknowledge.in/details/in.gazette.karnataka_eo.2026-10-17.12631/"),link("Building byelaws 2003","https://site.bbmp.gov.in/documents/BBMP%20Building%20Bye-Laws%202003.pdf")),
        new Authority("belagavi","Belagavi","Belgaum Master Plan 2021 Revision II","Preliminary screening. Check the mapped plot and any applicable amendments with the authority.",link("Authority zoning sources","https://belagavi.uda.gov.in/en/zonal-regulation"),link("Karnataka zoning amendments",MAY)),
        new Authority("hubballi-dharwad","Hubballi–Dharwad","Hubballi–Dharwad Master Plan 2031 Revision II","Preliminary screening. Check the mapped plot and any applicable amendments with the authority.",link("Authority zoning sources","https://hubballi-dharwad.uda.gov.in/en/planning"),link("Karnataka zoning amendments",MAY)),
        new Authority("kalaburagi","Kalaburagi · Draft 2041",ByloKalaburagi.PLAN,"Draft 2041 screening for standard rectangular sites. Confirm the applicable approved rules and mapped use with KUDA before submission.",link("Draft zoning regulations 2041","https://kalaburagi.uda.gov.in/sites/kalaburagi.uda.gov.in/files/DRAFT%20ZR%20BOOK%20%28revision-3%202041%29.pdf"),link("KUDA land-use maps and plan status","https://kalaburagi.uda.gov.in/en/master-plan")),
        new Authority("mysuru","Mysuru–Nanjangud","Mysuru–Nanjangud Master Plan II 2031 · Tables 5-1, 5-2, 6-1 and 7-1",DWELLING,link("Master Plan II 2031","https://www.biltraxmedia.com/wp-content/uploads/2019/08/DCR_Mysore_2031-1.pdf")),
        new Authority("mangaluru","Mangaluru","Mangaluru Zonal Regulations · Tables 1, 3, 4, 7 and 8",DWELLING,link("Zonal Regulations","https://mangaluru.uda.gov.in/sites/mangaluru.uda.gov.in/files/new%20ZR%20manglore.pdf")),
        new Authority("tumakuru","Tumakuru","Tumakuru Master Plan Revision II · Tables 2–4 and 8",DWELLING,link("Master Plan Revision II","https://tumakuru.uda.gov.in/sites/tumakuru.uda.gov.in/files/Tumkur%20ZR.pdf")),
        new Authority("bidar","Bidar","Bidar Master Plan R1 2021 · Tables 1–3",DWELLING,link("Final Master Plan R1 2021","https://bidar.uda.gov.in/sites/bidar.uda.gov.in/files/BUDA%20ZR%20%2846-102%29_11zon%20%281%29.pdf")),
        new Authority("karwar","Karwar","Karwar Master Plan 2021 Revision I · Tables II–IV",DWELLING,link("Master Plan 2021 Revision I","https://indiapropertyregister.com/files/plans/e604a3d9a21a6c0efe442e564c384d46264e93a5f39cee7da117a17ff8d55a07.pdf")),
        new Authority("gadag-betageri","Gadag–Betageri","Gadag–Betageri Zonal Regulations · Tables 3–6",DWELLING,link("Zoning book","https://gadag-betageri.uda.gov.in/sites/gadag-betageri.uda.gov.in/files/ZONAL%20REGULATIONGADAG_compressed.pdf")),
        new Authority("ballari","Ballari (Bellary)","Ballari Master Plan 2021 · Tables 2–4",DWELLING,link("Zoning books","https://bellary.uda.gov.in/en/zonal-regulation")),
        new Authority("vijayapura","Vijayapura (Bijapur)","Vijayapura Master Plan 2031 Revision II · Tables 2, 3 and 4.1",DWELLING,link("Final Master Plan 2031","https://vijayapura.uda.gov.in/sites/vijayapura.uda.gov.in/files/ZR%202031.pdf")),
        new Authority("karnataka","Karnataka · outside Local Planning Areas",ByloKarnataka.GAZETTE,"Preliminary screening for standard rectangular sites outside declared Local Planning Areas. Confirm site-specific rules with the local authority.",link("Government notifications","https://mangaluru.adtcp.gov.in/en/government-notifications")));
    private static String[] link(String name,String url) { return new String[]{name,url}; }

    static final String[] HOSPET_DOCUMENTS={"As Built Drawings","Form-3 (Current Year)","Property Tax Register Extract","Sale Deed / Title Deed / Gift Deed","HUDA Approved Layout Copy","Khata documents from 1975 onwards (if the layout copy is unavailable)","Encumbrance Certificate (Till Date)","Aadhaar cards for all partners","Power of Attorney (if applicable)","Partnership Deed (if applicable)"};
    /** Result groups in the order they are shown. */
    static final String[] GROUPS={"FAR and coverage","Setbacks and building lines","Parking","Corridor width","Solar water heating","Site and proposal checks","Deviation comparison"};
    static final String PROJECT="Project", PLOT="Plot", ROADS="Roads", BUILDING="Building", MORE="More checks";
    private static final String CONFIRM="Confirm the plot is mapped residential and free of special controls before screening.";

    static Authority authority(String id) { for(Authority one:AUTHORITIES) if(one.id.equals(id)) return one; return null; }

    /** Hospet's building uses: site rules, parking, corridor width and what parking is worked out from. */
    private static final class HospetUse {
        final String label,basis; final ByloHospet.Use site; final ByloHospet.Parking parking; final double corridor;
        HospetUse(String label,ByloHospet.Use site,ByloHospet.Parking parking,double corridor,String basis) { this.label=label; this.site=site; this.parking=parking; this.corridor=corridor; this.basis=basis; }
    }
    private static final String HOMES="Dwellings of 75–150 m² carpet area", LARGE="Dwellings over 150 m² carpet area", CARPET="Carpet area (m²)";
    private static final HospetUse[] HOSPET={
        new HospetUse("Residential · multi-family",ByloHospet.Use.RESIDENTIAL,ByloHospet.Parking.MULTIFAMILY,1,HOMES), new HospetUse("Residential · single dwelling",ByloHospet.Use.RESIDENTIAL,null,1,null),
        new HospetUse("Commercial · retail",ByloHospet.Use.COMMERCIAL,ByloHospet.Parking.RETAIL,2,CARPET), new HospetUse("Commercial · shop (100 m² exception)",ByloHospet.Use.COMMERCIAL,ByloHospet.Parking.SHOP,2,CARPET),
        new HospetUse("Mixed · commercial with dwellings",ByloHospet.Use.COMMERCIAL,ByloHospet.Parking.MIXED,2,null), new HospetUse("Commercial · office",ByloHospet.Use.COMMERCIAL,ByloHospet.Parking.OFFICE,2,"Floor area (m²)"),
        new HospetUse("Commercial · restaurant",ByloHospet.Use.COMMERCIAL,ByloHospet.Parking.RESTAURANT,2,"Floor area (m²)"), new HospetUse("Commercial · lodge or tourist home",ByloHospet.Use.COMMERCIAL,ByloHospet.Parking.LODGING,2,"Guest rooms"),
        new HospetUse("Commercial · nursing home",ByloHospet.Use.COMMERCIAL,ByloHospet.Parking.NURSING_HOME,2,"Beds"), new HospetUse("Commercial · cinema or auditorium",ByloHospet.Use.COMMERCIAL,ByloHospet.Parking.ASSEMBLY,2,"Seats"),
        new HospetUse("Public · assembly or auditorium",ByloHospet.Use.PUBLIC,ByloHospet.Parking.ASSEMBLY,2,"Seats"), new HospetUse("Public · Kalyana Mantapa",ByloHospet.Use.PUBLIC,ByloHospet.Parking.KALYANA_MANTAPA,2,"Auditorium floor area (m²)"),
        new HospetUse("Public · government office",ByloHospet.Use.PUBLIC,ByloHospet.Parking.GOVERNMENT,2,CARPET), new HospetUse("Public · government hospital",ByloHospet.Use.PUBLIC,ByloHospet.Parking.HOSPITAL,2.4,"Beds"),
        new HospetUse("Public · educational",ByloHospet.Use.PUBLIC,ByloHospet.Parking.EDUCATIONAL,2,"Administrative and public-service carpet area (m²)"), new HospetUse("Public · hostel",ByloHospet.Use.PUBLIC,ByloHospet.Parking.HOSTEL,1.5,"Rooms"),
        new HospetUse("Public · other, transport or utility",ByloHospet.Use.PUBLIC,null,1.5,null), new HospetUse("Hospital · non-government",null,ByloHospet.Parking.HOSPITAL,1.5,"Beds"),
        new HospetUse("Industrial",null,ByloHospet.Parking.INDUSTRIAL,1.5,CARPET), new HospetUse("Storage",null,ByloHospet.Parking.STORAGE,1.5,"Area (m²)"),
        new HospetUse("Mixed · residential with permitted shops or offices",ByloHospet.Use.RESIDENTIAL,ByloHospet.Parking.MIXED,2,null)};

    /** Solar water heating by occupancy: what is counted and how much of it makes one step. */
    private static final String[] SOLAR={"Restaurant","Lodging","Hostel or guest house","Industrial canteen","Hospital or nursing home","Community, marriage or convention hall","Recreational club","Single dwelling","Multifamily dwelling"}, SOLAR_BASIS={"Seating or serving area (m²)","Guest rooms","Beds or design occupants","Workers","Beds","Floor area (m²)","Floor area (m²)","Dwelling floor area (m²)","Dwelling units"};
    private static final double[] SOLAR_STEP={40,3,6,50,4,30,100,0,5};

    private static final class Problem extends IllegalArgumentException { final String key; Problem(String key,String why) { super(why); this.key=key; } }

    private final Map<String,String> values; private final Authority at; private final List<Field> fields=new ArrayList<>();
    private ByloForm(Map<String,String> values) { this.values=values; at=authority(text("authority")); ask(); }

    /** The questions that apply to these values, in order. */
    static List<Field> fields(Map<String,String> values) { return new ByloForm(values).fields; }

    static Answer answer(Map<String,String> values) {
        ByloForm form=new ByloForm(values); Answer made=form.made;
        try { form.work(); }
        catch(Problem no) { made.problem=no.getMessage(); made.key=no.key; }
        catch(IllegalArgumentException no) { made.problem=no.getMessage(); }
        catch(ArithmeticException no) { made.problem="Enter site dimensions and quantities within a practical range."; }
        if(made.problem!=null) { made.rows.clear(); made.notes.clear(); made.setbacks=null; } else made.rows.sort((a,b)->Integer.compare(rank(a.group),rank(b.group)));
        return made;
    }
    private static int rank(String group) { for(int i=0;i<GROUPS.length;i++) if(GROUPS[i].equals(group)) return i; return GROUPS.length; }

    /** What was typed, worked out; null while it is blank. Throws with a reason the user can act on. */
    static BigDecimal figure(Field field,String typed) {
        String text=typed==null?"":typed.replace(",","").trim(); if(text.isEmpty()) return null; BigDecimal value;
        try { value=field.kind==Kind.LENGTH && text.matches("(?s).*['\"′″’”].*")?Measurement.length(text,true):ArchiCalc.evaluate(text); }
        catch(IllegalArgumentException | ArithmeticException no) { throw new Problem(field.key,field.label+": the calculation is not complete."); }
        // Beyond this a slip of the finger is more likely than such a site.
        if(value.abs().compareTo(BigDecimal.valueOf(field.kind==Kind.AREA?10_000_000:field.kind==Kind.LENGTH?10_000:1_000_000))>0) throw new Problem(field.key,field.label+": enter a practical value.");
        value=value.setScale(6,RoundingMode.HALF_UP); return value.signum()==0?ZERO:value.stripTrailingZeros();
    }
    /** What is wrong with one field by itself, or empty. A blank is not wrong here. */
    static String wrong(Field field,String typed) {
        if(!field.figure()) return "";
        try { BigDecimal value=figure(field,typed); return value==null?"":value.signum()<0?field.label+" cannot be negative.":field.kind==Kind.COUNT && !whole(value)?field.label+": enter a whole number.":""; }
        catch(Problem no) { return no.getMessage(); }
    }

    // What is asked

    private String text(String key) { String value=values.get(key); return value==null?"":value.trim(); }
    private boolean checked(String key) { return text(key).equals("yes"); }
    private Field add(String key,String label,String group,Kind kind,boolean needed,String... options) { Field field=new Field(key,label,group,kind,needed,options); fields.add(field); return field; }
    private Field check(String key,String label,String group) { return add(key,label,group,Kind.CHECK,false); }
    /** The number of the chosen option, or -1. A choice that is no longer offered counts as none. */
    private int pick(String key) { for(Field field:fields) if(field.key.equals(key)) return Arrays.asList(field.options).indexOf(text(key)); return -1; }
    private static String[] labels(Object[] all) {
        String[] names=new String[all.length];
        for(int i=0;i<all.length;i++) { Object one=all[i]; names[i]=one instanceof ByloHampi.Area?((ByloHampi.Area)one).label:one instanceof ByloHampi.Land?((ByloHampi.Land)one).label:one instanceof ByloHampi.Control?((ByloHampi.Control)one).label:one instanceof ByloHampi.RoadClass?((ByloHampi.RoadClass)one).label:one instanceof ByloHampi.Building?((ByloHampi.Building)one).name:one instanceof ByloBengaluru.Zone?((ByloBengaluru.Zone)one).label:one instanceof ByloBengaluru.Use?((ByloBengaluru.Use)one).label:one instanceof ByloRegional.Use?((ByloRegional.Use)one).label:one instanceof ByloKalaburagi.Use?((ByloKalaburagi.Use)one).label:one instanceof ByloKarnataka.Use?((ByloKarnataka.Use)one).label:one instanceof ByloHospet.Line?((ByloHospet.Line)one).label:one instanceof HospetUse?((HospetUse)one).label:String.valueOf(one); }
        return names;
    }
    private BigDecimal soft(String key) { for(Field field:fields) if(field.key.equals(key)) try { return figure(field,text(key)); } catch(Problem no) { return null; } return null; }
    private static String key(Side side,String what) { return side.label.charAt(0)+"."+what; }

    /** The front by the entered widths, or null while there is none or several tie. */
    private Side main; private final List<Side> widest=new ArrayList<>();
    private List<ByloHampi.Building> hampi=new ArrayList<>(); private List<ByloBengaluru.Use> bengaluru=new ArrayList<>(); private List<ByloRegional.Use> regional=new ArrayList<>(), items=new ArrayList<>();

    private void ask() {
        add("name","Project name",PROJECT,Kind.TEXT,true); add("client","Client name",PROJECT,Kind.TEXT,false); add("ref","Survey number, ward or locality",PROJECT,Kind.TEXT,false);
        String[] names=new String[AUTHORITIES.size()]; for(int i=0;i<names.length;i++) names[i]=AUTHORITIES.get(i).id;
        add("authority","Planning authority",PROJECT,Kind.CHOICE,true,names); if(at==null) return;
        boolean city=at.city()!=null, hospet=at.id.equals("hospet"), hampiSite=at.id.equals("hampi"), bbmp=at.id.equals("bbmp"), karnataka=at.id.equals("karnataka"), kalaburagi=at.id.equals("kalaburagi");
        if(city) check("confirmed","Verified residential zoning and no special controls",PROJECT);
        if(karnataka) check("outside","Confirmed outside a declared Local Planning Area",PROJECT);

        add("ns","North–south dimension",PLOT,Kind.LENGTH,true).hint="Before any road cut"; add("ew","East–west dimension",PLOT,Kind.LENGTH,true).hint="Before any road cut";
        add("area","Surveyed net plot area",PLOT,Kind.AREA,false).hint="For an irregular plot, after road cuts. Setbacks use the dimensions.";
        if(!hospet && !city) check("complex",hampiSite?"Corner site, private access, unresolved road widening or special layout":bbmp?"Corner plot, irregular site, private access, unresolved road widening or special overlay":at.regional()?"Corner, irregular, unresolved road widening or special-control site":kalaburagi?"Unresolved road widening, special-control area or non-standard layout":"Special-control, gramatana or other exception site",PLOT);

        BigDecimal most=ZERO; for(Side side:Side.values()) { add(key(side,"width"),side.label+" road width",ROADS,Kind.LENGTH,false); BigDecimal width=soft(key(side,"width")); if(width!=null && width.compareTo(most)>0) most=width; }
        if(most.signum()>0) for(Side side:Side.values()) { BigDecimal width=soft(key(side,"width")); if(width!=null && same(width,most)) widest.add(side); }
        fields.subList(fields.size()-4,fields.size()).clear();
        if(widest.size()==1) main=widest.get(0); else if(widest.contains(Side.of(text("front")))) main=Side.of(text("front"));
        for(Side side:Side.values()) {
            add(key(side,"width"),side.label+" road width",ROADS,Kind.LENGTH,false).hint="Leave blank where there is no road"; BigDecimal width=soft(key(side,"width"));
            if(width==null || width.signum()<=0) { add(key(side,"next"),side.label+" adjoining property",ROADS,Kind.TEXT,false); continue; }
            if(hospet) add(key(side,"class"),side.label+" road classification",ROADS,Kind.CHOICE,false,labels(ByloHospet.lines(width).toArray()));
            if(hampiSite && side==main) add(key(side,"class"),side.label+" road classification",ROADS,Kind.CHOICE,false,labels(ByloHampi.RoadClass.values()));
            if(kalaburagi) { String[] all=new String[ByloKalaburagi.STRETCHES.length+1]; all[0]="Manual or unlisted road"; System.arraycopy(ByloKalaburagi.STRETCHES,0,all,1,all.length-1); add(key(side,"class"),side.label+" Table 17 road stretch",ROADS,Kind.CHOICE,false,all); }
            if(hospet || hampiSite && side==main && pick(key(side,"class"))>0 || kalaburagi && pick(key(side,"class"))>0) add(key(side,"centre"),side.label+" centreline to plot boundary",ROADS,Kind.LENGTH,!hospet).hint=hospet?"Surveyed. Half the road width is assumed while this is blank.":"As surveyed";
            if(karnataka || kalaburagi || !hospet && !hampiSite && side==main) add(key(side,"line"),side.label+" building line",ROADS,Kind.LENGTH,false).hint="Confirmed, measured in from the plot boundary";
            add(key(side,"new"),side.label+" proposed road width",ROADS,Kind.LENGTH,false).hint=at.id.equals("mangaluru") && side==main?"One of Table 3: 6, 7.5, 9, 12, 18, 24, 30, 45 or 60 m":"If the road is to be widened";
            if(!text(key(side,"new")).isEmpty()) add(key(side,"cut"),side.label+" road cut into the plot",ROADS,Kind.LENGTH,false).hint="As surveyed. Half the added width is taken while this is blank.";
        }
        if(widest.size()>1) add("front","Primary front",ROADS,Kind.CHOICE,true,labels(widest.toArray())).hint="The widest roads are equal";

        Field height=add("height",bbmp || karnataka?"Building height including stilt":"Building height",BUILDING,Kind.LENGTH,!hampiSite); height.hint="The actual height, also above 15 m";
        if(hospet) hospetFields(); else if(hampiSite) hampiFields(); else if(bbmp) bengaluruFields(); else if(at.regional()) regionalFields(); else if(kalaburagi) kalaburagiFields(); else if(karnataka) karnatakaFields();
        else {
            if(at.id.equals("mysuru") || at.id.equals("mangaluru")) add("floor","Dwelling floor area for parking",BUILDING,Kind.AREA,true);
            if(at.id.equals("vijayapura")) add("density","Confirmed mapped density",BUILDING,Kind.CHOICE,true,"Intensively developed","Moderately developed");
        }
    }
    private void solarFields() {
        add("solarUse","Solar occupancy",MORE,Kind.CHOICE,false,SOLAR); int use=pick("solarUse");
        if(use>=0) add("solarQuantity",SOLAR_BASIS[use],MORE,SOLAR_BASIS[use].endsWith("(m²)")?Kind.AREA:Kind.COUNT,true);
    }
    /** A quantity named with its unit, such as "Beds" or "Carpet area (m²)". */
    private void quantity(String key,String label,boolean needed) { boolean area=label.endsWith(" (m²)"); add(key,area?label.substring(0,label.length()-5):label,BUILDING,area?Kind.AREA:Kind.COUNT,needed); }

    private HospetUse hospetUse() { int use=pick("use"); return use<0?null:HOSPET[use]; }
    private void hospetFields() {
        add("use","Building use",BUILDING,Kind.CHOICE,true,labels(HOSPET)); check("garage","Car garage on the right side of the primary front",BUILDING); HospetUse use=hospetUse();
        if(use!=null && use.parking==ByloHospet.Parking.MIXED) { add("shop","Shop carpet area",BUILDING,Kind.AREA,false).hint="Up to 100 m² is exempt"; quantity("office","Office floor area (m²)",false); quantity("restaurant","Restaurant floor area (m²)",false); quantity("homes",HOMES,false); quantity("large",LARGE,false); }
        else if(use!=null && use.basis!=null) { quantity("parking",use.basis,use.parking!=ByloHospet.Parking.MULTIFAMILY); if(use.parking==ByloHospet.Parking.MULTIFAMILY) quantity("large",LARGE,false); }
        solarFields();
    }

    /** The plot as far as it is known, for the uses that depend on its size; null if not. */
    private BigDecimal roughArea() {
        BigDecimal area=soft("area"); if(area!=null) return area.signum()>0?area:null;
        BigDecimal ns=soft("ns"),ew=soft("ew"); if(ns==null || ew==null || ns.signum()<=0 || ew.signum()<=0) return null;
        try { return ByloSite.net(ns,ew,cuts(),null).area; } catch(IllegalArgumentException no) { return null; }
    }
    private ByloHampi.Building hampiUse() { int use=pick("use"); return use<0?null:hampi.get(use); }
    private void hampiFields() {
        List<Field> front=new ArrayList<>(); List<Field> all=new ArrayList<>(fields);
        // The parcel comes before the plot, as in the official maps.
        fields.clear();
        add("village","Village",PROJECT,Kind.CHOICE,true,ByloHampi.VILLAGES); List<ByloHampi.Area> areas=ByloHampi.areas(text("village"));
        if(!areas.isEmpty()) {
            add("planning","Mapped planning area",PROJECT,Kind.CHOICE,true,labels(areas.toArray())); add("land","Mapped land use",PROJECT,Kind.CHOICE,true,labels(ByloHampi.Land.values())); add("control","Special control status",PROJECT,Kind.CHOICE,true,labels(ByloHampi.Control.values()));
            if(pick("planning")>=0 && areas.get(pick("planning"))==ByloHampi.Area.SETTLEMENT) add("settlement","Distance from existing built-up envelope",PROJECT,Kind.LENGTH,true);
            if(pick("control")==ByloHampi.Control.REGULATED.ordinal()) { add("monument","Protected monument height",PROJECT,Kind.LENGTH,true); check("clearance","Archaeology clearance confirmed",PROJECT); }
        }
        front.addAll(fields); fields.clear(); for(Field field:all) { fields.add(field); if(field.key.equals("authority")) fields.addAll(front); }
        BigDecimal area=roughArea(); int planning=pick("planning"),land=pick("land"),control=pick("control");
        if(area!=null && planning>=0 && land>=0 && control>=0 && (control!=ByloHampi.Control.REGULATED.ordinal() || checked("clearance"))) hampi=ByloHampi.eligible(text("village"),areas.get(planning),ByloHampi.Land.values()[land],ByloHampi.Control.values()[control],area,soft("settlement"),soft("monument"));
        add("floors","Proposed storeys including ground",BUILDING,Kind.COUNT,false);
        if(!hampi.isEmpty()) add("use","Building type",BUILDING,Kind.CHOICE,true,labels(hampi.toArray()));
        check("garage","Car garage on the right",BUILDING); ByloHampi.Building use=hampiUse();
        if(use!=null && use.mixed) { add("shop","Shop carpet area",BUILDING,Kind.AREA,false).hint="Up to 100 m² is exempt"; quantity("office","Office floor area (m²)",false); quantity("restaurant","Restaurant floor area (m²)",false); quantity("homes","Dwellings with 75–150 m² carpet area",false); }
        else if(use!=null && use.parking!=null) quantity("parking",use.parking,!use.dwellings);
        if(use!=null && use.dwellings) quantity("large","Dwellings above 150 m² carpet area",false);
        if(use!=null && use.group==ByloHampi.Group.PUBLIC) quantity("covered","Proposed covered area (m²)",false);
        solarFields();
    }

    private ByloBengaluru.Use bengaluruUse() { int use=pick("use"); return use<0?null:bengaluru.get(use); }
    private void bengaluruFields() {
        add("corporation","City corporation",BUILDING,Kind.CHOICE,true,"Central","North","South","East","West"); add("zone","Mapped RMP land use",BUILDING,Kind.CHOICE,true,labels(ByloBengaluru.Zone.values())); add("ring","RMP planning ring",BUILDING,Kind.CHOICE,true,"Ring I","Ring II","Ring III");
        add("stilt","Parking-only stilt height",BUILDING,Kind.LENGTH,false).hint="Part of the building height, up to 3 m"; BigDecimal area=roughArea(); int zone=pick("zone"),ring=pick("ring");
        if(area!=null && le(area,150)) add("side","Side setback on",BUILDING,Kind.CHOICE,true,"Left","Right").hint="Seen from the road, looking into the plot";
        if(area!=null && le(area,4000) && zone>=0 && ring>=0 && main!=null && !checked("complex")) try { Net net=ByloSite.net(soft("ns"),soft("ew"),cuts(),null); bengaluru=ByloBengaluru.uses(ByloBengaluru.Zone.values()[zone],ByloBengaluru.Ring.values()[ring],area,soft(key(main,"width")),dimensions(net.northSouth,net.eastWest,main)[0]); } catch(RuntimeException notYet) { bengaluru=new ArrayList<>(); }
        if(!bengaluru.isEmpty()) add("use","Building type",BUILDING,Kind.CHOICE,true,labels(bengaluru.toArray())); ByloBengaluru.Use use=bengaluruUse();
        if(use==ByloBengaluru.Use.MIXED) for(ByloBengaluru.Use item:new ByloBengaluru.Use[]{ByloBengaluru.Use.RETAIL,ByloBengaluru.Use.OFFICE,ByloBengaluru.Use.RESTAURANT,ByloBengaluru.Use.HOTEL}) if(bengaluru.contains(item)) quantity(item.name().toLowerCase(java.util.Locale.ENGLISH),item.label+" floor area for parking (m²)",false);
        if(use==ByloBengaluru.Use.MIXED || use==ByloBengaluru.Use.APARTMENT) { check("otherHomes","Includes units exactly 50 m² or over 150 m²",BUILDING); if(!checked("otherHomes")) { quantity("small","Dwellings smaller than 50 m²",false); quantity("homes","Dwellings over 50 m² and up to 150 m²",false); } }
        else if(use!=null && use!=ByloBengaluru.Use.HOUSE) quantity("parking","Floor area for parking (m²)",true);
        add("floorArea","Proposed FAR-counted floor area",MORE,Kind.AREA,false); add("footprint","Proposed footprint",MORE,Kind.AREA,false); check("legacy","Compare with the 2003 byelaws, Table 4",MORE);
    }

    private ByloRegional.Use regionalUse() { int use=pick("use"); return use<0?null:regional.get(use); }
    private void regionalFields() {
        boolean belagavi=at.id.equals("belagavi"); add("density",belagavi?"Mapped density area":"Mapped FAR area",BUILDING,Kind.CHOICE,true,belagavi?new String[]{"Intensively populated","Moderately populated"}:new String[]{"Zone A","Zone B"}); add("zone","Mapped land use",BUILDING,Kind.CHOICE,true,"Residential","Commercial");
        BigDecimal area=roughArea(); if(area!=null && main!=null && pick("density")>=0 && pick("zone")>=0 && !checked("complex")) { boolean commercial=pick("zone")==1; BigDecimal road=soft(key(main,"width")); regional=ByloRegional.uses(belagavi,commercial,area,road,pick("density")==0); items=ByloRegional.items(belagavi,commercial,area,road); }
        if(!regional.isEmpty()) add("use","Building type",BUILDING,Kind.CHOICE,true,labels(regional.toArray())); ByloRegional.Use use=regionalUse(); if(use==null || use==ByloRegional.Use.HOUSE) return;
        if(use==ByloRegional.Use.MIXED) for(ByloRegional.Use item:items) quantity(item.name().toLowerCase(java.util.Locale.ENGLISH),item.label+" floor area for parking (m²)",false);
        else if(use!=ByloRegional.Use.APARTMENTS) { quantity("parking","Floor area for parking (m²)",true); return; }
        quantity("small",belagavi?"Dwellings below 100 m²":"Dwellings up to 75 m²",false); quantity("homes",belagavi?"Dwellings above 100 m²":"Dwellings above 75 m² through 150 m²",false); quantity("large",belagavi?"Dwellings of exactly 100 m²":"Confirmed car spaces for dwellings above 150 m²",false);
    }

    private void kalaburagiFields() {
        add("use","Building use",BUILDING,Kind.CHOICE,true,labels(ByloKalaburagi.Use.values())); add("mapped","Mapped use and approval reference",BUILDING,Kind.TEXT,false); if(pick("use")<0) return;
        ByloKalaburagi.Use use=ByloKalaburagi.Use.values()[pick("use")];
        if(use==ByloKalaburagi.Use.MIXED) { add("zone","Mapped land use",BUILDING,Kind.CHOICE,true,"Residential","Commercial"); quantity("retail","Shop floor area for parking (m²)",false); quantity("office","Office floor area for parking (m²)",false); quantity("restaurant","Restaurant floor area for parking (m²)",false); quantity("lodging","Lodging floor area for parking (m²)",false); }
        if(use.parking()!=null) quantity("parking",use.parking(),false); if(use==ByloKalaburagi.Use.APARTMENTS || use==ByloKalaburagi.Use.MIXED) quantity("large","Dwellings above 75 m²",false);
    }
    private void karnatakaFields() {
        add("use","Building use",BUILDING,Kind.CHOICE,true,labels(ByloKarnataka.Use.values())); BigDecimal area=roughArea(); if(area!=null && le(area,150)) check("swap","Swap left and right setbacks (residential plots up to 150 m²)",BUILDING);
        if(pick("use")>=0) {
            ByloKarnataka.Use use=ByloKarnataka.Use.values()[pick("use")];
            if(use==ByloKarnataka.Use.MIXED) { add("zone","Mapped land use",BUILDING,Kind.CHOICE,true,"Residential","Commercial"); quantity("retail","Retail floor area for parking (m²)",false); quantity("office","Office floor area for parking (m²)",false); quantity("restaurant","Restaurant seats",false); }
            String[] asked=use.parking(); for(int i=0;i<asked.length;i++) quantity(i==0?"parking":"large",asked[i],false);
        }
        add("far","Confirmed FAR",MORE,Kind.NUMBER,false).hint="As confirmed by the local authority"; add("coverage","Confirmed ground coverage, %",MORE,Kind.NUMBER,false).hint="As confirmed by the local authority"; if(!text("far").isEmpty() || !text("coverage").isEmpty()) add("limits","Authority or bye-law reference",MORE,Kind.TEXT,false);
        add("courtWidth","Courtyard width",MORE,Kind.LENGTH,false); add("courtDepth","Courtyard depth",MORE,Kind.LENGTH,false); add("courtWall","Highest courtyard wall",MORE,Kind.LENGTH,false);
        add("built","Proposed construction area",MORE,Kind.AREA,false); check("hotWater","Building has a hot-water system",MORE);
        add("evSpaces","Parking spaces assessed for EV charging",MORE,Kind.COUNT,false); add("evShare","Authority-confirmed EV share, %",MORE,Kind.NUMBER,false); if(!text("evSpaces").isEmpty() || !text("evShare").isEmpty()) add("evSource","EV notification reference",MORE,Kind.TEXT,true);
    }

    // What is answered

    private final Answer made=new Answer(); private BigDecimal northSouth,eastWest,area,road,height,width,depth; private Net net;

    private Field field(String key) { for(Field field:fields) if(field.key.equals(key)) return field; return null; }
    /** Null if it is blank or not asked. Neither negative nor, where counted, broken. */
    private BigDecimal maybe(String key) {
        Field field=field(key); if(field==null) return null; BigDecimal value=figure(field,text(key)); if(value==null) return null;
        if(value.signum()<0) throw new Problem(key,field.label+" cannot be negative."); if(field.kind==Kind.COUNT && !whole(value)) throw new Problem(key,field.label+": enter a whole number."); return value;
    }
    private BigDecimal must(String key) {
        BigDecimal value=maybe(key); Field field=field(key); if(value==null) throw new Problem(key,"Enter: "+field.label+"."); if(value.signum()==0) throw new Problem(key,field.label+" must be more than zero."); return value;
    }
    private BigDecimal orZero(String key) { BigDecimal value=maybe(key); return value==null?ZERO:value; }
    private int chosen(String key) { int at=pick(key); if(at<0) throw new Problem(key,"Choose: "+(field(key)==null?key:field(key).label)+"."); return at; }

    private BigDecimal[] cuts() {
        BigDecimal[] cuts=new BigDecimal[4];
        for(Side side:Side.values()) {
            BigDecimal existing=maybe(key(side,"width")); if(existing==null || existing.signum()==0) { cuts[side.ordinal()]=ZERO; continue; }
            try { cuts[side.ordinal()]=strip(existing,maybe(key(side,"new")),maybe(key(side,"cut"))); } catch(Problem no) { throw no; } catch(IllegalArgumentException no) { throw new Problem(key(side,"new"),side.label+" road. "+no.getMessage()); }
        }
        return cuts;
    }

    private static String section(String label) {
        String small=label.toLowerCase(java.util.Locale.ENGLISH);
        if(small.contains("parking") || label.startsWith("Two-wheeler") || label.startsWith("Car spaces") || label.startsWith("RMP car bay")) return GROUPS[2];
        if(small.contains("corridor")) return GROUPS[3];
        if(small.contains("setback") || small.contains("building line") || label.startsWith("2003 Table 4")) return GROUPS[1];
        if(label.startsWith("Solar")) return GROUPS[4];
        return label.equals("Plot area") || label.contains("FAR") || small.contains("coverage") || small.contains("footprint")?GROUPS[0]:GROUPS[5];
    }
    private void row(String label,String value) { made.rows.add(new Row(section(label),label,value,false)); }
    private void warn(String label,String value) { made.rows.add(new Row(GROUPS[5],label,value,true)); }
    /** Setbacks given from the front: rows, and the four sides of the drawing. */
    private void sides(BigDecimal[] in) {
        row("Front setback",metres(in[0])); row("Rear setback",metres(in[1])); row("Left setback",metres(in[2])); row("Right setback",metres(in[3]));
        BigDecimal[] by=new BigDecimal[4]; by[main.ordinal()]=in[0]; by[main.turn(1).ordinal()]=in[2]; by[main.turn(2).ordinal()]=in[1]; by[main.turn(3).ordinal()]=in[3]; made.setbacks=by;
    }

    private void work() {
        if(at==null) throw new Problem("authority","Choose the planning authority.");
        if(at.city()!=null && !checked("confirmed")) throw new Problem("confirmed",CONFIRM);
        if(at.id.equals("karnataka") && !checked("outside")) throw new Problem("outside","Confirm jurisdiction to calculate.");
        if(checked("complex") && field("complex")!=null) throw new Problem("complex",at.id.equals("hampi")?"This parcel requires a separate access, corner, road-widening or layout review by HWHAMA.":at.id.equals("bbmp")?"Refer this parcel to the city corporation for its site-specific requirements.":at.id.equals("kalaburagi")?"Refer this site to KUDA for a site-specific assessment.":"Refer this parcel for site-specific authority review.");
        BigDecimal ns=must("ns"),ew=must("ew"),surveyed=maybe("area"); if(surveyed!=null && surveyed.signum()==0) throw new Problem("area","Surveyed net plot area must be more than zero.");
        List<Side> fronts=new ArrayList<>(); for(Side side:Side.values()) { BigDecimal width=maybe(key(side,"width")); if(width!=null && width.signum()>0) { made.roads[side.ordinal()]=width; fronts.add(side); } }
        if(fronts.isEmpty()) throw new Problem("N.width","Enter the width of at least one road.");
        if(main==null) throw new Problem("front","Choose the primary front among the tied widest roads.");
        BigDecimal[] cuts=cuts(); try { net=ByloSite.net(ns,ew,cuts,null); } catch(IllegalArgumentException no) { throw new Problem(sum(cuts).signum()>0?key(main,"new"):"ns",no.getMessage()); }
        northSouth=net.northSouth; eastWest=net.eastWest; area=surveyed==null?net.area:surveyed; road=made.roads[main.ordinal()]; made.site=new Net(northSouth,eastWest,area); made.front=main;
        BigDecimal[] seen=dimensions(northSouth,eastWest,main); width=seen[0]; depth=seen[1]; height=at.id.equals("hampi")?maybe("height"):must("height"); if(height!=null && height.signum()==0) throw new Problem("height","Building height must be more than zero.");
        switch(at.id) {
            case "hospet": hospet(); break; case "hampi": hampi(); break; case "bbmp": bengaluru(); break; case "belagavi": case "hubballi-dharwad": regional(); break;
            case "kalaburagi": kalaburagi(); break; case "karnataka": karnataka(); break; default: city(ns.multiply(ew));
        }
        for(Side side:Side.values()) if(cuts[side.ordinal()].signum()>0) row(side+" road cut into the plot",metres(cuts[side.ordinal()])+(maybe(key(side,"cut"))==null?" · half the added width":" · as surveyed"));
        if(sum(cuts).signum()>0) row("Net plot dimensions",metres(northSouth)+" north–south × "+metres(eastWest)+" east–west");
        if(!at.compass() && fronts.size()>1) { StringBuilder others=new StringBuilder(); for(Side side:fronts) if(side!=main) others.append(others.length()==0?"":", ").append(side).append(' ').append(brief(made.roads[side.ordinal()])).append(" m"); warn("Additional road frontage",others+". Its widening strip is deducted from the plot. The tables give no separate corner-plot setback: the side facing that road keeps the Table side setback, so confirm it with the authority."); }
        if(surveyed!=null && surveyed.compareTo(northSouth.multiply(eastWest))>0) warn("Surveyed area check","The surveyed net area is larger than the two dimensions allow ("+area(northSouth.multiply(eastWest))+").");
        if(made.setbacks!=null) { BigDecimal[] left=inside(northSouth,eastWest,made.setbacks); if(left[0].multiply(left[1]).signum()==0) warn("Buildable area","The setbacks leave no room to build on this plot."); }
    }

    private void solar(String table) {
        int use=pick("solarUse"); if(use<0) return; BigDecimal amount=must("solarQuantity"),capacity;
        if(use==0 && lt(amount,100)) capacity=ZERO; else if(use==7) capacity=ge(amount,200) || gt(area,400)?n(100):ZERO; else capacity=times(blocks(amount,SOLAR_STEP[use]),use==8?500:100);
        String basis=SOLAR_BASIS[use]; row("Solar assessment basis",SOLAR[use]+" · "+brief(amount)+" "+basis.toLowerCase(java.util.Locale.ENGLISH).replace(" (m²)"," m²")); row("Solar hot water",capacity.signum()>0?count(capacity)+" litres/day · "+table:"Threshold not reached · "+table);
        if(use==8) { if(amount.remainder(n(5)).signum()!=0) row("Solar capacity basis","Rounded to the next five-unit block for screening. Confirm partial blocks with the authority."); row("Solar photovoltaic lighting",gt(amount,5)?"Required for setbacks, driveways and internal corridors.":"Multifamily threshold not reached."); }
    }

    private void hospet() {
        chosen("use"); HospetUse use=hospetUse(); List<ByloHospet.Frontage> roads=new ArrayList<>();
        for(Side side:Side.values()) { BigDecimal wide=made.roads[side.ordinal()]; if(wide==null) continue; int line=pick(key(side,"class")); BigDecimal centre=maybe(key(side,"centre")); if(centre!=null && centre.signum()==0) throw new Problem(key(side,"centre"),"Enter a positive centreline distance, or leave it blank."); roads.add(new ByloHospet.Frontage(side,wide,ByloHospet.lines(wide).get(Math.max(0,line)),centre)); }
        roads=ByloHospet.order(roads,main);
        if(use.site==null) warn("Site rules","Tables 1–3 do not establish the applicable site rules for this selection. Confirm FAR, coverage and setbacks with HUDA.");
        else {
            ByloHospet.Development far=ByloHospet.development(use.site,area,road);
            row("FAR",ratio(far.far)); row("Plot area",area(area)); row("FAR floor area",area(far.floor)); row("Plot coverage",brief(far.coverage)+"% · "+area(far.footprint));
            List<ByloHospet.Boundary> all=ByloHospet.boundaries(use.site,northSouth,eastWest,height,roads,main,checked("garage")); BigDecimal[] in=new BigDecimal[4]; boolean guessed=false;
            for(ByloHospet.Boundary one:all) in[one.side.ordinal()]=one.effective; made.setbacks=in; BigDecimal[] left=inside(northSouth,eastWest,in); BigDecimal envelope=left[0].multiply(left[1]);
            row("Controlling footprint",area(envelope.min(far.footprint))); row("Setback envelope",area(envelope)); row("Primary frontage",metres(width)+" · "+main); row("Plot depth",metres(depth));
            for(ByloHospet.Boundary one:all) made.rows.add(new Row(GROUPS[1],one.side+" · "+one.role,metres(one.effective),false));
            for(ByloHospet.Boundary one:all) { if(made.roads[one.side.ordinal()]==null) continue; guessed|=one.assumed; made.notes.add(one.line==null?one.side+": no width-based building line listed.":one.side+" base "+metres(one.setback)+", building line "+metres(one.line)+" from the road centreline."); }
            made.notes.add("Setbacks by Table "+(le(height,15)?1:2)+", FAR row "+far.farRow+" and coverage row "+far.coverageRow+" of Table 3."); if(guessed) made.notes.add("The centreline is taken at half the road width. Enter the surveyed distance to replace it.");
            if(gt(area,750)) row("Entrance","Table 3 calls for a bell-mouth entrance.");
            BigDecimal more=times(far.far,1.05),cover=times(far.coverage,1.2); String group=GROUPS[6];
            made.rows.add(new Row(group,"FAR (+5%)",ratio(far.far)+" → "+more.stripTrailingZeros().toPlainString(),false)); made.rows.add(new Row(group,"FAR floor area",area(far.floor)+" → "+area(area.multiply(more)),false)); made.rows.add(new Row(group,"Ground coverage (+20%)",brief(far.coverage)+"% → "+brief(cover)+"%",false)); made.rows.add(new Row(group,"Covered ground area",area(far.footprint)+" → "+area(area.multiply(times(cover,.01))),false));
            made.notes.add("The deviation comparison is a scenario over Table 3. Confirm any permissible deviation with HUDA.");
        }
        if(use.parking==null) row("Parking","Table 11 has no specific parking rate for this building use.");
        else {
            boolean mixed=use.parking==ByloHospet.Parking.MIXED,homes=use.parking==ByloHospet.Parking.MULTIFAMILY; BigDecimal[] bays;
            if(mixed) { BigDecimal shop=orZero("shop"),office=orZero("office"),food=orZero("restaurant"); if(shop.add(office).add(food).signum()==0) throw new Problem("shop","Enter the floor area of at least one permitted commercial use."); bays=ByloHospet.mixed(shop,office,food,orZero("homes"),orZero("large")); } else bays=ByloHospet.parking(use.parking,homes?orZero("parking"):must("parking"),orZero("large"));
            row("Car spaces by occupancy",count(bays[0])); row("Minimum car parking area",area(bays[1])); row("Scooter and cycle parking (25%)",area(bays[2]));
            made.notes.add("Car bay 2.50 × 5.00 m, without access aisles and setbacks."+(homes || mixed?" Table 11 lists dwellings from 75 m² upward.":"")+(mixed?" Each use is assessed from its own area, and shop carpet area up to 100 m² is exempt.":""));
        }
        row("Minimum corridor width",metres(n(use.corridor))+" · Table 12"); solar("Table 14");
    }

    private void hampi() {
        chosen("village"); int planning=chosen("planning"); chosen("land"); int control=chosen("control"); ByloHampi.Area zone=ByloHampi.areas(text("village")).get(planning); boolean regulated=control==ByloHampi.Control.REGULATED.ordinal(); if(zone==ByloHampi.Area.SETTLEMENT && maybe("settlement")==null) must("settlement");
        BigDecimal monument=regulated?must("monument"):null; if(regulated && !checked("clearance")) throw new Problem("clearance","The archaeology clearance has to be confirmed for a monument regulated area.");
        if(hampi.isEmpty()) throw new Problem("land","No building types are available for this selection. Check the parcel classification, settlement distance or required clearances with HWHAMA."); chosen("use"); ByloHampi.Building use=hampiUse();
        ByloHampi.Limits limit=ByloHampi.limits(use,zone,area,road,monument); BigDecimal[] in=ByloHampi.setbacks(use.group,depth,width,checked("garage")); BigDecimal line=ByloHampi.RoadClass.values()[Math.max(0,pick(key(main,"class")))].line(); if(line!=null) in[0]=in[0].max(line.subtract(must(key(main,"centre"))));
        BigDecimal footprint=area.multiply(times(limit.coverage,.01)); if(use.footprint>0) footprint=footprint.min(n(use.footprint)); BigDecimal envelope=envelope(depth,width,in),controlling=footprint.min(envelope),floors=maybe("floors");
        row("Maximum FAR",limit.far==null?"Confirm road-width fallback with HWHAMA":ratio(limit.far)); row("Plot area",area(area)); row("FAR floor area",limit.far==null?"Authority review":area(area.multiply(limit.far))); row("Table 5 coverage",count(limit.coverage)+"%"); row("Maximum footprint by coverage and use",area(footprint)); row("Controlling footprint",area(controlling)); row("Rectangular setback envelope",area(envelope));
        row("Maximum height",metres(limit.height)); row("Maximum storeys",limit.storeys==0?"Subject to height and design review":String.valueOf(limit.storeys)); sides(in); row("Minimum corridor",metres(n(use.corridor))); solar("Part B Table 3");
        if(use.group==ByloHampi.Group.PUBLIC) { BigDecimal covered=maybe("covered"); row("Accessibility",covered==null?"Enter the proposed covered area to screen the 300 m² Schedule II threshold.":ge(covered,300)?"Schedule II applies. Verify the accessible route, parking, entrances, corridors and facilities.":"The 300 m² Schedule II threshold is not reached. Check other applicable accessibility provisions."); if(covered!=null && covered.compareTo(controlling)>0) warn("Proposed footprint check","Proposed covered area exceeds the controlling footprint."); }
        if(use.footprint>0) row("Kiosk size limit",area(n(use.footprint))); if(line!=null) row("Building line from road centreline",metres(line));
        BigDecimal[] bays; if(use.mixed) { if(orZero("shop").add(orZero("office")).add(orZero("restaurant")).signum()==0) throw new Problem("shop","Enter the floor area of at least one permitted commercial use."); bays=ByloHampi.mixed(orZero("shop"),orZero("office"),orZero("restaurant"),orZero("homes"),orZero("large")); } else { BigDecimal amount=use.parking==null?ZERO:maybe("parking"); if(amount==null && !use.dwellings) must("parking"); bays=ByloHampi.parking(use,amount==null?ZERO:amount,orZero("large")); }
        if(bays==null) row("Parking","Confirm the applicable provision for this use with HWHAMA."); else { row("Car parking",count(bays[0])+" spaces · "+area(bays[1])); row("Two-wheeler and cycle allocation",area(bays[2])); }
        if(height!=null && height.compareTo(limit.height)>0) warn("Height check","Proposed height exceeds the limit of "+metres(limit.height)+"."); if(floors!=null && limit.storeys>0 && gt(floors,limit.storeys)) warn("Storey check","Proposed storeys exceed the limit of "+limit.storeys+".");
        if(zone==ByloHampi.Area.CORE && limit.threshold.signum()>0 && road.compareTo(limit.threshold)<=0) warn("Table 5 road band","The plot-area row calls for a road over "+count(limit.threshold)+" m."); if(gt(area,750)) row("Entrance","Bell-mouth entrance required by Table 5.");
    }

    private static double corridor(ByloBengaluru.Use use) { return use==ByloBengaluru.Use.HOUSE || use==ByloBengaluru.Use.APARTMENT?1.2:use==ByloBengaluru.Use.RESTAURANT?2:1.5; }
    private void bengaluru() {
        chosen("corporation"); ByloBengaluru.Zone zone=ByloBengaluru.Zone.values()[chosen("zone")]; ByloBengaluru.Ring ring=ByloBengaluru.Ring.values()[chosen("ring")]; if(gt(area,4000)) throw new Problem(field("area")!=null && maybe("area")!=null?"area":"ns","This profile covers plots up to 4,000 m². Refer larger sites to the city corporation.");
        chosen("use"); ByloBengaluru.Use use=bengaluruUse(); BigDecimal stilt=orZero("stilt"),above=height.subtract(stilt); if(gt(stilt,3)) throw new Problem("stilt","A parking-only stilt is at most 3 m high."); if(above.signum()<=0) throw new Problem("stilt","The stilt height has to be below the building height.");
        boolean left=le(area,150) && chosen("side")==0; BigDecimal line=orZero(key(main,"line")); BigDecimal[] in=ByloBengaluru.setbacks(area,depth,width,above,stilt,left,line); BigDecimal far=ByloBengaluru.far(zone,area,road),floor=far==null?null:area.multiply(far),envelope=area.min(envelope(depth,width,in));
        row("Base FAR",far==null?"Authority review at exactly 9 m road width":ratio(far)); row("Plot area",area(area)); row("FAR-counted floor area",floor==null?"Authority review":area(floor)); row("Buildable footprint",area(envelope)); sides(in); row("Proposed total height",metres(height)); if(line.signum()>0) row("Confirmed building line from boundary",metres(line));
        Map<ByloBengaluru.Use,BigDecimal> parts=new EnumMap<>(ByloBengaluru.Use.class); if(use==ByloBengaluru.Use.MIXED) { for(ByloBengaluru.Use item:bengaluru) { String key=item.name().toLowerCase(java.util.Locale.ENGLISH); if(field(key)!=null && orZero(key).signum()>0) parts.put(item,orZero(key)); } } else if(use!=ByloBengaluru.Use.HOUSE && use!=ByloBengaluru.Use.APARTMENT) parts.put(use,must("parking"));
        double wide=use==ByloBengaluru.Use.MIXED?1.2:corridor(use); for(ByloBengaluru.Use part:parts.keySet()) wide=Math.max(wide,corridor(part)); row("Minimum exit corridor",metres(n(wide))+" · RMP Table 24. Check exit count, accessibility and applicable fire rules.");
        if(ge(height,15)) warn("Fire and life safety","National Building Code review required."); if(zone==ByloBengaluru.Zone.MAIN && lt(road,9) && gt(height,15)) warn("Height check","Residential Main limits total height to 15 m on a road narrower than 9 m."); if(zone==ByloBengaluru.Zone.CENTRAL && le(area,500) && le(above,12)) warn("Commercial Central","Confirm the zone-specific setback provision under §4.3.2 with the city corporation.");
        BigDecimal print=maybe("footprint"),planned=maybe("floorArea"); if(print!=null) made.rows.add(new Row(GROUPS[0],"Footprint check",print.compareTo(envelope)>0?"Exceeds the setback envelope":"Within the setback envelope",print.compareTo(envelope)>0)); if(planned!=null && floor!=null) made.rows.add(new Row(GROUPS[0],"FAR check",planned.compareTo(floor)>0?"Exceeds base FAR allowance":"Within base FAR allowance",planned.compareTo(floor)>0));
        BigDecimal small=orZero("small"),homes=orZero("homes"); boolean other=checked("otherHomes");
        if(use==ByloBengaluru.Use.APARTMENT) {
            BigDecimal cap=ByloBengaluru.dwellings(ring,area,road); if(cap!=null) row("Dwelling limit",count(cap));
            if(other) row("Parking","Confirm the rules for dwelling areas outside the calculator’s two bands."); else { if(small.add(homes).signum()==0) throw new Problem("small","Enter whole dwelling counts for the two apartment size bands."); if(cap!=null && small.add(homes).compareTo(cap)>0) warn("Dwelling count check","Exceeds the dwelling limit of "+count(cap)+"."); BigDecimal[] bays=ByloBengaluru.apartments(small,homes); row("Resident and visitor parking",count(bays[0])+" resident + "+count(bays[1])+" visitor spaces"); row("RMP car bay area",area(times(bays[0].add(bays[1]),13.75))); }
        } else if(use==ByloBengaluru.Use.HOUSE) row("Parking","Confirm single-house provision with the city corporation.");
        else {
            if(parts.isEmpty()) throw new Problem("retail","Enter the floor area of at least one permitted commercial use."); boolean mixed=use==ByloBengaluru.Use.MIXED;
            for(Map.Entry<ByloBengaluru.Use,BigDecimal> part:parts.entrySet()) {
                String name=mixed?part.getKey().label+" parking":"RMP car parking"; if(le(part.getValue(),100) && (zone==ByloBengaluru.Zone.CENTRAL || zone==ByloBengaluru.Zone.MIXED && ring==ByloBengaluru.Ring.I)) { row(mixed?name:"Parking","Confirm the small-building exemption and equivalent parking fee."); continue; }
                BigDecimal spaces=ByloBengaluru.parking(part.getKey(),part.getValue()); row(name,count(spaces)+" spaces · "+area(times(spaces,13.75))+" bay area");
            }
            if(mixed && other) row("Dwelling parking","Confirm the rules for dwelling areas outside the calculator’s two bands."); else if(mixed && small.add(homes).signum()>0) { BigDecimal[] bays=ByloBengaluru.apartments(small,homes); row("Dwelling parking",count(bays[0])+" resident + "+count(bays[1])+" visitor spaces · "+area(times(bays[0].add(bays[1]),13.75))+" bay area"); }
        }
        if(checked("legacy")) { BigDecimal[] old=ByloBengaluru.byelaws2003(use,depth,width,height); row("2003 Table 4 reference",old==null?"Table 4 covers buildings up to 9.5 m":"Front "+metres(old[0])+" · rear "+metres(old[1])+" · left "+metres(old[2])+" · right "+metres(old[3])); }
    }

    private void regional() {
        boolean belagavi=at.id.equals("belagavi"); int density=chosen("density"); boolean commercial=chosen("zone")==1; if(regional.isEmpty()) throw new Problem("zone","The proposal requires separate plot and road-width review."); chosen("use"); ByloRegional.Use use=regionalUse(); boolean flats=use==ByloRegional.Use.APARTMENTS,mixed=use==ByloRegional.Use.MIXED,homes=flats || mixed; BigDecimal large=homes?orZero("large"):ZERO,line=orZero(key(main,"line"));
        if(belagavi && large.signum()>0) throw new Problem("large","Table 11 does not classify dwellings of exactly 100 m². Confirm their parking requirements with BUDA."); Map<ByloRegional.Use,BigDecimal> parts=null;
        if(mixed) { parts=new EnumMap<>(ByloRegional.Use.class); BigDecimal all=ZERO; for(ByloRegional.Use item:items) { BigDecimal part=orZero(item.name().toLowerCase(java.util.Locale.ENGLISH)); parts.put(item,part); all=all.add(part); } if(all.signum()==0) throw new Problem("retail","Enter the floor area of at least one permitted commercial use."); }
        if(flats && orZero("small").add(orZero("homes")).add(large).signum()==0) throw new Problem("small","Enter whole dwelling counts and any confirmed parking spaces for the larger units.");
        ByloRegional.Result all=ByloRegional.calculate(belagavi,use,density==0,area,depth,width,road,height,line,homes || use==ByloRegional.Use.HOUSE?null:must("parking"),new ByloRegional.Homes(homes?orZero("small"):ZERO,homes?orZero("homes"):ZERO,large),parts,!commercial);
        row("Base FAR",ratio(all.far)); row("Plot area",area(area)); row("FAR floor area",area(area.multiply(all.far))); row("Table coverage",count(all.coverage)+"%"); row("Maximum footprint",area(area.multiply(times(all.coverage,.01)).min(envelope(depth,width,all.setbacks)))); sides(all.setbacks);
        if(all.premium.signum()>0) row("Premium FAR subject to approval","+"+ratio(all.premium)+" · "+area(area.multiply(all.premium))+" additional area"); if(line.signum()>0) row("Confirmed building line from boundary",metres(line)); if(gt(height,belagavi?15:12)) warn("Height review","Confirm access, fire requirements and other height controls with the authority.");
        if(mixed && !commercial) warn("Commercial use in Residential (Mixed)","Commercial use may not exceed 30% of the total built-up area · Master Plan clause 11.2."); if(mixed) row("Mixed development basis",(commercial?"Commercial zone: commercial":"Residential zone: residential")+" FAR, coverage and setbacks; parking assessed for each item from its floor area.");
        row("Minimum corridor",use==ByloRegional.Use.HOUSE?belagavi?"1.00 m · Table 13":"Table 10-6 lists no corridor width for an internal dwelling stair. Verify applicable access rules.":flats?belagavi?"1.00 m · Table 13":"1.50 m for the common stair corridor · Table 10-6":mixed?belagavi?"2.00 m for commercial areas, 1.00 m for dwellings · Table 13":"1.50 m · Table 10-6 (use the stair corridor width for the dwellings)":use==ByloRegional.Use.RESTAURANT?"Confirm the applicable restaurant or assembly classification.":belagavi?"2.00 m · Table 13":"1.50 m · Table 10-6");
        if(all.spaces!=null) { row("Car parking",count(all.spaces)+" spaces · "+area(all.bays)+" car bay area"); row("Two-wheeler allocation",belagavi?"Reserve 10% of car parking per Table 11 notes":area(times(all.spaces,3.125))); if(!belagavi) row("Combined car and scooter parking",area(times(all.spaces,16.875))); if(flats && !belagavi) row("Visitor parking","Confirm the visitor share of additional parking under Table 11-10."); }
        else row(!belagavi && gt(area,200)?"Car parking":"Parking",!belagavi && gt(area,200)?"1 space for the dwelling":!belagavi && gt(area,100)?"2 scooter spaces for the dwelling":"Confirm single-dwelling requirements with the authority."); made.notes.add(all.reference+".");
    }

    private List<Road> frontages(boolean stretches) {
        List<Road> roads=new ArrayList<>();
        for(Side side:Side.values()) {
            BigDecimal wide=made.roads[side.ordinal()]; if(wide==null) continue; BigDecimal line=orZero(key(side,"line")); int stretch=stretches?pick(key(side,"class")):0;
            if(stretch>0) { BigDecimal offset=must(key(side,"centre")),from=ByloKalaburagi.fromCentre(stretch-1); line=line.max(from.subtract(offset)); made.notes.add(side+": "+ByloKalaburagi.STRETCHES[stretch-1]+", "+metres(from)+" from the centreline by draft Table 17, "+metres(offset)+" surveyed."); }
            roads.add(new Road(side,wide,line));
        }
        return roads;
    }
    private Side preferred() { return widest.size()>1?main:null; }

    private void kalaburagi() {
        ByloKalaburagi.Use use=ByloKalaburagi.Use.values()[chosen("use")]; List<Road> roads=frontages(true); Map<ByloKalaburagi.Use,BigDecimal> parts=null; boolean residential=false;
        if(use==ByloKalaburagi.Use.MIXED) { residential=chosen("zone")==0; parts=new EnumMap<>(ByloKalaburagi.Use.class); for(ByloKalaburagi.Use item:new ByloKalaburagi.Use[]{ByloKalaburagi.Use.RETAIL,ByloKalaburagi.Use.OFFICE,ByloKalaburagi.Use.RESTAURANT,ByloKalaburagi.Use.LODGING}) { BigDecimal part=orZero(item.name().toLowerCase(java.util.Locale.ENGLISH)); if(part.signum()>0) parts.put(item,part); } if(parts.isEmpty()) throw new Problem("retail","Enter the floor area of at least one permitted commercial use."); }
        ByloKalaburagi.Result all=ByloKalaburagi.calculate(use,northSouth,eastWest,height,roads,preferred(),maybe("parking"),maybe("large"),maybe("area"),parts,residential); made.setbacks=all.setbacks;
        row("Base FAR",all.far==null?"Authority review":ratio(all.far)+" · "+all.farSource); row("Plot area",area(all.area)); row("FAR floor area",all.far==null?"Authority review":area(all.far.multiply(all.area))); row("Ground coverage","No numeric limit in the selected draft table. Confirm with KUDA."); row("Setback envelope",area(all.envelope)+" · "+all.setbackSource); row("Primary frontage",all.front.label);
        for(Side side:Side.values()) row(side+" setback",metres(all.setbacks[side.ordinal()]));
        row("Car parking",all.cars==null?"Enter occupancy quantities or confirm requirements with KUDA.":count(all.cars)+" spaces · "+area(times(all.cars,13.75))+" bay area · Draft Table 8"); if(all.service!=null) row("Lorry or loading bay parking",count(all.service)+" bays · "+area(times(all.service,26.25))+" · Draft Table 8");
        if(all.cars!=null) row("Parking driveway","3.00 m minimum. Bay area excludes drive aisles and manoeuvring."); if(all.cars!=null && (use==ByloKalaburagi.Use.GOVERNMENT_HOSPITAL || use==ByloKalaburagi.Use.HOSPITAL)) row("Visitor parking","Reserve 10% of the "+count(all.cars)+" car spaces under Table 8."); if(use==ByloKalaburagi.Use.APARTMENTS) row("Parking boundary case","Confirm parking for a dwelling of exactly 75 m² under Table 8.");
        row("Minimum corridor",metres(all.corridor)+" · Draft section 8"); row("Mapped use",text("mapped").isEmpty()?"Confirm the mapped land use and approvals separately with KUDA.":text("mapped")+" · user supplied"); for(String finding:all.findings) warn("Review",finding);
    }

    private void karnataka() {
        ByloKarnataka.Use use=ByloKarnataka.Use.values()[chosen("use")]; List<Road> roads=frontages(false); Map<ByloKarnataka.Use,BigDecimal> parts=null; boolean residential=false;
        if(use==ByloKarnataka.Use.MIXED) { residential=chosen("zone")==0; parts=new EnumMap<>(ByloKarnataka.Use.class); for(ByloKarnataka.Use item:new ByloKarnataka.Use[]{ByloKarnataka.Use.RETAIL,ByloKarnataka.Use.OFFICE,ByloKarnataka.Use.RESTAURANT}) { BigDecimal part=orZero(item.name().toLowerCase(java.util.Locale.ENGLISH)); if(part.signum()>0) parts.put(item,part); } if(parts.isEmpty()) throw new Problem("retail","Enter the quantity of at least one permitted commercial use."); }
        ByloKarnataka.Court court=maybe("courtWidth")==null && maybe("courtDepth")==null && maybe("courtWall")==null?null:new ByloKarnataka.Court(must("courtWidth"),must("courtDepth"),must("courtWall"));
        ByloKarnataka.Result all=ByloKarnataka.calculate(use,northSouth,eastWest,height,roads,preferred(),maybe("parking"),maybe("large"),field("swap")!=null && checked("swap"),court,maybe("area"),parts,residential); made.setbacks=all.setbacks;
        BigDecimal built=maybe("built")==null?null:must("built"),spaces=maybe("evSpaces"),share=maybe("evShare"),far=all.far,coverage=all.coverage; if(share!=null && gt(share,100)) throw new Problem("evShare","The EV share cannot be over 100%.");
        if(spaces!=null || share!=null) { if(spaces==null) must("evSpaces"); if(share==null) must("evShare"); if(text("evSource").isEmpty()) throw new Problem("evSource","Enter the notification reference for the EV share."); }
        boolean ownFar=far==null && maybe("far")!=null,ownCoverage=coverage==null && maybe("coverage")!=null; if(ownFar) far=must("far"); if(ownCoverage) { coverage=must("coverage"); if(gt(coverage,100)) throw new Problem("coverage","Ground coverage cannot be over 100%."); } if((ownFar || ownCoverage) && text("limits").isEmpty()) throw new Problem("limits","Enter the authority or bye-law reference for the confirmed limits.");
        row("FAR",far==null?"Enter the applicable FAR confirmed by the local authority.":ratio(far)+(ownFar?" · Authority-confirmed input":" · Table 6")); row("Plot area",area(all.area)); row("FAR floor area",far==null?"Awaiting confirmed FAR":area(far.multiply(all.area))); row("Ground coverage limit",coverage==null?"Enter the applicable ground coverage limit confirmed by the local authority.":brief(coverage)+"%"+(ownCoverage?" · Authority-confirmed input":" · Table 6"));
        row("Setback envelope coverage",fixed(times(all.envelope,100).divide(all.area,4,RoundingMode.HALF_UP))+"% of plot area"); row("Setback envelope",area(all.envelope)); row("Controlling footprint",coverage==null?"Subject to applicable coverage":area(all.envelope.min(all.area.multiply(times(coverage,.01)))));
        row("Primary frontage",all.front.label); row("Minimum road width",all.road.signum()>0?metres(all.road):"Confirm applicable access requirements"); row("Height limit",all.heightLimit==null?"Check applicable height band and overlays":"Below "+metres(all.heightLimit)); row("Corridor width","Confirm applicable building bye-laws.");
        row("Car spaces · Table 8",all.cars==null?"Enter applicable occupancy quantities or confirm with the authority.":count(all.cars)+" bays of 2.50 × 5.50 m · "+area(times(all.cars,13.75))+" excluding circulation");
        for(Road one:roads) if(one.line.signum()>0) row(one.side+" building line from boundary",metres(one.line)); if(all.storeys!=null) row("Floor configuration",all.storeys); if(all.parkingPlace!=null) row("Parking location in setback table",all.parkingPlace); for(Side side:Side.values()) row(side+" setback",metres(all.setbacks[side.ordinal()])); row("Rules applied",all.source);
        if(court!=null) row("Open courtyard excluded from footprint",area(court.width.multiply(court.depth)));
        row("Solar water heating",gt(all.area,250) && built!=null && gt(built,250) && checked("hotWater")?"Annexure II fallback triggers solar-assisted hot water. Verify local bye-laws and notified capacity.":built==null?"Enter construction area and hot-water details to screen Annexure II.":"Annexure II fallback trigger not met. Check applicable local bye-laws.");
        row("EV charging",spaces!=null && share!=null?count(spaces.multiply(share).divide(n(100),0,RoundingMode.CEILING))+" spaces · confirmed "+brief(share)+"%":"Confirm the applicable notification under Regulation 16(2), note 12."); for(String finding:all.findings) warn("Review",finding);
    }

    private void city(BigDecimal whole) {
        boolean mysuru=at.id.equals("mysuru"),mangaluru=at.id.equals("mangaluru"),basis=mysuru || mangaluru; int density=at.id.equals("vijayapura")?chosen("density"):0; BigDecimal line=orZero(key(main,"line")),proposed=maybe(key(main,"new")),farArea=mysuru?area.add(whole).subtract(net.area):area;
        ByloCity.Result all=ByloCity.calculate(at.city(),depth,width,height,road,proposed==null?road:proposed,basis?must("floor"):ZERO,line,density==1,farArea,area); BigDecimal envelope=envelope(depth,width,all.setbacks);
        row("Base FAR",ratio(all.far)); row("Plot area",area(area)); row("FAR floor area",area(farArea.multiply(all.far))); row("Maximum coverage",all.coverage==null?"Confirm a separate plot coverage limit with the authority.":count(all.coverage)+"% · "+area(area.multiply(times(all.coverage,.01)))); sides(all.setbacks); row("Setback envelope",area(envelope)); row("Controlling footprint",all.coverage==null?"Requires confirmed plot coverage.":area(envelope.min(area.multiply(times(all.coverage,.01)))));
        row("Car parking",all.spaces!=null?all.spaces+(all.spaces==1?" space · ":" spaces · ")+area(times(n(all.spaces),all.bay))+" bay area":basis?"Table 8 has no explicit result at exactly 100 m². Confirm the required bays.":"Confirm single-dwelling parking with the authority."); row("Corridor width",mangaluru?"No minimum stated for the internal single-dwelling row · Table 7":"Confirm applicable building bye-laws for this proposal.");
        if(!same(farArea,area)) row("Original plot area used for FAR",area(farArea)); if(all.storeys!=null) row("Maximum floors",all.storeys); if(all.centreline!=null) row("Table 3 building line from road centreline",metres(all.centreline)); if(gt(height,15)) warn("Tall building review","Setbacks are screened by height. Confirm height eligibility, access and fire clearances separately."); if(mangaluru && gt(height,10)) warn("Fire clearance","Check the fire service NOC and fire safety provisions under section 8.3.");
    }
}

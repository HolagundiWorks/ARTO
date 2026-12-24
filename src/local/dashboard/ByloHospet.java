package local.dashboard;

import local.dashboard.ByloSite.Side;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static local.dashboard.ByloSite.*;
import static local.dashboard.Dec.*;

/** Hospet Master Plan (Revision 1): Tables 1 to 3, 11, 12 and 18. Ported from Bylo.Core. */
final class ByloHospet {
    enum Use { RESIDENTIAL, COMMERCIAL, PUBLIC }
    enum Line {
        WIDTH("Width-based road",0,0), NATIONAL_21("NH 13 / 63 · row 1 (21 m)",21,21), NATIONAL_40("NH 13 / 63 · row 4 (40 m)",40,40), STATE_21("State highway · row 2 (21 m)",21,21), STATE_40("State highway · row 5 (40 m)",40,40), DISTRICT_13("Major district road · row 3 (13 m)",13,13), DISTRICT_25("Major district road · row 6 (25 m)",25,25);
        final String label; final double width,distance;
        Line(String label,double width,double distance) { this.label=label; this.width=width; this.distance=distance; }
    }
    enum Parking { MULTIFAMILY, LODGING, EDUCATIONAL, HOSPITAL, NURSING_HOME, ASSEMBLY, GOVERNMENT, RETAIL, SHOP, INDUSTRIAL, STORAGE, KALYANA_MANTAPA, OFFICE, RESTAURANT, HOSTEL, MIXED }

    static final class Frontage {
        final Side side; final BigDecimal width; final Line line; final BigDecimal centre;
        /** `centre` is surveyed from the road's centreline to the plot boundary, or null. */
        Frontage(Side side,BigDecimal width,Line line,BigDecimal centre) { this.side=side; this.width=width; this.line=line; this.centre=centre; }
    }
    static final class Boundary {
        final Side side; final String role; final BigDecimal setback,line,effective; final boolean assumed;
        Boundary(Side side,String role,BigDecimal setback,BigDecimal line,BigDecimal effective,boolean assumed) { this.side=side; this.role=role; this.setback=setback; this.line=line; this.effective=effective; this.assumed=assumed; }
    }

    private static final double[][] DEPTH={{1,0,1,0,1.5,0},{1,1,1.5,0,1.5,1.5},{1,1,1.5,1,2,1.5},{1.5,1,2,1.5,2.5,1.5},{2,1.5,2.5,2,3,2},{2.5,2,3,2.5,3.5,2.5}};
    private static final double[][] WIDTH={{0,1,0,0,0,1},{1,1,0,1,1,1.5},{1,1,1,1.5,1.5,1.75},{1.5,2,1.5,2,1.75,2.5},{2,3,2,2.5,2.5,3},{2.5,3,2.5,3,3,4}};
    private static final double[][] FAR={{1.5,1.25,1.25},{1.75,1.5,1.5},{2,1.75,1.75},{2.25,2,2},{2.5,2.25,2.25}};
    private static final double[][] COVERAGE={{70,65,60},{70,65,55},{65,60,55},{60,55,50},{60,55,50}};

    private ByloHospet() { }

    /** The centreline distance Table 18 asks for, or null where it lists none. */
    static BigDecimal line(Frontage road) {
        if(road.line!=Line.WIDTH) return n(road.line.distance);
        return eq(road.width,18)?n(11):eq(road.width,20)?n(13):eq(road.width,24)?n(15):eq(road.width,30)?n(21):null;
    }
    /** The classifications a road of this width can have. */
    static List<Line> lines(BigDecimal width) { List<Line> fit=new ArrayList<>(); for(Line line:Line.values()) if(line==Line.WIDTH || width!=null && eq(width,line.width)) fit.add(line); return fit; }

    static List<Frontage> order(List<Frontage> roads,Side tied) {
        if(roads.isEmpty()) throw no("Select at least one road frontage.");
        BigDecimal widest=ZERO;
        for(Frontage road:roads) {
            for(Frontage other:roads) if(other!=road && other.side==road.side) throw distinct();
            if(road.width.signum()<=0 || road.centre!=null && road.centre.signum()<=0) throw distinct();
            widest=widest.max(road.width);
        }
        for(Frontage road:roads) if(!lines(road.width).contains(road.line)) throw no("The "+road.side+" road classification does not apply to a "+brief(road.width)+" m road. Choose a classification of the same width, or width-based.");
        int count=0; boolean chosen=false; for(Frontage road:roads) if(same(road.width,widest)) { count++; chosen|=road.side==tied; }
        if(count>1 && !chosen) throw no("Choose the primary front among the tied widest roads.");
        List<Frontage> sorted=new ArrayList<>(roads);
        sorted.sort((a,b)->{ int width=b.width.compareTo(a.width); if(width!=0) return width; int front=Boolean.compare(b.side==tied,a.side==tied); return front!=0?front:a.side.compareTo(b.side); });
        return sorted;
    }
    private static IllegalArgumentException distinct() { return no("Road sides must be distinct, with positive widths and centreline distances."); }

    static List<Boundary> boundaries(Use use,BigDecimal northSouth,BigDecimal eastWest,BigDecimal height,List<Frontage> roads,Side tied,boolean garage) {
        List<Frontage> ordered=order(roads,tied); Side primary=ordered.get(0).side; BigDecimal[] site=dimensions(northSouth,eastWest,primary);
        BigDecimal[] main=setbacks(use,site[1],site[0],height); boolean low=le(height,15); List<Boundary> made=new ArrayList<>();
        for(Side side:Side.values()) {
            int relative=(side.ordinal()-primary.ordinal()+4)%4, rank=-1; for(int i=0;i<ordered.size();i++) if(ordered.get(i).side==side) rank=i;
            if(rank<0) {
                BigDecimal in=relative==1?main[2]:relative==2?main[1]:garage && low?atLeast(main[3],3):main[3];
                made.add(new Boundary(side,relative==1?"Left":relative==2?"Rear":"Right",in,null,in,false)); continue;
            }
            Frontage road=ordered.get(rank); BigDecimal[] own=dimensions(northSouth,eastWest,side); BigDecimal front=setbacks(use,own[1],own[0],height)[0];
            if(relative==3 && garage && low) front=atLeast(front,3);
            BigDecimal line=line(road), effective=line==null?front:front.max(line.subtract(road.centre==null?times(road.width,.5):road.centre));
            made.add(new Boundary(side,rank==0?"Front":rank==1?"Front 2":"Road front",front,line,effective,line!=null && road.centre==null));
        }
        return made;
    }

    /** Front, rear, left, right. */
    static BigDecimal[] setbacks(Use use,BigDecimal depth,BigDecimal width,BigDecimal height) {
        if(depth.signum()<=0 || width.signum()<=0 || height.signum()<=0) throw no("Enter positive site dimensions and height.");
        if(gt(height,15)) return four(n(new double[]{4.5,5,6,7,8,9,10,11,12,13}[band(height,18,21,24,27,30,35,40,45,50)]));
        int column=use.ordinal()*2; double[] d=DEPTH[size(depth)],w=WIDTH[size(width)];
        return all(d[column],d[column+1],w[column],w[column+1]);
    }
    private static int size(BigDecimal value) { return band(value,6,9,12,18,24); }

    static final class Development {
        final BigDecimal far,coverage,floor,footprint; final int farRow,coverageRow;
        Development(BigDecimal far,BigDecimal coverage,BigDecimal area,int farRow,int coverageRow) { this.far=far; this.coverage=coverage; floor=area.multiply(far); footprint=area.multiply(times(coverage,.01)); this.farRow=farRow; this.coverageRow=coverageRow; }
    }
    static Development development(Use use,BigDecimal area,BigDecimal road) {
        if(area.signum()<=0 || road.signum()<=0) throw no("Enter a positive plot area and road width.");
        int row=band(area,240,500,750,1000), byRoad=le(road,6)?0:le(road,9)?1:lt(road,12)?2:lt(road,18)?3:4, far=Math.min(row,byRoad);
        return new Development(n(FAR[far][use.ordinal()]),n(COVERAGE[row][use.ordinal()]),area,far+1,row+1);
    }

    /** Car spaces, their area, and the area for scooters and cycles. */
    static BigDecimal[] parking(Parking use,BigDecimal basis,BigDecimal large) {
        if(basis.signum()<0 || large.signum()<0) throw no("Parking quantities cannot be negative.");
        boolean counted=use==Parking.MULTIFAMILY || use==Parking.LODGING || use==Parking.HOSPITAL || use==Parking.NURSING_HOME || use==Parking.ASSEMBLY || use==Parking.HOSTEL;
        if(counted && !(whole(basis) && whole(large))) throw no("Enter whole counts for this occupancy.");
        BigDecimal spaces;
        switch(use) {
            case MULTIFAMILY: spaces=blocks(basis,2).add(large); break;
            case LODGING: spaces=blocks(basis,8); break;
            case HOSPITAL: case HOSTEL: spaces=blocks(basis,15); break;
            case NURSING_HOME: spaces=blocks(basis,7); break;
            case ASSEMBLY: spaces=blocks(basis,50); break;
            case GOVERNMENT: spaces=blocks(basis,150); break;
            case SHOP: spaces=le(basis,100)?ZERO:blocks(basis,100); break;
            case RETAIL: case OFFICE: spaces=blocks(basis,100); break;
            case EDUCATIONAL: case INDUSTRIAL: spaces=blocks(basis,200); break;
            case STORAGE: spaces=blocks(basis.min(n(500)),100).add(blocks(basis.subtract(n(500)).max(ZERO),200)); break;
            case KALYANA_MANTAPA: spaces=blocks(basis,30); break;
            case RESTAURANT: spaces=blocks(basis,75); break;
            default: throw no("List the uses of a mixed development.");
        }
        BigDecimal area=times(spaces,12.5); if(use==Parking.HOSPITAL || use==Parking.NURSING_HOME) area=atLeast(area,195);
        return new BigDecimal[]{spaces,area,times(area,.25)};
    }
    /** Shop, office and restaurant areas, then the dwellings. */
    static BigDecimal[] mixed(BigDecimal shop,BigDecimal office,BigDecimal restaurant,BigDecimal dwellings,BigDecimal large) {
        if(shop.add(office).add(restaurant).signum()<=0) throw no("Enter the floor area of at least one permitted commercial use.");
        BigDecimal spaces=parking(Parking.SHOP,shop,ZERO)[0].add(parking(Parking.OFFICE,office,ZERO)[0]).add(parking(Parking.RESTAURANT,restaurant,ZERO)[0]);
        if(dwellings.add(large).signum()>0) spaces=spaces.add(parking(Parking.MULTIFAMILY,dwellings,large)[0]);
        BigDecimal area=times(spaces,12.5); return new BigDecimal[]{spaces,area,times(area,.25)};
    }
}

package local.dashboard;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static local.dashboard.Dec.*;

/** A rectangular plot and its roads, as every planning authority's rules in BYLO Calc start from. Ported from Bylo.Core. */
final class ByloSite {
    enum Side {
        NORTH("North"), EAST("East"), SOUTH("South"), WEST("West");
        final String label;
        Side(String label) { this.label=label; }
        /** Clockwise by this many quarter turns. From the front, looking into the plot: 1 is left, 2 the rear and 3 right. */
        Side turn(int quarters) { return values()[(ordinal()+quarters)%4]; }
        static Side of(String label) { for(Side side:values()) if(side.label.equals(label)) return side; return null; }
        @Override public String toString() { return label; }
    }

    /** One road frontage. `line` is a building line measured in from the plot boundary. */
    static final class Road {
        final Side side; final BigDecimal width,line;
        Road(Side side,BigDecimal width,BigDecimal line) { this.side=side; this.width=width; this.line=line; }
    }

    /** What is left of the plot after its roads have been widened. */
    static final class Net {
        final BigDecimal northSouth,eastWest,area;
        Net(BigDecimal northSouth,BigDecimal eastWest,BigDecimal area) { this.northSouth=northSouth; this.eastWest=eastWest; this.area=area; }
    }

    private ByloSite() { }

    static IllegalArgumentException no(String why) { return new IllegalArgumentException(why); }

    /** Frontage and depth, as seen from the front. */
    static BigDecimal[] dimensions(BigDecimal northSouth,BigDecimal eastWest,Side front) { return front==Side.NORTH || front==Side.SOUTH?new BigDecimal[]{eastWest,northSouth}:new BigDecimal[]{northSouth,eastWest}; }

    /** The strip a widened road takes from the plot: half the added width, unless a surveyed cut is given. */
    static BigDecimal strip(BigDecimal existing,BigDecimal proposed,BigDecimal surveyed) {
        if(proposed!=null && (existing==null || existing.signum()<=0 || proposed.compareTo(existing)<0)) throw no("Proposed road width requires an existing width and cannot be smaller than it.");
        if(proposed!=null && proposed.compareTo(existing)>0 && surveyed==null) return times(proposed.subtract(existing),.5);
        if(surveyed!=null && (surveyed.signum()<0 || surveyed.signum()>0 && proposed==null)) throw no("A positive road cut requires a proposed road width.");
        return surveyed==null?ZERO:surveyed;
    }

    static Net net(BigDecimal northSouth,BigDecimal eastWest,BigDecimal[] cuts,BigDecimal recorded) {
        boolean negative=false; for(BigDecimal cut:cuts) negative|=cut.signum()<0;
        if(northSouth.signum()<=0 || eastWest.signum()<=0 || negative) throw no("Enter positive site dimensions and nonnegative road cuts.");
        BigDecimal ns=northSouth.subtract(cuts[0]).subtract(cuts[2]), ew=eastWest.subtract(cuts[1]).subtract(cuts[3]), whole=northSouth.multiply(eastWest);
        BigDecimal area=(recorded==null?whole:recorded).subtract(whole.subtract(ns.multiply(ew)));
        if(ns.signum()<=0 || ew.signum()<=0 || area.signum()<=0) throw no("The surveyed road cuts must leave a positive site area and positive site dimensions.");
        return new Net(ns,ew,area);
    }

    /** Widest first; among equals the preferred front, then in the order given. */
    static List<Road> widestFirst(List<Road> roads,Side front) {
        List<Road> sorted=new ArrayList<>(roads);
        sorted.sort((a,b)->{ int width=b.width.compareTo(a.width); return width!=0?width:Boolean.compare(b.side==front,a.side==front); });
        return sorted;
    }

    static boolean distinct(List<Road> roads) { for(int i=0;i<roads.size();i++) for(int j=0;j<i;j++) if(roads.get(i).side==roads.get(j).side) return false; return true; }

    /** What a rectangle keeps inside setbacks given as front, rear, left, right. */
    static BigDecimal envelope(BigDecimal depth,BigDecimal width,BigDecimal[] in) { return depth.subtract(in[0]).subtract(in[1]).max(ZERO).multiply(width.subtract(in[2]).subtract(in[3]).max(ZERO)); }

    /** The same for setbacks by compass side. */
    static BigDecimal[] inside(BigDecimal northSouth,BigDecimal eastWest,BigDecimal[] in) { return new BigDecimal[]{northSouth.subtract(in[0]).subtract(in[2]).max(ZERO),eastWest.subtract(in[1]).subtract(in[3]).max(ZERO)}; }

    static BigDecimal[] all(double... values) { BigDecimal[] made=new BigDecimal[values.length]; for(int i=0;i<made.length;i++) made[i]=n(values[i]); return made; }
    static BigDecimal[] four(BigDecimal same) { return new BigDecimal[]{same,same,same,same}; }
    static BigDecimal sum(BigDecimal[] values) { BigDecimal sum=ZERO; for(BigDecimal value:values) sum=sum.add(value); return sum; }
}

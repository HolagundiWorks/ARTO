package local.dashboard;

import local.dashboard.ByloSite.Road;
import local.dashboard.ByloSite.Side;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

/** Replays cases worked out by the Windows BYLO Calc, half of them at the edges of the tables, and expects the same answer to the last digit. */
public final class ByloTest {
    public static void main(String[] args) throws Exception {
        File file=new File(args[0]); if(file.isDirectory()) file=new File(file,"bylo-cases.txt.gz");
        Map<String,int[]> kinds=new TreeMap<>(); int bad=0;
        try(InputStream in=new FileInputStream(file); BufferedReader lines=new BufferedReader(new InputStreamReader(file.getName().endsWith(".gz")?new GZIPInputStream(in):in,"UTF-8"))) {
            for(String line; (line=lines.readLine())!=null;) {
                String[] part=line.split("\t",-1); String got; int[] tally=kinds.computeIfAbsent(part[0],k->new int[3]); tally[0]++;
                try { got=run(part[0],part[1].split(" ")); } catch(IllegalArgumentException refused) { got="!"+refused.getMessage(); tally[1]++; } catch(RuntimeException crash) { got="CRASH "+crash; }
                // Where the Windows one only reports a wrong argument, it has no wording to compare.
                if(got.equals(part[2]) || part[2].equals("!") && got.startsWith("!")) continue;
                tally[2]++; if(bad++<Integer.getInteger("show",12)) System.out.println(part[0]+" "+part[1]+"\n  BYLO "+part[2]+"\n  ARTO "+got);
            }
        }
        int all=0; StringBuilder about=new StringBuilder(); for(Map.Entry<String,int[]> kind:kinds.entrySet()) { all+=kind.getValue()[0]; about.append(' ').append(kind.getKey()).append(' ').append(kind.getValue()[0]).append('/').append(kind.getValue()[1]); if(kind.getValue()[2]>0) about.append(" WRONG ").append(kind.getValue()[2]); }
        System.out.println("Bye-laws: "+all+" cases (all/refused):"+about);
        if(bad>0) throw new AssertionError(bad+" cases differ"); if(kinds.size()<20) throw new AssertionError("Only "+kinds.size()+" kinds of case");
    }

    private static BigDecimal d(String text) { return text.equals("-")?null:new BigDecimal(text); }
    private static int i(String text) { return Integer.parseInt(text); }
    private static boolean b(String text) { return text.equals("1"); }
    private static Side side(String text) { return text.equals("-")?null:Side.values()[i(text)]; }
    private static String s(Object... values) {
        StringBuilder out=new StringBuilder();
        for(Object value:values) {
            if(value instanceof BigDecimal[]) { for(BigDecimal one:(BigDecimal[])value) out.append(' ').append(s(one)); continue; }
            out.append(' ').append(value==null?"-":value instanceof BigDecimal?((BigDecimal)value).signum()==0?"0":((BigDecimal)value).stripTrailingZeros().toPlainString():value instanceof Enum?""+((Enum<?>)value).ordinal():value instanceof Boolean?((Boolean)value?"1":"0"):value.toString());
        }
        return out.substring(1);
    }
    private static String list(List<? extends Enum<?>> all) { StringBuilder out=new StringBuilder(); for(Enum<?> one:all) out.append(out.length()==0?"":",").append(one.ordinal()); return out.toString(); }
    private static List<Road> roads(String text) { List<Road> roads=new ArrayList<>(); if(!text.equals("-")) for(String one:text.split(",")) { String[] f=one.split(":"); roads.add(new Road(side(f[0]),d(f[1]),d(f[2]))); } return roads; }
    private static <E extends Enum<E>> Map<E,BigDecimal> parts(Class<E> type,String text) { Map<E,BigDecimal> parts=new EnumMap<>(type); if(!text.equals("-")) for(String one:text.split(",")) { String[] f=one.split(":"); parts.put(type.getEnumConstants()[i(f[0])],d(f[1])); } return parts; }
    private static ByloHampi.Building building(String[] a) { return ByloHampi.eligible(ByloHampi.VILLAGES[i(a[0])],ByloHampi.Area.values()[i(a[1])],ByloHampi.Land.values()[i(a[2])],ByloHampi.Control.values()[i(a[3])],d(a[4]),d(a[5]),d(a[6])).get(i(a[7])); }

    private static String run(String kind,String[] a) {
        switch(kind) {
            case "hs": {
                List<ByloHospet.Frontage> roads=new ArrayList<>(); if(a.length>6 && !a[6].equals("-")) for(String one:a[6].split(",")) { String[] f=one.split(":"); roads.add(new ByloHospet.Frontage(side(f[0]),d(f[1]),ByloHospet.Line.values()[i(f[2])],d(f[3]))); }
                StringBuilder out=new StringBuilder(); for(ByloHospet.Boundary x:ByloHospet.boundaries(ByloHospet.Use.values()[i(a[0])],d(a[1]),d(a[2]),d(a[3]),roads,side(a[5]),b(a[4]))) out.append(out.length()==0?"":"|").append(s(x.side,x.role.replace(' ','_'),x.setback,x.line,x.effective,x.assumed)); return out.toString();
            }
            case "hd": { ByloHospet.Development x=ByloHospet.development(ByloHospet.Use.values()[i(a[0])],d(a[1]),d(a[2])); return s(x.far,x.coverage,x.floor,x.footprint,x.farRow,x.coverageRow); }
            case "hp": return s((Object)ByloHospet.parking(ByloHospet.Parking.values()[i(a[0])],d(a[1]),d(a[2])));
            case "hm": return s((Object)ByloHospet.mixed(d(a[0]),d(a[1]),d(a[2]),d(a[3]),d(a[4])));
            case "me": {
                StringBuilder out=new StringBuilder(); for(ByloHampi.Building x:ByloHampi.eligible(ByloHampi.VILLAGES[i(a[0])],ByloHampi.Area.values()[i(a[1])],ByloHampi.Land.values()[i(a[2])],ByloHampi.Control.values()[i(a[3])],d(a[4]),d(a[5]),d(a[6]))) out.append(out.length()==0?"":"|").append(x.name).append(';').append(s(x.group,Dec.n(x.corridor),Dec.n(x.least),Dec.n(x.footprint),Dec.n(x.divisor))).append(';').append(x.parking==null?"-":x.parking); return out.toString();
            }
            case "ml": { ByloHampi.Limits x=ByloHampi.limits(building(a),ByloHampi.Area.values()[i(a[1])],d(a[4]),d(a[8]),d(a[6])); return s(x.far,x.coverage,x.height,x.storeys,x.threshold); }
            case "mp": { BigDecimal[] x=ByloHampi.parking(building(a),d(a[8]),d(a[9])); return x==null?"-":s((Object)x); }
            case "ms": return s((Object)ByloHampi.setbacks(ByloHampi.Group.values()[i(a[0])],d(a[1]),d(a[2]),b(a[3])));
            case "mm": return s((Object)ByloHampi.mixed(d(a[0]),d(a[1]),d(a[2]),d(a[3]),d(a[4])));
            case "bu": return list(ByloBengaluru.uses(ByloBengaluru.Zone.values()[i(a[0])],ByloBengaluru.Ring.values()[i(a[1])],d(a[2]),d(a[3]),d(a[4])))+" "+s(ByloBengaluru.dwellings(ByloBengaluru.Ring.values()[i(a[1])],d(a[2]),d(a[3])));
            case "bf": return s(ByloBengaluru.far(ByloBengaluru.Zone.values()[i(a[0])],d(a[1]),d(a[2])));
            case "bs": return s((Object)ByloBengaluru.setbacks(d(a[0]),d(a[1]),d(a[2]),d(a[3]),d(a[4]),b(a[5]),d(a[6])));
            case "bo": { BigDecimal[] x=ByloBengaluru.byelaws2003(ByloBengaluru.Use.values()[i(a[0])],d(a[1]),d(a[2]),d(a[3])); return x==null?"-":s((Object)x); }
            case "bp": return s(ByloBengaluru.parking(ByloBengaluru.Use.values()[i(a[0])],d(a[1])));
            case "ba": return s((Object)ByloBengaluru.apartments(d(a[0]),d(a[1])));
            case "ru": return list(ByloRegional.uses(a[0].equals("0"),b(a[1]),d(a[2]),d(a[3]),b(a[4])))+" "+list(ByloRegional.items(a[0].equals("0"),b(a[1]),d(a[2]),d(a[3])));
            case "rc": {
                ByloRegional.Result x=ByloRegional.calculate(a[0].equals("0"),ByloRegional.Use.values()[i(a[1])],b(a[2]),d(a[3]),d(a[4]),d(a[5]),d(a[6]),d(a[7]),d(a[8]),d(a[9]),new ByloRegional.Homes(d(a[10]),d(a[11]),d(a[12])),parts(ByloRegional.Use.class,a[14]),b(a[13]));
                return s(x.far,x.coverage,x.setbacks,x.spaces,x.bays,x.premium,x.reference);
            }
            case "cc": {
                BigDecimal net=a[10].equals("-")?d(a[1]).multiply(d(a[2])):d(a[10]); ByloCity.Result x=ByloCity.calculate(ByloCity.Plan.values()[i(a[0])],d(a[1]),d(a[2]),d(a[3]),d(a[4]),d(a[5]),d(a[6]),d(a[7]),b(a[8]),a[9].equals("-")?net:d(a[9]),net);
                return s(x.far,x.coverage,x.setbacks,x.centreline,x.spaces,Dec.n(x.bay),x.storeys);
            }
            case "kc": { ByloKalaburagi.Result x=ByloKalaburagi.calculate(ByloKalaburagi.Use.values()[i(a[0])],d(a[1]),d(a[2]),d(a[3]),roads(a[9]),side(a[4]),d(a[5]),d(a[6]),d(a[7]),parts(ByloKalaburagi.Use.class,a[10]),b(a[8])); return s(x.area,x.far,x.envelope,x.front,x.setbacks,x.corridor,x.cars,x.service)+" "+x.farSource+"|"+x.setbackSource+"|"+String.join("|",x.findings); }
            case "sc": {
                ByloKarnataka.Court court=a[8].equals("-")?null:new ByloKarnataka.Court(d(a[8]),d(a[9]),d(a[10]));
                ByloKarnataka.Result x=ByloKarnataka.calculate(ByloKarnataka.Use.values()[i(a[0])],d(a[1]),d(a[2]),d(a[3]),roads(a[13]),side(a[4]),d(a[5]),d(a[6]),b(a[7]),court,d(a[11]),parts(ByloKarnataka.Use.class,a[14]),b(a[12]));
                return s(x.area,x.far,x.coverage,x.road,x.heightLimit,x.setbacks,x.envelope,x.cars)+" "+s(x.storeys)+"|"+s(x.parkingPlace)+"|"+x.source+"|"+String.join("|",x.findings);
            }
            case "nt": { ByloSite.Net x=ByloSite.net(d(a[0]),d(a[1]),new BigDecimal[]{d(a[2]),d(a[3]),d(a[4]),d(a[5])},d(a[6])); return s(x.northSouth,x.eastWest,x.area); }
            case "ns": return s(ByloSite.strip(d(a[0]),d(a[1]),d(a[2])));
            default: throw new IllegalStateException(kind);
        }
    }
}

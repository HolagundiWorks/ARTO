package local.dashboard;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/** Between the measurements taken here and a running bill in Esti: its units, its templates, and the rows it reads. */
final class EstiBill {
    private EstiBill() { }

    /** The unit here of an agreement item there; null if it can only be measured in the office. */
    static String unit(String there) {
        switch(there.trim().toLowerCase(Locale.ROOT)) {
            case "m²": case "m2": case "sqm": case "sq m": return "sq m";
            case "m³": case "m3": case "cum": case "cu m": return "cu m";
            case "ft²": case "ft2": case "sqft": case "sq ft": case "sq. ft.": return "sq ft";
            case "ft³": case "ft3": case "cuft": case "cu ft": return "cu ft";
            case "m": return "Rm"; case "ft": return "Rft"; case "kg": return "kg"; case "t": return "MT"; case "ls": return "LS";
            case "each": case "no": case "nos": case "nos.": case "unit": case "ea": return "Nos";
            default: return null; }
    }
    /** How it is measured, as Shape stores it. */
    static String form(String template) { return template.equals("floor")?"lb":template.equals("wall")?"lh":template.equals("steel")?"steel":""; }

    /** A short key for an item, whatever its name there has in it. */
    static String key(String... parts) {
        try { byte[] sum=MessageDigest.getInstance("SHA-256").digest(String.join("\n",parts).getBytes(StandardCharsets.UTF_8)); StringBuilder all=new StringBuilder(); for(int i=0;i<12;i++) all.append(String.format("%02x",sum[i])); return all.toString(); }
        catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    /**
     * One measurement as Esti reads it: "1" for a deduction or nothing, the count, and its sizes in metres.
     * Null if nothing is measured; throws if its sizes do not suit the template.
     * @param sizes how many sizes the template takes
     */
    static String[] row(String template,int sizes,String[] cells) {
        BigDecimal nos=Measurement.count(cells[1]); String[] made={"","","","",""}; int at=0; boolean less=nos!=null && nos.signum()<0;
        BigDecimal[] sized=new BigDecimal[3]; for(int i=2;i<5;i++) if(!cells[i].isEmpty()) sized[at++]=new BigDecimal(cells[i]);
        if(at==0 && nos==null) return null;
        // Steel that was weighed: one metre of so many kilograms.
        if(template.equals("steel") && at==0) { made[1]="1"; made[2]="1"; made[3]=plain(nos.abs()); made[0]=less?"1":""; return nos.signum()==0?null:made; }
        if(at!=sizes) throw new IllegalArgumentException("Sizes");
        for(int i=0;i<at;i++) { less^=sized[i].signum()<0; BigDecimal size=sized[i].abs(); if(template.equals("steel") && i==1) size=size.movePointRight(3).pow(2).divide(new BigDecimal(162),MathContext.DECIMAL64); made[i+2]=plain(size); }
        BigDecimal count=nos==null?BigDecimal.ONE:nos.abs(); if(count.signum()==0) return null; made[1]=plain(count); made[0]=less?"1":""; return made;
    }
    /** As many digits as Esti keeps. */
    private static String plain(BigDecimal value) { BigDecimal cut=value.setScale(Math.min(Math.max(value.scale(),0),12),RoundingMode.HALF_UP); return cut.signum()==0?"0":cut.stripTrailingZeros().toPlainString(); }

    /** Of a value here and the one in the office: the office's, unless it is only what this phone told it before. */
    static String merged(String here,String there,java.util.List<String> told) { return told.contains(there)?here:there; }
    /** The same for words that may be written here too: nothing in the office does not take away what was written here since. */
    static String written(String here,String there,java.util.List<String> told) { return there.isEmpty() && !told.contains(here)?here:merged(here,there,told); }

    /** Whether what was sent goes again, because the office answered with something else: its own version, or one not deleted. */
    static boolean again(boolean deleted,String sent,boolean thereDeleted,String there) { return deleted!=thereDeleted || !deleted && !there.equals(sent); }

    /** An amount as Esti works it out: the quantity here at the agreed rate, to the paisa. */
    static BigDecimal amount(BigDecimal quantity,String rate) { return rate.isEmpty()?BigDecimal.ZERO:quantity.multiply(new BigDecimal(rate)).setScale(2,RoundingMode.HALF_UP); }
}

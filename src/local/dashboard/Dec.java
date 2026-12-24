package local.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Exact decimal arithmetic for the bye-law tables: 0.1 × 3 is 0.3 here, so a plot of exactly 240 m² stays in the band "up to 240". */
final class Dec {
    static final BigDecimal ZERO=BigDecimal.ZERO;
    private Dec() { }

    static BigDecimal n(double value) { return BigDecimal.valueOf(value); }
    static boolean lt(BigDecimal a,double b) { return a.compareTo(n(b))<0; }
    static boolean le(BigDecimal a,double b) { return a.compareTo(n(b))<=0; }
    static boolean gt(BigDecimal a,double b) { return a.compareTo(n(b))>0; }
    static boolean ge(BigDecimal a,double b) { return a.compareTo(n(b))>=0; }
    static boolean eq(BigDecimal a,double b) { return a.compareTo(n(b))==0; }
    static boolean same(BigDecimal a,BigDecimal b) { return a.compareTo(b)==0; }
    static boolean whole(BigDecimal a) { return a.signum()==0 || a.stripTrailingZeros().scale()<=0; }
    static BigDecimal times(BigDecimal a,double b) { return a.multiply(n(b)); }
    static BigDecimal atLeast(BigDecimal a,double b) { return a.max(n(b)); }
    /** How many blocks of this size are needed for `a`; a part of one counts as one. */
    static BigDecimal blocks(BigDecimal a,double size) { return a.divide(n(size),0,RoundingMode.CEILING); }
    /** Which of these upper limits is the first to hold `value`, each limit included; their number if none does. */
    static int band(BigDecimal value,double... upTo) { for(int i=0;i<upTo.length;i++) if(le(value,upTo[i])) return i; return upTo.length; }
    /** As band, but a value at a limit belongs to the next one. */
    static int below(BigDecimal value,double... under) { for(int i=0;i<under.length;i++) if(lt(value,under[i])) return i; return under.length; }

    private static String format(String pattern,BigDecimal value) { DecimalFormat format=new DecimalFormat(pattern,DecimalFormatSymbols.getInstance(Locale.ENGLISH)); format.setRoundingMode(RoundingMode.HALF_UP); return format.format(value); }
    /** Two decimals, with thousands grouped. */
    static String fixed(BigDecimal value) { return format("#,##0.00",value); }
    static String ratio(BigDecimal value) { return format("0.00",value); }
    static String count(BigDecimal value) { return format("#,##0",value); }
    /** No more decimals than it has, and at most two. */
    static String brief(BigDecimal value) { return format("0.##",value); }
    static String area(BigDecimal value) { return fixed(value)+" m²"; }
    static String metres(BigDecimal value) { return fixed(value)+" m"; }
}

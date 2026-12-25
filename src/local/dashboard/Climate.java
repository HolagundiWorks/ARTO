package local.dashboard;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** The weather of some past years at a place, day by day: its hottest and coldest days, and what is usual at a time of the year. */
final class Climate {
    static final class Day {
        final LocalDate date; final double high,low,wind,from;
        /** @param wind the strongest of the day, in km/h @param from the direction most of it came from, in degrees; not a number if unknown */
        Day(LocalDate date,double high,double low,double wind,double from) { this.date=date; this.high=high; this.low=low; this.wind=wind; this.from=from; }
    }
    /** What is usual around a day of the year. */
    static final class Usual {
        /** On how many days the wind came from N, NE and so on. */ final int[] winds=new int[8]; int days; double high,low,wind,from=Double.NaN;
        int most() { int at=0; for(int i=1;i<8;i++) if(winds[i]>winds[at]) at=i; return at; }
    }
    static final int AROUND=7;
    final List<Day> days;
    Climate(List<Day> days) { this.days=days; }

    List<Day> hottest(int count) { return first(count,(a,b)->Double.compare(b.high,a.high)); }
    List<Day> coldest(int count) { return first(count,(a,b)->Double.compare(a.low,b.low)); }
    private List<Day> first(int count,java.util.Comparator<Day> order) { List<Day> all=new ArrayList<>(days); all.sort(order.thenComparing((a,b)->b.date.compareTo(a.date))); return new ArrayList<>(all.subList(0,Math.min(count,all.size()))); }

    /** Over the week before and after this day, in every one of the years. */
    Usual around(int month,int day) {
        Usual usual=new Usual(); int middle=LocalDate.of(2023,month,Math.min(day,LocalDate.of(2023,month,1).lengthOfMonth())).getDayOfYear(); double east=0,north=0; int blown=0;
        for(Day one:days) {
            int apart=Math.abs(LocalDate.of(2023,one.date.getMonthValue(),Math.min(one.date.getDayOfMonth(),LocalDate.of(2023,one.date.getMonthValue(),1).lengthOfMonth())).getDayOfYear()-middle); if(Math.min(apart,365-apart)>AROUND) continue;
            usual.days++; usual.high+=one.high; usual.low+=one.low; if(Double.isNaN(one.from) || Double.isNaN(one.wind)) continue;
            blown++; usual.wind+=one.wind; usual.winds[(int)Math.round(one.from/45)%8]++; east+=one.wind*Math.sin(Math.toRadians(one.from)); north+=one.wind*Math.cos(Math.toRadians(one.from));
        }
        if(usual.days>0) { usual.high/=usual.days; usual.low/=usual.days; } if(blown>0) { usual.wind/=blown; if(Math.hypot(east,north)>1e-9) usual.from=(Math.toDegrees(Math.atan2(east,north))+360)%360; } return usual;
    }
}

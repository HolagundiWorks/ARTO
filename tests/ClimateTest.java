package local.dashboard;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class ClimateTest {
    private static void is(Object actual,Object expected) { if(!String.valueOf(actual).equals(String.valueOf(expected))) throw new AssertionError("expected "+expected+" but was "+actual); }
    public static void main(String[] none) {
        List<Climate.Day> days=new ArrayList<>();
        for(LocalDate day=LocalDate.of(2021,1,1);day.getYear()<2026;day=day.plusDays(1)) {
            // Hottest on 1 May, coldest on 1 January; in June the wind is from the south-west, otherwise from the north-east.
            double part=Math.cos(2*Math.PI*(day.getDayOfYear()-121)/365.0); boolean june=day.getMonthValue()==6; days.add(new Climate.Day(day,30+10*part+(day.equals(LocalDate.of(2024,5,3))?5:0),15+5*part-(day.equals(LocalDate.of(2022,12,30))?9:0),june?20:8,june?225:45));
        }
        Climate all=new Climate(days); is(all.hottest(5).size(),5); is(all.hottest(1).get(0).date,"2024-05-03"); is(all.coldest(1).get(0).date,"2022-12-30");
        Climate.Usual june=all.around(6,15); is(june.days,75); is(june.winds[5],75); is(june.most(),5); is(Math.round(june.from),225); is(Math.round(june.wind),20);
        // Across the end of the year, and on a day that most years do not have.
        is(all.around(1,1).days,75); is(all.around(12,31).days,75); is(all.around(2,29).days,76); is(all.around(1,1).most(),1);
        // North from both sides of 0 degrees.
        Climate north=new Climate(java.util.Arrays.asList(new Climate.Day(LocalDate.of(2025,3,1),30,20,10,350),new Climate.Day(LocalDate.of(2025,3,2),30,20,10,10))); is(north.around(3,1).winds[0],2); is(Math.round(north.around(3,1).from)%360,0);
        is(new Climate(new ArrayList<>()).around(5,5).days,0); is(Double.isNaN(new Climate(new ArrayList<>()).around(5,5).from),true); is(new Climate(new ArrayList<>()).hottest(5).size(),0);

        // Which alert a figure gets.
        is(WeatherWords.heat(14),0); is(WeatherWords.heat(24),1); is(WeatherWords.heat(34.9),2); is(WeatherWords.heat(39.9),3); is(WeatherWords.heat(42),4); is(WeatherWords.force(16),0); is(WeatherWords.force(29),1); is(WeatherWords.force(45),2); is(WeatherWords.force(70),3);

        // The calendar: ARTO's change goes out, Google's comes in, and ARTO's wins when both changed.
        is(CalendarSync.way("Site",1,"Site",1,"Site",1),"NOTHING"); is(CalendarSync.way("Site 2",1,"Site",1,"Site",1),"PUSH"); is(CalendarSync.way("Site",1,"Site",1,"Site",5),"PULL"); is(CalendarSync.way("Site",3,"Site",1,"Site",5),"PUSH"); is(CalendarSync.way("Site",5,"Site",1,"Site",5),"NOTHING");
        for(String good:new String[]{"","+91 98765 43210","(08394) 221122"}) is(Directory.phone(good),""); for(String bad:new String[]{"12","call me","98765x43210"}) if(Directory.phone(bad).isEmpty()) throw new AssertionError(bad+" is no phone number");
        for(String[] good:new String[][]{{"gstin","29ABCDE1234F1Z5"},{"website","example.com"},{"email","a@b.in"},{"gstin",""}}) is(Directory.wrong(good[0],good[1]),""); for(String[] bad:new String[][]{{"gstin","29ABCDE1234"},{"website","none"},{"email","a.b"}}) if(Directory.wrong(bad[0],bad[1]).isEmpty()) throw new AssertionError(bad[1]);
        System.out.println("ClimateTest passed");
    }
}

package local.dashboard;

import java.math.BigDecimal;
import java.util.*;

/** The bye-laws form over ordinary, missing, broken and extreme values. */
public final class ByloFormTest {
    private static int checks;
    private static void is(boolean right,String what) { checks++; if(!right) throw new AssertionError(what); }

    private static final String[] LENGTHS={"","0","0.01","0.0000001","1","3","4.5","6","7.5","9","9.01","10","12","12+3","2×(4+5)","15","15.01","18","20","21","24","25","30","30.48","40","45","55","55.01","60","100","500","9999","10000","10000.01","99999999999999999999","-5","−3","1÷0","((","5+","abc","30'","40'6\"","10÷3×3","1,200"};
    private static final String[] AREAS={"","0","-1","50","60","99.99","100","100.01","150","200","240","240.01","250","360","400","500","750","1000","2000","4000","4000.01","12200","10000000","10000001","1e5","12×18","∞"};
    private static final String[] COUNTS={"","0","1","2","4","6","8","15","16","50","1.5","-2","1000000","1000001","3+4","x"};
    private static final String[] TEXTS={"","Plot 7","‘quoted’ <b>&","ಹೊಸಪೇಟೆ","line\nbreak"};

    private static String any(Random random,String... from) { return from[random.nextInt(from.length)]; }
    private static String value(ByloForm.Field field,Random random,boolean tame) {
        if(tame && field.group.equals(ByloForm.MORE) && random.nextInt(7)>0) return "";
        if(tame && field.key.equals("village")) return any(random,"Hampi","Kamalapura","Anegundi","Malapanagudi","Kondanayakanahalli",any(random,field.options));
        if(tame && field.key.matches("land|planning|control") && random.nextInt(3)>0) return field.options[0];
        switch(field.kind) {
            case LENGTH: return tame?String.valueOf(field.key.endsWith(".new")?"":field.key.endsWith(".cut")?"1":field.key.equals("stilt")?any(random,"","2.4","3"):field.key.equals("height")?any(random,"6","9","10","11.5","12","15","18.5","45"):field.key.contains(".")?any(random,"","6","9","12","18","30"):8+random.nextInt(60)):any(random,LENGTHS);
            case AREA: return tame?(field.key.equals("area")?"":String.valueOf(40+random.nextInt(900))):any(random,AREAS);
            case COUNT: return tame?String.valueOf(1+random.nextInt(40)):any(random,COUNTS);
            case NUMBER: return tame?"2":any(random,"","0","1.5","50","100","100.5","-1");
            case CHECK: return random.nextInt(tame?12:2)==0?(field.key.equals("complex")?"yes":""):field.key.equals("complex")?"":"yes";
            case CHOICE: return !tame && random.nextInt(8)==0?any(random,"","nonsense"):any(random,field.options);
            default: return any(random,TEXTS);
        }
    }

    private static int ready;
    private static void look(Map<String,String> values) {
        List<ByloForm.Field> fields=ByloForm.fields(values); Set<String> keys=new HashSet<>();
        for(ByloForm.Field field:fields) { is(keys.add(field.key),"twice asked "+field.key+" "+values); is(!field.label.isEmpty(),"no label"); is(field.kind!=ByloForm.Kind.CHOICE || field.options.length>0,"nothing to choose: "+field.key+" "+values); }
        ByloForm.Answer answer=ByloForm.answer(values);
        if(!answer.ready()) { is(!answer.problem.trim().isEmpty(),"silent refusal "+values); is(!answer.problem.contains("null"),answer.problem+values); is(answer.key==null || keys.contains(answer.key),"points nowhere: "+answer.key+" "+values); is(answer.rows.isEmpty(),"half an answer "+values); return; }
        ready++;
        for(ByloForm.Field field:fields) { String typed=values.getOrDefault(field.key,"").trim(); is(!field.needed || field.key.equals("name") || !typed.isEmpty(),"answered without "+field.key+" "+values); is(ByloForm.wrong(field,typed).isEmpty(),"answered with a broken "+field.key+" "+values); }
        is(answer.site.area.signum()>0 && answer.front!=null && answer.roads[answer.front.ordinal()]!=null,"no site "+values);
        if(answer.setbacks!=null) for(BigDecimal in:answer.setbacks) is(in!=null && in.signum()>=0,"setback "+Arrays.toString(answer.setbacks)+values);
        is(answer.setbacks!=null || "hospet".equals(values.get("authority")),"no setbacks "+values); boolean area=false;
        for(ByloForm.Row row:answer.rows) { is(Arrays.asList(ByloForm.GROUPS).contains(row.group) && !row.label.isEmpty() && !row.value.isEmpty(),"empty row"); is(!row.value.matches("(?s).*(null|NaN|E\\+|∞|(^| )-\\d).*") || row.value.contains("(E)"),"value "+row.label+" = "+row.value); area|=row.label.equals("Plot area"); }
        is(area || answer.setbacks==null,"no plot area");
    }

    private static Map<String,String> with(String... pairs) { Map<String,String> values=new HashMap<>(); values.put("name","Test"); for(int i=0;i<pairs.length;i+=2) values.put(pairs[i],pairs[i+1]); return values; }
    private static void expect(Map<String,String> values,String... rows) {
        ByloForm.Answer answer=ByloForm.answer(values); is(answer.ready(),answer.key+": "+answer.problem);
        for(int i=0;i<rows.length;i+=2) { String found=null; for(ByloForm.Row row:answer.rows) if(row.label.equals(rows[i])) found=row.value; is(found!=null && found.startsWith(rows[i+1]),rows[i]+" is "+found+", not "+rows[i+1]); }
    }
    private static void refused(Map<String,String> values,String key,String words) { ByloForm.Answer answer=ByloForm.answer(values); is(!answer.ready() && Objects.equals(answer.key,key) && answer.problem.contains(words),answer.key+": "+answer.problem+" for "+key+": "+words); }
    private static Map<String,String> but(Map<String,String> values,String... pairs) { Map<String,String> made=new HashMap<>(values); for(int i=0;i<pairs.length;i+=2) made.put(pairs[i],pairs[i+1]); return made; }

    public static void main(String[] arguments) {
        // Worked by hand from the tables.
        Map<String,String> hospet=with("authority","hospet","ns","18","ew","12","height","10","N.width","9","use","Commercial · retail","parking","250");
        expect(hospet,"Plot area","216.00 m²","FAR","1.25","FAR floor area","270.00 m²","Plot coverage","65%","Car spaces by occupancy","3","Minimum corridor width","2.00 m","North · Front","2.00 m","South · Rear","1.50 m","East · Left","1.00 m","West · Right","1.50 m");
        expect(but(hospet,"N.new","12"),"North road cut into the plot","1.50 m · half","Plot area","198.00 m²");
        expect(but(hospet,"N.new","12","N.cut","2"),"North road cut into the plot","2.00 m · as surveyed","Plot area","192.00 m²");
        expect(but(hospet,"ns","30'","ew","40'"),"Plot area","111.48 m²"); expect(but(hospet,"ns","(5+4)×2"),"Plot area","216.00 m²");
        refused(but(hospet,"ns",""),"ns","Enter"); refused(but(hospet,"ns","0"),"ns","more than zero"); refused(but(hospet,"ns","-4"),"ns","negative"); refused(but(hospet,"ns","4+"),"ns","not complete"); refused(but(hospet,"ns","1÷0"),"ns","not complete"); refused(but(hospet,"ns","20000"),"ns","practical");
        refused(but(hospet,"E.width","9"),"front","primary front"); expect(but(hospet,"E.width","9","front","East"),"East · Front",""); refused(but(hospet,"N.width",""),"N.width","at least one road"); refused(but(hospet,"N.new","8"),"N.new","cannot be smaller"); refused(but(hospet,"N.new","60"),"N.new","positive site");
        expect(but(hospet,"front","South"),"North · Front","");
        Map<String,String> bengaluru=with("authority","bbmp","ns","12.2","ew","9.1","height","9","N.width","9","corporation","Central","zone","Residential (Main)","ring","Ring II","side","Left","use","Single-family dwelling");
        expect(bengaluru,"Base FAR","1.75","Front setback","0.90 m","Rear setback","0.70 m","Left setback","0.70 m","Right setback","0.00 m"); refused(but(bengaluru,"stilt","3.5"),"stilt","at most 3 m"); refused(but(bengaluru,"stilt","2.5","height","2.5"),"stilt","below the building height"); refused(but(bengaluru,"ns","500","ew","500"),"ns","4,000"); refused(but(bengaluru,"complex","yes"),"complex","Refer");
        // The left of a plot fronting north is its east.
        is(ByloForm.answer(bengaluru).setbacks[1].compareTo(new BigDecimal("0.7"))==0,"left of a north front");
        Map<String,String> mysuru=with("authority","mysuru","confirmed","yes","ns","18","ew","12","height","7","S.width","9","floor","150"); expect(mysuru,"Base FAR","1.50","Maximum coverage","75%"); refused(but(mysuru,"confirmed",""),"confirmed","mapped residential"); refused(but(mysuru,"floor",""),"floor","Enter");
        Map<String,String> outside=with("authority","karnataka","outside","yes","ns","20","ew","15","height","9","W.width","12","use","Single dwelling"); expect(but(outside,"far","1.5","limits","Order 7"),"FAR","1.50 · Authority"); refused(but(outside,"far","1.5"),"limits","reference"); refused(but(outside,"evSpaces","10"),"evShare","Enter"); expect(but(outside,"evSpaces","11","evShare","20","evSource","Order 8"),"EV charging","3 spaces"); refused(but(outside,"courtWidth","3"),"courtDepth","Enter");
        refused(with(),"authority","Choose"); refused(with("authority","atlantis"),"authority","Choose"); is(ByloForm.answer(new HashMap<>()).problem!=null,"nothing at all");

        int most=Integer.getInteger("many",20000); long begun=System.currentTimeMillis(); StringBuilder shares=new StringBuilder();
        for(ByloForm.Authority at:ByloForm.AUTHORITIES) {
            if(!at.id.matches(System.getProperty("only",".*"))) continue;
            Random random=new Random(at.id.hashCode()); ready=0;
            for(int i=0;i<most;i++) {
                boolean tame=i%3!=0; Map<String,String> values=new HashMap<>(); values.put("authority",at.id); Set<String> asked=new HashSet<>(Collections.singleton("authority"));
                // What is asked depends on what was answered, so it is filled in as on the phone.
                for(int go=0;go<6;go++) { boolean more=false; for(ByloForm.Field field:ByloForm.fields(values)) if(asked.add(field.key)) { values.put(field.key,value(field,random,tame)); more=true; } if(!more) break; }
                look(values);
                // Another authority chosen later finds the values of the first.
                if(i%10==0) { values.put("authority",ByloForm.AUTHORITIES.get(random.nextInt(ByloForm.AUTHORITIES.size())).id); look(values); }
            }
            is(ready>most/200,at.id+" was hardly ever answered: "+ready); shares.append(' ').append(at.id).append(' ').append(100*ready/most).append('%');
        }
        System.out.println("Bye-law form: "+checks+" checks passed in "+(System.currentTimeMillis()-begun)/1000+" s; answered"+shares);
    }
}

package local.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One thing kept of a project: a drawing, a query, a day on site, an invoice. What each kind asks for and the steps it goes through are told here alone. */
final class Record {
    enum Type { WORDS, TEXT, NUMBER, MONEY, DATE, CHOICE, WHO, FILE }
    static final class Field {
        final String key,name; final Type type; final String[] options;
        Field(String key,String name,Type type,String... options) { this.key=key; this.name=name; this.type=type; this.options=options; }
    }
    private static Field words(String key,String name) { return new Field(key,name,Type.WORDS); }
    private static Field text(String key,String name) { return new Field(key,name,Type.TEXT); }
    private static Field date(String key,String name) { return new Field(key,name,Type.DATE); }
    private static Field who(String key,String name) { return new Field(key,name,Type.WHO); }
    private static Field pick(String key,String name,String... options) { return new Field(key,name,Type.CHOICE,options); }
    private static final Field TRADE=pick("discipline","Discipline","Architecture","Structure","Electrical","Plumbing","HVAC","Interiors","Landscape","Other"), PRIORITY=pick("priority","Priority","Normal","Attention","Critical");

    /** Where in a project a kind stands. */
    enum Group { OVERVIEW, WORK, SITE, FEES }

    /** `steps` are written "from:to,to"; the first is where one begins. `ended` are those with nothing left to do. */
    enum Kind {
        BRIEF(Group.OVERVIEW,"Brief","brief","","","",null,
            words("type","Project type"),date("start","Start"),date("finish","Completion wanted"),words("plot","Plot area"),words("built","Built-up area"),text("objectives","What the client wants"),text("needs","Rooms and requirements"),text("taste","Design preferences"),text("limits","Budget and constraints"),
            words("orientation","Orientation"),words("access","Access and road"),text("existing","Existing on site"),text("around","Surroundings"),words("levels","Levels and soil"),words("services","Water, power, drainage"),words("trees","Trees and planting"),text("legal","Title and planning information")),
        TASK(Group.WORK,"Tasks","task","","To do:Doing,Done|Doing:Done,To do|Done:To do","Done",null,who("who","By whom"),date("due","By when"),PRIORITY,text("notes","Notes")),
        DRAWING(Group.WORK,"Drawings","drawing","","In progress:For review,Issued|For review:Issued,In progress|Issued:In progress,Superseded|Superseded:In progress","Issued,Superseded",
            new Lines("Revisions","revision",words("code","Revision"),date("date","Date"),pick("for","Issued for","Approval","Construction","Information","Tender","As built"),words("what","What changed"),new Field("file","File",Type.FILE)),words("number","Drawing number"),TRADE,date("due","By when"),text("notes","Notes")),
        TRANSMITTAL(Group.WORK,"Transmittals","transmittal","TR","Draft:Issued|Issued:Acknowledged,Draft|Acknowledged:","Acknowledged",
            new Lines("Drawings","drawing",words("name","Drawing"),words("code","Revision"),words("copies","Copies")),words("number","Number"),who("who","To"),date("date","Date"),pick("for","Purpose","Approval","Construction","Information","Tender","As built"),text("notes","Notes")),
        APPROVAL(Group.WORK,"Approvals","approval","","To apply:Submitted|Submitted:Query raised,Approved,Rejected|Query raised:Submitted|Rejected:Submitted|Approved:","Approved",null,words("authority","Authority"),words("number","File number"),date("submitted","Submitted on"),date("due","Expected by"),date("approved","Approved on"),date("until","Valid until"),text("notes","Remarks")),
        DECISION(Group.WORK,"Decisions","decision","","Pending:Decided|Decided:Pending","Decided",null,text("needed","What has to be decided"),who("who","From whom"),date("due","By when"),text("impact","What it affects"),text("answer","Decision")),
        ACTIVITY(Group.WORK,"Programme","activity","","Not started:In progress|In progress:Finished,Not started|Finished:In progress","Finished",null,date("start","Start"),date("due","Finish"),new Field("progress","Progress %",Type.NUMBER),who("who","By whom"),text("notes","Notes")),
        SELECTION(Group.WORK,"Selections","selection","","Proposed:Approved,Rejected|Approved:Ordered|Ordered:Delivered|Rejected:Proposed|Delivered:","Delivered,Rejected",null,words("make","Make"),text("spec","Specification"),new Field("quantity","Quantity",Type.NUMBER),words("unit","Unit"),who("who","Supplier"),date("due","Needed by"),text("notes","Remarks")),
        LETTER(Group.WORK,"Letters","letter","","Draft:Sent|Sent:Draft","Draft,Sent",null,who("who","To"),text("address","Address"),date("date","Date"),text("body","Letter")),
        DAILY(Group.SITE,"Daily site log","day","","","",null,date("date","Date"),words("weather","Weather"),text("people","Labour and staff"),text("work","Work done"),text("materials","Materials received"),text("delays","Delays and hindrances"),text("safety","Safety"),text("next","Plan for the next day")),
        QUERY(Group.SITE,"Queries","query","RFI","Draft:Open|Open:Answered|Answered:Closed,Open|Closed:","Closed",null,words("number","Number"),text("question","Question"),TRADE,words("place","Location"),who("who","To"),date("due","Answer by"),PRIORITY,text("answer","Answer")),
        SUBMITTAL(Group.SITE,"Submittals","submittal","SUB","Received:Under review|Under review:Approved,Approved as noted,Revise and resubmit|Revise and resubmit:Received|Approved:|Approved as noted:","Approved,Approved as noted",null,words("number","Number"),text("what","What was submitted"),TRADE,who("who","From"),date("date","Received on"),date("due","Review by"),text("answer","Review remarks")),
        INSTRUCTION(Group.SITE,"Site instructions","instruction","SI","Draft:Issued|Issued:Acknowledged|Acknowledged:Complied|Complied:Closed,Issued|Closed:","Closed",null,words("number","Number"),text("what","Instruction"),words("place","Location"),who("who","To"),date("date","Date"),date("due","Comply by"),PRIORITY,text("answer","Compliance")),
        ORDER(Group.SITE,"Material orders","order","MO","Draft:Issued|Issued:Part received,Received|Part received:Received|Received:","Received",
            new Lines("Materials","material",words("name","Material"),words("spec","Specification"),new Field("quantity","Quantity",Type.NUMBER),words("unit","Unit"),words("notes","Remarks")),words("number","Number"),who("who","Supplier"),date("date","Date"),date("due","Needed by"),text("notes","Notes")),
        LEVEL(Group.SITE,"Levels and rooms","level","","","",new Lines("Rooms","room",words("name","Room"))),
        PROPOSAL(Group.FEES,"Fee proposals","proposal","","Draft:Sent|Sent:Accepted,Declined,Draft|Accepted:|Declined:Draft","Accepted,Declined",
            new Lines("Stages","stage",words("name","Stage"),new Field("percent","% of the fee by then",Type.NUMBER)),date("date","Date"),pick("basis","Fee is",Fees.LUMP,Fees.AREA,Fees.COST),new Field("rate","Fee or rate",Type.MONEY),new Field("quantity","Area or cost of works",Type.NUMBER),words("area","Which area counts"),text("scope","Scope"),text("without","Not included"),text("terms","Terms")),
        INVOICE(Group.FEES,"Invoices","invoice","INV","Draft:Sent,Cancelled|Sent:Draft,Cancelled|Cancelled:Draft","Cancelled",
            new Lines("Receipts","receipt",date("date","Date"),new Field("amount","Received",Type.MONEY),new Field("tds","Tax deducted (TDS)",Type.MONEY),words("reference","Reference")),words("number","Number"),date("date","Date"),new Field("amount","Amount",Type.MONEY),date("due","Due by"),text("notes","Notes")),
        TIME(Group.FEES,"Time spent","entry","","","",null,date("date","Date"),new Field("hours","Hours",Type.NUMBER),who("who","By whom"),text("notes","Notes"));

        final Group group; final String many,one,prefix; final Field[] fields; final Lines lines; private final Map<String,List<String>> steps=new LinkedHashMap<>(); private final List<String> ended;
        Kind(Group group,String many,String one,String prefix,String steps,String ended,Lines lines,Field... fields) {
            this.group=group; this.many=many; this.one=one; this.prefix=prefix; this.lines=lines; this.fields=fields; this.ended=ended.isEmpty()?new ArrayList<>():Arrays.asList(ended.split(","));
            if(!steps.isEmpty()) for(String step:steps.split("\\|")) { int at=step.indexOf(':'); this.steps.put(step.substring(0,at),at==step.length()-1?new ArrayList<>():Arrays.asList(step.substring(at+1).split(","))); }
        }
        List<String> statuses() { return new ArrayList<>(steps.keySet()); }
        List<String> next(String from) { return steps.getOrDefault(from,new ArrayList<>()); }
        String first() { return steps.isEmpty()?"":steps.keySet().iterator().next(); }
        boolean ended(String status) { return steps.isEmpty() || ended.contains(status); }
        Field field(String key) { for(Field one:fields) if(one.key.equals(key)) return one; return null; }
        /** A project has only one of it, begun without a name. */
        boolean single() { return this==BRIEF; }
        /** Known by its day rather than by a name. */
        boolean dated() { return this==DAILY; }
        /** A list of them says something on paper. */
        boolean listed() { return this!=BRIEF && this!=LETTER && this!=LEVEL && this!=DAILY && this!=PROPOSAL; }
        String title() { return this==QUERY?"Query (RFI)":this==DAILY?"Daily site report":this==ORDER?"Material order":this==INSTRUCTION?"Site instruction":this==PROPOSAL?"Fee proposal":this==TIME?"Time spent":this==BRIEF?"Project brief":Character.toUpperCase(one.charAt(0))+one.substring(1); }
    }
    /** What one kind has a list of. */
    static final class Lines { final String many,one; final Field[] fields; Lines(String many,String one,Field... fields) { this.many=many; this.one=one; this.fields=fields; } }

    final String id,project; final Kind kind; final long made; String title="",status;
    final Map<String,String> facts=new LinkedHashMap<>(); final List<Map<String,String>> lines=new ArrayList<>();
    /** Each step taken: the time, and where it led. */
    final List<String[]> history=new ArrayList<>();
    Record(String id,String project,Kind kind,long made) { this.id=id; this.project=project; this.kind=kind; this.made=made; status=kind.first(); }

    String get(String key) { return facts.getOrDefault(key,""); }
    void set(String key,String value) { if(value.isEmpty()) facts.remove(key); else facts.put(key,value); }
    static LocalDate day(String text) { try { return text.isEmpty()?null:LocalDate.parse(text); } catch(DateTimeParseException damaged) { return null; } }
    static BigDecimal number(String text) { try { return text.isEmpty()?null:new BigDecimal(text); } catch(NumberFormatException damaged) { return null; } }

    String name() {
        if(kind.single()) return kind.title(); if(kind.dated()) { LocalDate day=day(get("date")); return day==null?kind.title():WEEKDAY.format(day); }
        String number=get("number"); return number.isEmpty()?title:title.isEmpty()?number:number+" · "+title;
    }
    /** Nothing more has to be done about it. An invoice is over once it is paid. */
    boolean over() { return kind==Kind.INVOICE?kind.ended(status) || status.equals("Sent") && Fees.due(this).signum()<=0:kind.ended(status); }
    /** In words, as a list shows it. */
    String state() { return kind==Kind.INVOICE && status.equals("Sent")?over()?"Paid":Fees.paid(this).signum()>0?"Part paid":"Sent":status; }
    boolean late(LocalDate today) { LocalDate by=day(get("due")); return !over() && !(kind==Kind.INVOICE && status.equals("Draft")) && by!=null && by.isBefore(today); }
    boolean critical() { return !over() && get("priority").equals("Critical"); }
    /** Late, critical, or due within the week. A programme says when work ends, not that somebody waits. */
    boolean presses(LocalDate today) { LocalDate by=day(get("due")); return !over() && !(kind==Kind.INVOICE && status.equals("Draft")) && (critical() || by!=null && !by.isAfter(today.plusDays(7))); }

    /** What is missing for this step, or nothing. */
    String missing(String to) {
        if(kind==Kind.DECISION && to.equals("Decided") && get("answer").isEmpty()) return "Write the decision first";
        if(kind==Kind.QUERY && to.equals("Open") && get("question").isEmpty()) return "Write the question first";
        if(kind==Kind.QUERY && to.equals("Answered") && get("answer").isEmpty()) return "Write the answer first";
        if(kind==Kind.INSTRUCTION && to.equals("Issued") && get("what").isEmpty()) return "Write the instruction first";
        if(kind==Kind.SUBMITTAL && (to.equals("Revise and resubmit") || to.equals("Approved as noted")) && get("answer").isEmpty()) return "Write the review remarks first";
        if(kind==Kind.DRAWING && to.equals("Issued") && lines.isEmpty()) return "Add a revision first";
        if((kind==Kind.TRANSMITTAL || kind==Kind.ORDER) && to.equals("Issued")) return get("who").isEmpty()?kind==Kind.ORDER?"Choose the supplier first":"Choose who it goes to first":lines.isEmpty()?"Add the "+kind.lines.many.toLowerCase(Locale.ENGLISH)+" first":"";
        if(kind==Kind.PROPOSAL && (to.equals("Sent") || to.equals("Accepted"))) return Fees.wrong(this,true);
        if(kind==Kind.INVOICE && to.equals("Sent")) { BigDecimal amount=number(get("amount")); return amount==null || amount.signum()<=0?"Enter the amount first":""; }
        return "";
    }
    /** Takes a step, and keeps when. The day goes where the kind has a place for it and none is there yet. */
    void step(String to,long now,LocalDate today) {
        if(!kind.next(status).contains(to)) throw new IllegalArgumentException(status+" to "+to); status=to; history.add(new String[]{String.valueOf(now),to});
        String key=kind==Kind.APPROVAL?to.equals("Submitted")?"submitted":to.equals("Approved")?"approved":"":to.equals("Issued") || to.equals("Sent")?"date":""; if(!key.isEmpty() && kind.field(key)!=null && get(key).isEmpty()) set(key,today.toString());
        if(kind==Kind.ACTIVITY && to.equals("Finished")) set("progress","100");
    }
    /** The number after the highest of these, such as RFI-004. */
    static String next(Kind kind,List<Record> all) {
        if(kind.prefix.isEmpty()) return ""; int most=0; for(Record one:all) if(one.kind==kind) { String number=one.get("number"); if(number.matches(kind.prefix+"-\\d{1,6}")) most=Math.max(most,Integer.parseInt(number.substring(kind.prefix.length()+1))); } return String.format(Locale.ENGLISH,"%s-%03d",kind.prefix,most+1);
    }
    /** The revision after this one: B after A, R3 after R2. */
    static String following(String code) {
        if(code.isEmpty()) return "A"; char last=code.charAt(code.length()-1); if(last>='A' && last<'Z' || last>='a' && last<'z') return code.substring(0,code.length()-1)+(char)(last+1);
        int at=code.length(); while(at>0 && Character.isDigit(code.charAt(at-1))) at--; if(at==code.length() || code.length()-at>8) return ""; String next=String.valueOf(Integer.parseInt(code.substring(at))+1); while(next.length()<code.length()-at) next="0"+next; return code.substring(0,at)+next;
    }
    /** The last of a drawing's revisions, or nothing. */
    String revision() { return lines.isEmpty()?"":lines.get(lines.size()-1).getOrDefault("code",""); }

    private static final DateTimeFormatter SHORT=DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH),LONG=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH),WEEKDAY=DateTimeFormatter.ofPattern("EEE, d MMM yyyy",Locale.ENGLISH);
    static String day(LocalDate day,LocalDate today) { return (day.getYear()==today.getYear()?SHORT:LONG).format(day); }
    /** Under the name in a list: whose it is, by when, and what matters most of its kind. */
    String about(String me,LocalDate today) {
        String who=get("who").equals(Report.ME)?me:get("who"); LocalDate by=day(get("due")); String when=by==null || over()?"":"by "+day(by,today);
        switch(kind) {
            case DRAWING: return join(get("discipline"),revision().isEmpty()?"":"Rev "+revision(),when);
            case TRANSMITTAL: return join(who,count(lines.size(),"drawing"),get("for").isEmpty()?"":"for "+get("for").toLowerCase(Locale.ENGLISH));
            case APPROVAL: return join(get("authority"),get("number"),when);
            case ACTIVITY: return join(who,get("progress").isEmpty()?"":get("progress")+"%",when);
            case SELECTION: return join(get("make"),(get("quantity")+" "+get("unit")).trim(),when);
            case LETTER: { LocalDate day=day(get("date")); return join(who,day==null?"":day(day,today)); }
            case DAILY: return join(get("weather"),get("work").replace('\n',' '));
            case ORDER: return join(who,count(lines.size(),"material"),when);
            case LEVEL: { StringBuilder all=new StringBuilder(); for(Map<String,String> one:lines) all.append(all.length()==0?"":", ").append(one.getOrDefault("name","")); return all.toString(); }
            case PROPOSAL: { BigDecimal fee=Fees.amount(this); return fee==null?"":Fees.money(fee); }
            case INVOICE: { BigDecimal amount=number(get("amount")); return join(amount==null?"":Fees.money(amount),status.equals("Sent") && !over()?Fees.money(Fees.due(this))+" due":"",when); }
            case TIME: { LocalDate day=day(get("date")); return join(get("hours").isEmpty()?"":get("hours")+" h",who,day==null?"":day(day,today)); }
            default: return join(who,when);
        }
    }
    /** Of one line in the list a record has: its name, and what is under it. */
    static String[] line(Kind kind,Map<String,String> one,LocalDate today) {
        LocalDate day=day(one.getOrDefault("date","")); String when=day==null?"":day(day,today),name=one.getOrDefault("name",""),code=one.getOrDefault("code","");
        switch(kind) {
            case DRAWING: return new String[]{"Rev "+code,join(when,one.getOrDefault("for",""),one.getOrDefault("what",""))};
            case TRANSMITTAL: return new String[]{name,join(code.isEmpty()?"":"Rev "+code,one.getOrDefault("copies","").isEmpty()?"":one.get("copies")+" copies")};
            case ORDER: return new String[]{name,join((one.getOrDefault("quantity","")+" "+one.getOrDefault("unit","")).trim(),one.getOrDefault("spec",""),one.getOrDefault("notes",""))};
            case PROPOSAL: return new String[]{name,one.getOrDefault("percent","").isEmpty()?"":one.get("percent")+"% by then"};
            case INVOICE: { BigDecimal got=number(one.getOrDefault("amount","")),tds=number(one.getOrDefault("tds","")); return new String[]{Fees.money(got==null?BigDecimal.ZERO:got),join(when,tds==null || tds.signum()==0?"":Fees.money(tds)+" TDS",one.getOrDefault("reference",""))}; }
            default: return new String[]{name,""};
        }
    }
    /** As a project's task stands among all tasks. */
    String task(String project) { StringBuilder words=new StringBuilder(title); String who=get("who"); LocalDate by=day(get("due")); if(!mine()) words.append(" · ").append(who); if(by!=null) words.append(" · by ").append(LONG.format(by)); return (project.isEmpty()?words:words.append(" · ").append(project)).toString(); }
    boolean mine() { return get("who").isEmpty() || get("who").equals(Report.ME); }

    private static String count(int many,String one) { return many==0?"":many==1?"1 "+one:many+" "+one+"s"; }
    static String join(String... parts) { StringBuilder all=new StringBuilder(); for(String part:parts) if(!part.isEmpty()) all.append(all.length()==0?"":" · ").append(part); return all.toString(); }

    /** The sums of fee proposals and invoices, before tax. */
    static final class Fees {
        static final String LUMP="Lump sum",AREA="Per square foot",COST="Percentage of the works";
        private Fees() { }
        /** The whole fee, or null while something is missing. */
        static BigDecimal amount(Record of) {
            BigDecimal rate=number(of.get("rate")),quantity=number(of.get("quantity")); if(rate==null || rate.signum()<=0) return null; String basis=of.get("basis");
            if(basis.equals(AREA) || basis.equals(COST)) { if(quantity==null || quantity.signum()<=0) return null; rate=rate.multiply(quantity); if(basis.equals(COST)) rate=rate.movePointLeft(2); } return rate.setScale(2,RoundingMode.HALF_UP);
        }
        /** What keeps a proposal from going out, or nothing. */
        static String wrong(Record of,boolean whole) {
            if(of.get("basis").isEmpty()) return "Choose how the fee is worked out"; if(of.get("basis").equals(COST)) { BigDecimal rate=number(of.get("rate")); if(rate!=null && rate.compareTo(new BigDecimal(100))>0) return "The percentage is over 100"; }
            if(amount(of)==null) return of.get("basis").equals(LUMP)?"Enter the fee":"Enter the rate and the "+(of.get("basis").equals(AREA)?"area":"cost of the works");
            BigDecimal before=BigDecimal.ZERO; for(Map<String,String> one:of.lines) { BigDecimal percent=number(one.getOrDefault("percent","")); if(percent==null || percent.compareTo(before)<=0 || percent.compareTo(new BigDecimal(100))>0) return "Each stage needs a higher % than the one before it"; before=percent; }
            if(before.compareTo(new BigDecimal(100))!=0) return "The last stage has to come to 100%"; if(!whole) return "";
            if(of.get("scope").isEmpty()) return "Write the scope first"; for(String key:new String[]{"scope","without","terms","area"}) if(of.get(key).matches("(?s).*\\[[^\\]]*\\].*")) return "Fill in what stands in [brackets] first"; return "";
        }
        /** What falls due at each stage: the part up to it, less the part up to the one before. They come to exactly the fee. */
        static List<BigDecimal> stages(Record of) {
            List<BigDecimal> all=new ArrayList<>(); BigDecimal fee=amount(of),before=BigDecimal.ZERO.setScale(2); if(fee==null) return all;
            for(Map<String,String> one:of.lines) { BigDecimal percent=number(one.getOrDefault("percent","")),now=percent==null?before:fee.multiply(percent).movePointLeft(2).setScale(2,RoundingMode.HALF_UP); all.add(now.subtract(before)); before=now; } return all;
        }
        private static BigDecimal sum(Record of,String key) { BigDecimal all=BigDecimal.ZERO.setScale(2); for(Map<String,String> one:of.lines) { BigDecimal value=number(one.getOrDefault(key,"")); if(value!=null) all=all.add(value); } return all.setScale(2,RoundingMode.HALF_UP); }
        static BigDecimal received(Record invoice) { return sum(invoice,"amount"); }
        static BigDecimal deducted(Record invoice) { return sum(invoice,"tds"); }
        /** Tax the client deducted counts as paid: it was paid for the architect. */
        static BigDecimal paid(Record invoice) { return received(invoice).add(deducted(invoice)); }
        static BigDecimal due(Record invoice) { BigDecimal amount=number(invoice.get("amount")); return (amount==null?BigDecimal.ZERO:amount).setScale(2,RoundingMode.HALF_UP).subtract(paid(invoice)); }
        /** Billed, received and still due, of the invoices that were sent. */
        static BigDecimal[] totals(List<Record> invoices) {
            BigDecimal billed=BigDecimal.ZERO,got=BigDecimal.ZERO; for(Record one:invoices) if(one.kind==Kind.INVOICE && one.status.equals("Sent")) { BigDecimal amount=number(one.get("amount")); if(amount!=null) billed=billed.add(amount); got=got.add(paid(one)); } return new BigDecimal[]{billed,got,billed.subtract(got)};
        }
        /** In lakhs and crores, with paise only where there are some. */
        static String money(BigDecimal amount) {
            String plain=amount.abs().setScale(2,RoundingMode.HALF_UP).toPlainString(),paise=plain.substring(plain.length()-2),whole=plain.substring(0,plain.length()-3); StringBuilder made=new StringBuilder();
            for(int i=0;i<whole.length();i++) { int left=whole.length()-i; if(i>0 && (left==3 || left>3 && left%2==1)) made.append(','); made.append(whole.charAt(i)); }
            return (amount.signum()<0?"−":"")+"₹"+made+(paise.equals("00")?"":"."+paise);
        }
    }
}

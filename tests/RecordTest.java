package local.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The steps of every kind of record, what is late, numbers, and the sums of fees. */
public final class RecordTest {
    private static void yes(String what,boolean so) { if(!so) throw new AssertionError(what); }
    private static void same(String what,Object is,Object should) { if(!should.equals(is)) throw new AssertionError(what+": "+is+", not "+should); }
    private static Record made(Record.Kind kind,String title) { Record one=new Record(title,"p",kind,0); one.title=title; return one; }
    private static void line(Record of,String... pairs) { Map<String,String> one=new LinkedHashMap<>(); for(int i=0;i<pairs.length;i+=2) one.put(pairs[i],pairs[i+1]); of.lines.add(one); }

    public static void main(String[] none) {
        LocalDate today=LocalDate.of(2026,12,25);
        for(Record.Kind kind:Record.Kind.values()) {
            Set<String> keys=new HashSet<>(); for(Record.Field one:kind.fields) { yes(kind+" asks twice for "+one.key,keys.add(one.key)); yes(kind+" choices",one.type!=Record.Type.CHOICE || one.options.length>1); }
            List<String> all=kind.statuses(); for(String from:all) for(String to:kind.next(from)) yes(kind+" leads to "+to,all.contains(to)); if(all.isEmpty()) { yes(kind+" is over",made(kind,"x").over()); continue; }
            Set<String> reached=new HashSet<>(Arrays.asList(kind.first())); List<String> way=new ArrayList<>(reached); while(!way.isEmpty()) for(String to:kind.next(way.remove(0))) if(reached.add(to)) way.add(to); same(kind+" reaches all",reached,new HashSet<>(all));
            boolean ends=false; for(String one:all) ends|=kind.ended(one); yes(kind+" can end",ends); for(String one:all) yes(kind+" is not stuck at "+one,kind.ended(one) || !kind.next(one).isEmpty());
        }

        Record query=made(Record.Kind.QUERY,"Beam depth"); query.set("number","RFI-001"); same("name",query.name(),"RFI-001 · Beam depth"); same("needs its question",query.missing("Open"),"Write the question first"); query.set("question","?"); same("then none",query.missing("Open"),""); query.step("Open",1,today);
        same("needs an answer",query.missing("Answered"),"Write the answer first"); query.set("due","2026-12-24"); yes("late",query.late(today)); yes("presses",query.presses(today)); query.set("due","2026-12-25"); yes("today is not late",!query.late(today)); query.set("due","2027-01-02"); yes("next week does not press",!query.presses(today)); query.set("priority","Critical"); yes("critical does",query.presses(today));
        try { query.step("Closed",2,today); yes("no leaping",false); } catch(IllegalArgumentException right) { } query.step("Answered",2,today); query.step("Closed",3,today); yes("closed rests",query.over() && !query.presses(today)); same("history",query.history.size(),3);
        same("first number",Record.next(Record.Kind.QUERY,new ArrayList<>()),"RFI-001"); query.set("number","RFI-009"); Record other=made(Record.Kind.QUERY,"b"); other.set("number","my own"); same("next number",Record.next(Record.Kind.QUERY,Arrays.asList(other,query)),"RFI-010"); same("a drawing has its own",Record.next(Record.Kind.DRAWING,new ArrayList<>()),"");

        Record drawing=made(Record.Kind.DRAWING,"Ground floor plan"); drawing.set("number","A-101"); yes("no issue without a revision",!drawing.missing("Issued").isEmpty()); line(drawing,"code","A"); line(drawing,"code","B","date","2026-12-20","for","Construction"); same("last revision",drawing.revision(),"B"); same("about",drawing.about("Me",today),"Rev B"); same("its line",Arrays.asList(Record.line(drawing.kind,drawing.lines.get(1),today)),Arrays.asList("Rev B","20 Dec · Construction"));
        same("letters",Record.following("A"),"B"); same("figures",Record.following("R09"),"R10"); same("none yet",Record.following(""),"A"); same("after the last letter",Record.following("Z"),""); same("zero",Record.following("0"),"1");
        Record approval=made(Record.Kind.APPROVAL,"Plan sanction"); approval.step("Submitted",1,today); same("dated",approval.get("submitted"),"2026-12-25"); Record day=made(Record.Kind.DAILY,""); day.set("date","2026-12-25"); same("a day",day.name(),"Fri, 25 Dec 2026"); day.set("date","soon"); same("damaged",day.name(),"Daily site report");
        Record task=made(Record.Kind.TASK,"Send drawings"); task.set("who","Ravi"); task.set("due","2026-12-31"); same("in the tasks",task.task("Villa"),"Send drawings · Ravi · by 31 Dec 2026 · Villa"); task.set("who",Report.ME); yes("mine",task.mine()); task.step("Done",1,today); task.step("To do",2,today); yes("open again",!task.over());

        same("lakhs",Record.Fees.money(new BigDecimal("1234567.5")),"₹12,34,567.50"); same("thousand",Record.Fees.money(new BigDecimal("1000")),"₹1,000"); same("lakh",Record.Fees.money(new BigDecimal("100000")),"₹1,00,000"); same("crore",Record.Fees.money(new BigDecimal("10000000")),"₹1,00,00,000"); same("small",Record.Fees.money(new BigDecimal("0")),"₹0"); same("less",Record.Fees.money(new BigDecimal("-500.05")),"−₹500.05");
        for(int service=0;service<ProposalText.SERVICES.length;service++) {
            Record fee=made(Record.Kind.PROPOSAL,"x"); ProposalText.fill(fee,service); same("no fee yet",Record.Fees.wrong(fee,false),"Enter the fee"); fee.set("rate","100001"); same("stages in order",Record.Fees.wrong(fee,false),""); BigDecimal sum=BigDecimal.ZERO; for(BigDecimal one:Record.Fees.stages(fee)) { yes("each is something",one.signum()>0); sum=sum.add(one); } same("they come to the fee",sum,new BigDecimal("100001.00")); yes("not out with brackets or without scope",!Record.Fees.wrong(fee,true).isEmpty());
        }
        Record fee=made(Record.Kind.PROPOSAL,"x"); ProposalText.fill(fee,0); fee.set("rate","50"); fee.set("basis",Record.Fees.AREA); yes("area missing",Record.Fees.amount(fee)==null); fee.set("quantity","2400"); same("by area",Record.Fees.amount(fee),new BigDecimal("120000.00")); fee.set("basis",Record.Fees.COST); fee.set("rate","5"); fee.set("quantity","1000000"); same("by cost",Record.Fees.amount(fee),new BigDecimal("50000.00")); fee.set("rate","101"); same("too much",Record.Fees.wrong(fee,false),"The percentage is over 100"); fee.set("rate","5");
        fee.lines.get(2).put("percent","15"); yes("out of order",!Record.Fees.wrong(fee,false).isEmpty()); fee.lines.clear(); yes("no stages",!Record.Fees.wrong(fee,false).isEmpty());

        Record invoice=made(Record.Kind.INVOICE,"Concept"); yes("no amount",!invoice.missing("Sent").isEmpty()); invoice.set("amount","50000"); invoice.set("due","2026-12-01"); yes("a draft is not late",!invoice.late(today)); invoice.step("Sent",1,today); yes("unpaid is late",invoice.late(today)); same("sent on",invoice.get("date"),"2026-12-25"); line(invoice,"amount","20000"); same("part",invoice.state(),"Part paid"); line(invoice,"amount","25000","tds","5000"); same("nothing due",Record.Fees.due(invoice),new BigDecimal("0.00")); same("paid",invoice.state(),"Paid"); yes("paid is not late",!invoice.late(today) && invoice.over());
        Record draft=made(Record.Kind.INVOICE,"y"); draft.set("amount","7"); BigDecimal[] sums=Record.Fees.totals(Arrays.asList(invoice,draft)); yes("drafts are not counted",sums[0].compareTo(new BigDecimal(50000))==0 && sums[2].signum()==0); draft.set("amount","damaged"); same("damaged amount",Record.Fees.due(draft),new BigDecimal("0.00"));
    }
}

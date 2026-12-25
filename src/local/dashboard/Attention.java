package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What cannot wait, out of every project that is not finished: late, critical, or due within the week. */
final class Attention {
    static final class One {
        final Directory.Entry project; final Record record; final Report report; final String name,about; final LocalDate by; final boolean late,critical;
        One(Directory.Entry project,Record record,Report report,String name,String about,LocalDate by,boolean late,boolean critical) { this.project=project; this.record=record; this.report=report; this.name=name; this.about=about; this.by=by; this.late=late; this.critical=critical; }
    }
    private Attention() { }

    static List<One> all(Context context) {
        LocalDate today=LocalDate.now(PersonalData.HOSPET); Map<String,Directory.Entry> projects=new HashMap<>(); for(Directory.Entry one:new Directory(context).all(Directory.Kind.PROJECT)) if(!one.get("stage").equals("Completed")) projects.put(one.id,one); List<One> found=new ArrayList<>(); if(projects.isEmpty()) return found;
        RecordStore records=new RecordStore(context); List<Record> kept=records.all(); records.settle(kept); for(Record one:kept) { Directory.Entry of=projects.get(one.project); if(of!=null && one.presses(today)) found.add(new One(of,one,null,one.name(),one.kind.title(),Record.day(one.get("due")),one.late(today),one.critical())); }
        ReportStore reports=new ReportStore(context); PersonalData tasks=new PersonalData(context); for(Report report:reports.all()) { Directory.Entry of=projects.get(report.project); if(of==null) continue; reports.settle(report,tasks);
            for(Report.Item one:report.items) { LocalDate by=one.by(); boolean critical=one.grade.equals("Critical"); if(one.part.owed() && one.closed==0 && (critical || by!=null && !by.isAfter(today.plusDays(7)))) found.add(new One(of,null,report,one.name(),one.part==Report.Part.SNAG?"Snag":one.part==Report.Part.ACTION?"Action from a meeting":"Instruction from a site visit",by,one.late(today),critical)); } }
        found.sort((a,b)->a.late!=b.late?a.late?-1:1:a.critical!=b.critical?a.critical?-1:1:a.by==null || b.by==null?a.by==b.by?0:a.by==null?1:-1:a.by.compareTo(b.by)); return found;
    }

    static void show(Activity activity,DirectoryView over) {
        LinearLayout body=RecordView.column(activity); Dialog[] page={null}; LocalDate today=LocalDate.now(PersonalData.HOSPET);
        for(One one:all(activity)) {
            TextView end=RecordView.line(activity,body,one.name,Record.join(one.project.name(),one.about,one.by==null?"":"by "+Record.day(one.by,today)),one.late?"Late":one.critical?"Critical":"Soon",()->{ page[0].dismiss(); over.open(one.project); if(one.record!=null) over.records.open(one.project,one.record.kind,one.record); else over.reports.open(one.project,one.report.kind,one.report,false); });
            if(end!=null && (one.late || one.critical)) end.setTextColor(Md.ERROR);
        }
        page[0]=Popup.page(activity,"Needs attention",RecordView.scroll(activity,body),Popup.close("Back"));
    }
}

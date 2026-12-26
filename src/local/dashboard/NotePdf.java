package local.dashboard;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** A note as an A4 PDF in Downloads: tables lie sideways, blank notes stand upright. Needs Android 10. */
final class NotePdf {
    private static final int LONG=842, SHORT=595, MARGIN=40, LOGO=40;
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("EEE, dd MMM yyyy · h:mm a",Locale.ENGLISH);

    private final PdfDocument document=new PdfDocument();
    private final int width,height;
    private PdfDocument.Page page;
    private Canvas canvas;
    private int number;
    private float y;
    /** Repeated at the top of every further page of a table. */
    private Runnable heading=()->{};
    /** The architect, as the profile has it. */
    private String[] head={"",""}; private android.graphics.Bitmap logo;
    /** The architect at the head of the first page; ARTO's own logo while there is no profile. */
    private void brand() {
        if(logo!=null) { float by=Math.min(140f/logo.getWidth(),44f/logo.getHeight()); canvas.drawBitmap(logo,null,new android.graphics.RectF(MARGIN,y,MARGIN+logo.getWidth()*by,y+logo.getHeight()*by),new Paint(Paint.FILTER_BITMAP_FLAG)); y+=logo.getHeight()*by+10; }
        else if((head[0]+head[1]).isEmpty()) { Brand.draw(canvas,MARGIN,y+LOGO,LOGO,Tokens.BLACK); y+=LOGO+16; return; }
        if(!head[0].isEmpty()) paragraph(head[0],paint(14,true)); if(!head[1].isEmpty()) paragraph(head[1],paint(9,false)); y+=6; Paint rule=new Paint(); rule.setColor(Tokens.GRAY_30); rule.setStrokeWidth(.6f); canvas.drawLine(MARGIN,y,width-MARGIN,y,rule); y+=14;
    }

    private NotePdf(boolean sideways) { width=sideways?LONG:SHORT; height=sideways?SHORT:LONG; }

    static String fileName(NoteStore.Note note) {
        String name=note.title.trim().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+"," ").trim();
        if(name.isEmpty()) name=note.kind.title;
        if(name.length()>60) name=name.substring(0,60).trim();
        return name+" "+DateTimeFormatter.ofPattern("yyyy-MM-dd",Locale.ENGLISH)
            .format(Instant.ofEpochMilli(note.created).atZone(PersonalData.HOSPET))+".pdf";
    }

    static Uri export(Context context,NoteStore.Note note) throws IOException {
        NotePdf pdf=new NotePdf(note.kind!=NoteStore.Kind.BLANK);
        try {
            pdf.head=Profile.head(context); pdf.logo=Profile.logo(context); pdf.write(note);
            return pdf.save(context,fileName(note));
        } finally { pdf.document.close(); }
    }

    private Uri save(Context context,String name) throws IOException {
        ContentResolver files=context.getContentResolver(); ContentValues values=new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,name); values.put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf"); values.put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/"+App.NAME);
        Uri uri=files.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values); if(uri==null) throw new IOException("Downloads refused the file");
        try(OutputStream out=files.openOutputStream(uri)) { document.writeTo(out); } catch(IOException | RuntimeException error) { files.delete(uri,null,null); throw error; }
        return uri;
    }

    /** A bye-law project and what the rules allow, upright. */
    static Uri export(Context context,ByloStore.Project project,ByloForm.Answer answer) throws IOException {
        NotePdf pdf=new NotePdf(false); String name=project.name().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+"," ").trim(); if(name.length()>60) name=name.substring(0,60).trim();
        try { pdf.head=Profile.head(context); pdf.logo=Profile.logo(context); pdf.bylo(project,answer); return pdf.save(context,(name.isEmpty()?"Bye-laws":name)+" bye-laws "+DateTimeFormatter.ofPattern("yyyy-MM-dd",Locale.ENGLISH).format(Instant.now().atZone(PersonalData.HOSPET))+".pdf"); } finally { pdf.document.close(); }
    }
    private void bylo(ByloStore.Project project,ByloForm.Answer answer) {
        ByloForm.Authority authority=ByloForm.authority(project.values.get("authority")); float[] halves={1.1f,1.4f}; String group="";
        newPage(); brand(); paragraph(project.name(),paint(18,true)); paragraph("Bye-law assessment · "+STAMP.format(Instant.now().atZone(PersonalData.HOSPET)),paint(9,false)); y+=8;
        paragraph(authority.name,paint(12,true)); paragraph(authority.rules,paint(10,false)); y+=10;
        if(answer.site!=null) { SitePlan.draw(canvas,new android.graphics.RectF(MARGIN,y,width-MARGIN,y+220),answer,.7f,9,Tokens.LIGHT); y+=232; }
        paragraph("Site and proposal",paint(12,true)); y+=2; for(String[] one:ByloPages.given(project)) row(one,halves,false);
        for(ByloForm.Row one:answer.rows) { if(!one.group.equals(group)) { group=one.group; y+=12; if(y>height-MARGIN-60) breakPage(); paragraph(group,paint(12,true)); y+=2; } row(new String[]{one.label,(one.warn?"Check: ":"")+one.value},halves,false); }
        y+=12; paragraph("Assumptions and limits",paint(12,true)); for(String note:answer.notes) paragraph(note,paint(9,false)); paragraph(authority.scope,paint(9,false)); paragraph(ByloPages.ESTIMATE,paint(9,true)); document.finishPage(page);
    }

    /** Measurements by the engineer's own items of work, a table for each, lying sideways. */
    static Uri export(Context context,SiteFile file) throws IOException {
        NotePdf pdf=new NotePdf(true); String name=(file.work()+" "+file.name).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+"," ").trim(); if(name.length()>60) name=name.substring(0,60).trim();
        try { pdf.head=Profile.head(context); pdf.logo=Profile.logo(context); pdf.site(file); return pdf.save(context,name+" measurements "+DateTimeFormatter.ofPattern("yyyy-MM-dd",Locale.ENGLISH).format(Instant.now().atZone(PersonalData.HOSPET))+".pdf"); } finally { pdf.document.close(); }
    }
    private void site(SiteFile file) {
        newPage(); brand(); paragraph(file.work()+(file.name.isEmpty()?"":" · "+file.name),paint(18,true)); paragraph("Site measurement · "+STAMP.format(Instant.ofEpochMilli(file.made).atZone(PersonalData.HOSPET)),paint(9,false)); y+=10;
        float[] widths={.5f,3,.8f,1.2f,1.2f,1.2f,1.6f}; int at=0;
        for(SiteFile.Item item:file.items) {
            java.util.List<SiteFile.Row> rows=file.rows(item.key); rows.removeIf(one->one.mark.gone()); if(rows.isEmpty()) continue;
            Units.Unit unit=Units.of(item); BigDecimal sum=BigDecimal.ZERO; String[] called=item.shape.names(item.unit,item.name); int number=0;
            if(y>height-MARGIN-90) breakPage(); paragraph(++at+".  "+item.name,paint(12,true)); y+=2; heading=()->row(new String[]{"Sl","Description","Nos","Length","Breadth","Height/Depth","Quantity"},widths,true); heading.run();
            for(SiteFile.Row one:rows) {
                BigDecimal value=Units.quantity(one.cells,unit); if(value!=null) sum=sum.add(value); String[] cells=new String[7]; cells[0]=String.valueOf(++number); cells[1]=Measurement.plain(one.cells[0]); cells[2]=one.cells[1]; cells[6]=value==null?"":ArchiCalc.number(value)+" "+unit.name;
                for(int c=2;c<5;c++) { String behind=Measurement.behind(one.cells[0],c,called[c-2]); cells[c+1]=item.shape.show(item.unit,item.name,c,one.cells[c],file.imperial)+(behind.isEmpty()?"":"\n"+behind); } row(cells,widths,false);
            }
            heading=()->{}; y+=6; paragraph("Total   "+ArchiCalc.number(sum)+" "+unit.name,paint(11,true)); y+=12;
        }
        document.finishPage(page);
    }

    /** Minutes, a site visit, or snags: with `open` only those still open, and with a name only those of that contractor. */
    static Uri export(Context context,Report report,String project,String site,boolean open,String who) throws IOException {
        NotePdf pdf=new NotePdf(false); String name=(project+" "+(report.kind==Report.Kind.SNAGS?"snag list"+(who==null?"":" "+who):report.name())).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+"," ").trim(); if(name.length()>80) name=name.substring(0,80).trim(); long of=report.kind==Report.Kind.SNAGS?System.currentTimeMillis():report.at;
        try { pdf.head=Profile.head(context); pdf.logo=Profile.logo(context); pdf.report(context,report,project,site,open,who); return pdf.save(context,name+" "+DateTimeFormatter.ofPattern("yyyy-MM-dd",Locale.ENGLISH).format(Instant.ofEpochMilli(of).atZone(PersonalData.HOSPET))+".pdf"); } finally { pdf.document.close(); }
    }
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH);
    private static String date(long at) { return DATE.format(Instant.ofEpochMilli(at).atZone(PersonalData.HOSPET)); }
    private void report(Context context,Report report,String project,String site,boolean open,String who) {
        String me=Profile.me(context); boolean snags=report.kind==Report.Kind.SNAGS; newPage(); brand(); paragraph(report.kind.title,paint(18,true)); paragraph(project+(site.isEmpty()?"":" · "+site),paint(11,false)); y+=8; float[] halves={1,3.4f};
        if(snags) { if(who!=null) row(new String[]{"Contractor",who},halves,false); row(new String[]{"As on",date(System.currentTimeMillis())},halves,false); }
        else {
            if(!report.get("title").isEmpty()) row(new String[]{report.kind==Report.Kind.VISIT?"Purpose":"Meeting",report.get("title")},halves,false); row(new String[]{"Date",STAMP.format(Instant.ofEpochMilli(report.at).atZone(PersonalData.HOSPET))},halves,false);
            if(!report.get("place").isEmpty()) row(new String[]{"Place",report.get("place")},halves,false); if(!report.people.isEmpty()) row(new String[]{"Present",String.join("\n",report.people)},halves,false);
            for(Report.Part part:report.kind.parts) if(!report.of(part).isEmpty()) part(context,report.of(part),part,me);
        }
        if(snags) {
            java.util.Map<String,java.util.List<Report.Item>> rooms=report.rooms(true,!open,who); float[] widths={.45f,2.8f,1.5f,1.15f,1.75f}; int[] at={0}; if(rooms.isEmpty()) { y+=12; paragraph(open?"No open snags.":"No snags.",paint(11,false)); }
            for(java.util.Map.Entry<String,java.util.List<Report.Item>> room:rooms.entrySet()) {
                title(room.getKey().isEmpty()?"Elsewhere":room.getKey()); heading=()->row(new String[]{"Sl","Snag","By whom","Found","Status"},widths,true); heading.run();
                for(Report.Item one:room.getValue()) { row(new String[]{String.valueOf(++at[0]),one.name(),one.owner(me),date(one.made),one.closed!=0?"Closed "+date(one.closed):(one.grade.isEmpty()?"":one.grade+". ")+(one.by()==null?"Open":"Open, by "+DATE.format(one.by()))},widths,false); photos(context,one.photos,3,110); }
                heading=()->{};
            }
        }
        document.finishPage(page);
    }
    private void title(String words) { y+=14; if(y>height-MARGIN-80) breakPage(); paragraph(words,paint(12,true)); y+=2; }
    private void part(Context context,java.util.List<Report.Item> items,Report.Part part,String me) {
        title(part.many); int at=0; float[] plain={.35f,7},owed={.35f,3.6f,1.8f,1.2f};
        if(part.owed()) { heading=()->row(new String[]{"Sl",part==Report.Part.ACTION?"Action":"Instruction","By whom","By when"},owed,true); heading.run(); }
        for(Report.Item one:items) {
            String number=String.valueOf(++at); if(!part.owed()) row(new String[]{number,one.name()},plain,false); else row(new String[]{number,one.name(),one.owner(me),one.by()==null?"":DATE.format(one.by())},owed,false);
            photos(context,one.photos,2,190);
        }
        heading=()->{};
    }
    /** Side by side, each over when and where it was taken. */
    private void photos(Context context,java.util.List<Report.Photo> photos,int across,float most) {
        if(photos.isEmpty()) return; float gap=10,wide=(width-2*MARGIN-gap*(across-1))/across; y+=8;
        for(int from=0;from<photos.size();from+=across) {
            java.util.List<Report.Photo> line=photos.subList(from,Math.min(photos.size(),from+across)); android.graphics.Bitmap[] made=new android.graphics.Bitmap[line.size()]; StaticLayout[] under=new StaticLayout[line.size()]; float tall=0,low=0;
            for(int i=0;i<made.length;i++) { made[i]=Photos.picture(context,line.get(i).id,Math.round(wide*2)); if(made[i]!=null) tall=Math.max(tall,Math.min(most,made[i].getHeight()*wide/made[i].getWidth())); under[i]=layout(made[i]==null?"This photo is not on the phone":line.get(i).caption(),paint(8,false),(int)wide); low=Math.max(low,under[i].getHeight()); }
            if(y+tall+low+4>height-MARGIN) breakPage();
            for(int i=0;i<made.length;i++) {
                float x=MARGIN+i*(wide+gap); if(made[i]!=null) { float by=Math.min(wide/made[i].getWidth(),tall/made[i].getHeight()); android.graphics.Bitmap less=made[i].getWidth()>wide*2.2f?android.graphics.Bitmap.createScaledBitmap(made[i],Math.round(wide*2),Math.max(1,Math.round(made[i].getHeight()*wide*2/made[i].getWidth())),true):made[i]; android.graphics.RectF at=new android.graphics.RectF(x,y,x+made[i].getWidth()*by,y+made[i].getHeight()*by); canvas.drawBitmap(less,null,at,new Paint(Paint.FILTER_BITMAP_FLAG)); Markup.draw(canvas,at,Stroke.read(line.get(i).marks)); }
                canvas.save(); canvas.translate(x,y+tall+3); under[i].draw(canvas); canvas.restore();
            }
            y+=tall+low+10;
        }
    }

    private static String file(String name) { name=name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+"," ").trim(); if(name.length()>80) name=name.substring(0,80).trim(); return name+" "+DateTimeFormatter.ofPattern("yyyy-MM-dd",Locale.ENGLISH).format(Instant.now().atZone(PersonalData.HOSPET))+".pdf"; }
    /** A list of all of one kind in a project. */
    static Uri export(Context context,Record.Kind kind,java.util.List<Record> all,String project,String site) throws IOException {
        NotePdf pdf=new NotePdf(false); try { pdf.head=Profile.head(context); pdf.logo=Profile.logo(context); pdf.list(context,kind,all,project,site); return pdf.save(context,file(project+" "+kind.many.toLowerCase(Locale.ENGLISH))); } finally { pdf.document.close(); }
    }
    private void list(Context context,Record.Kind kind,java.util.List<Record> all,String project,String site) {
        String me=Profile.me(context); java.time.LocalDate today=java.time.LocalDate.now(PersonalData.HOSPET); newPage(); brand(); paragraph(kind.many,paint(18,true)); paragraph(project+(site.isEmpty()?"":" · "+site)+" · as on "+DATE.format(today),paint(10,false)); y+=8;
        float[] widths={.4f,2.6f,3.2f,1.3f}; heading=()->row(new String[]{"Sl",kind.title(),"Details",kind.statuses().isEmpty()?"":"Status"},widths,true); heading.run(); int at=0; for(Record one:all) row(new String[]{String.valueOf(++at),one.name(),one.about(me,today),one.state()+(one.late(today)?", late":"")},widths,false); heading=()->{};
        if(kind==Record.Kind.INVOICE) { java.math.BigDecimal[] sums=Record.Fees.totals(all); y+=8; paragraph("Billed "+Record.Fees.money(sums[0])+"   Received "+Record.Fees.money(sums[1])+"   Still due "+Record.Fees.money(sums[2]),paint(11,true)); paragraph("Before tax. Drafts and cancelled invoices are not counted.",paint(9,false)); }
        document.finishPage(page);
    }
    /** One record. A proposal can also be made out as an agreement, with room for both to sign. */
    static Uri export(Context context,Record of,String project,String site,String client,boolean agreement) throws IOException {
        NotePdf pdf=new NotePdf(false); try { pdf.head=Profile.head(context); pdf.logo=Profile.logo(context); pdf.record(context,of,project,site,client,agreement); return pdf.save(context,file(project+" "+(agreement?"agreement":of.kind.title().toLowerCase(Locale.ENGLISH))+(of.kind.single()?"":" "+(of.get("number").isEmpty()?of.name():of.get("number"))))); } finally { pdf.document.close(); }
    }
    private void record(Context context,Record of,String project,String site,String client,boolean agreement) {
        String me=Profile.me(context); Record.Kind kind=of.kind; java.time.LocalDate today=java.time.LocalDate.now(PersonalData.HOSPET); float[] halves={1,3.4f}; newPage(); brand();
        if(kind==Record.Kind.LETTER) {
            java.time.LocalDate day=Record.day(of.get("date")); paragraph(DATE.format(day==null?today:day),paint(11,false)); y+=12; if(!of.get("who").isEmpty()) paragraph("To\n"+(of.get("who").equals(Report.ME)?me:of.get("who")),paint(11,false)); if(!of.get("address").isEmpty()) paragraph(of.get("address"),paint(11,false)); y+=12;
            paragraph("Subject: "+of.title,paint(11,true)); paragraph("Project: "+project+(site.isEmpty()?"":", "+site),paint(11,false)); y+=12; paragraph(of.get("body"),paint(11,false)); y+=24; if(y>height-MARGIN-80) breakPage(); paragraph("Yours faithfully,",paint(11,false)); y+=36; paragraph(me,paint(11,true)); document.finishPage(page); return;
        }
        paragraph(agreement?"Agreement for professional services":kind.title(),paint(18,true)); paragraph(project+(site.isEmpty()?"":" · "+site),paint(11,false)); y+=8; if(!kind.single()) row(new String[]{kind.dated()?"Day":kind==Record.Kind.LEVEL?"Level":"Subject",kind.dated()?of.name():of.title},halves,false); if(!client.isEmpty() && kind.group==Record.Group.FEES && kind!=Record.Kind.TIME) row(new String[]{"Client",client},halves,false);
        if(!kind.statuses().isEmpty() && !agreement) row(new String[]{"Status",of.state()},halves,false); boolean fee=kind==Record.Kind.PROPOSAL,lump=of.get("basis").equals(Record.Fees.LUMP);
        for(Record.Field field:kind.fields) { String value=RecordView.shown(field,of.get(field.key),me); if(value.isEmpty() || field.type==Record.Type.TEXT || kind.dated() && field.key.equals("date")) continue; if(fee) { if((field.key.equals("quantity") || field.key.equals("rate")) && lump || field.key.equals("area") && !of.get("basis").equals(Record.Fees.AREA)) continue; if(field.key.equals("rate") && of.get("basis").equals(Record.Fees.COST)) value=of.get("rate")+"%"; } row(new String[]{field.name,value},halves,false); }
        java.math.BigDecimal whole=fee?Record.Fees.amount(of):null; if(whole!=null) row(new String[]{"Fee",Record.Fees.money(whole)+", before tax"},halves,true);
        if(kind==Record.Kind.INVOICE) { if(!of.lines.isEmpty()) { row(new String[]{"Received",Record.Fees.money(Record.Fees.received(of))},halves,false); if(Record.Fees.deducted(of).signum()>0) row(new String[]{"TDS",Record.Fees.money(Record.Fees.deducted(of))},halves,false); } row(new String[]{"Still due",Record.Fees.money(Record.Fees.due(of))},halves,true); }
        for(Record.Field field:kind.fields) if(field.type==Record.Type.TEXT && !of.get(field.key).isEmpty()) { title(field.name); paragraph(of.get(field.key),paint(10,false)); }
        if(kind.lines!=null && !of.lines.isEmpty()) {
            title(kind.lines.many); java.util.List<java.math.BigDecimal> parts=fee?Record.Fees.stages(of):null; float[] widths; String[] heads;
            if(fee) { widths=new float[]{.4f,3.4f,1.3f,1.6f}; heads=new String[]{"Sl","Stage","% by then","Due then"}; } else if(kind==Record.Kind.ORDER) { widths=new float[]{.4f,2.4f,2.4f,1,.8f,1.6f}; heads=new String[]{"Sl","Material","Specification","Quantity","Unit","Remarks"}; }
            else if(kind==Record.Kind.TRANSMITTAL) { widths=new float[]{.4f,4,1.2f,1}; heads=new String[]{"Sl","Drawing","Revision","Copies"}; } else if(kind==Record.Kind.DRAWING) { widths=new float[]{.9f,1.2f,1.5f,3.4f}; heads=new String[]{"Revision","Date","Issued for","What changed"}; }
            else if(kind==Record.Kind.INVOICE) { widths=new float[]{1.3f,1.5f,1.5f,2.5f}; heads=new String[]{"Date","Received","TDS","Reference"}; } else { widths=new float[]{.4f,7}; heads=new String[]{"Sl",kind.lines.one.equals("room")?"Room":"Name"}; }
            heading=()->row(heads,widths,true); heading.run();
            for(int i=0;i<of.lines.size();i++) {
                Map<String,String> one=of.lines.get(i); String sl=String.valueOf(i+1),name=one.getOrDefault("name",""); String[] cells; if(fee) cells=new String[]{sl,name,one.getOrDefault("percent","")+"%",parts.size()>i?Record.Fees.money(parts.get(i)):""}; else if(kind==Record.Kind.ORDER) cells=new String[]{sl,name,one.getOrDefault("spec",""),one.getOrDefault("quantity",""),one.getOrDefault("unit",""),one.getOrDefault("notes","")};
                else if(kind==Record.Kind.TRANSMITTAL) cells=new String[]{sl,name,one.getOrDefault("code",""),one.getOrDefault("copies","")}; else if(kind==Record.Kind.DRAWING || kind==Record.Kind.INVOICE) { cells=new String[4]; int at=0; for(Record.Field field:kind.lines.fields) if(field.type!=Record.Type.FILE) cells[at++]=RecordView.shown(field,one.getOrDefault(field.key,""),me); } else cells=new String[]{sl,name}; row(cells,widths,false);
            }
            heading=()->{};
        }
        if(kind==Record.Kind.INVOICE || fee) { y+=12; paragraph("Amounts are before GST and other taxes.",paint(9,false)); }
        if(agreement || kind==Record.Kind.TRANSMITTAL || kind==Record.Kind.INSTRUCTION) { y+=30; if(y>height-MARGIN-60) breakPage(); row(new String[]{agreement?"Client: name, signature and date":"Received by: name, signature and date",me},new float[]{1,1},false); }
        document.finishPage(page);
    }

    /** The same PDF, for the PC. */
    static void write(Context context,NoteStore.Note note,OutputStream out) throws IOException {
        NotePdf pdf=new NotePdf(note.kind!=NoteStore.Kind.BLANK);
        try { pdf.head=Profile.head(context); pdf.logo=Profile.logo(context); pdf.write(note); pdf.document.writeTo(out); } finally { pdf.document.close(); }
    }

    private void write(NoteStore.Note note) {
        newPage(); brand();
        paragraph(note.title.trim().isEmpty()?note.kind.title:note.title.trim(),paint(18,true));
        paragraph(note.kind.title+" · "+STAMP.format(Instant.ofEpochMilli(note.created).atZone(PersonalData.HOSPET)),paint(9,false));
        y+=10;
        if(note.kind==NoteStore.Kind.BLANK) {
            for(String line:note.text.split("\n",-1)) paragraph(line,paint(11,false));
        } else table(note);
        document.finishPage(page);
    }

    private void table(NoteStore.Note note) {
        boolean measure=note.kind==NoteStore.Kind.MEASURE;
        float[] widths=NotesView.widths(note.kind);
        heading=()->row(NotesView.heads(note.kind),widths,true);
        heading.run();
        Map<String,BigDecimal> sums=new LinkedHashMap<>();
        for(int i=0;i<note.rows.size();i++) {
            if(measure) {
                Measurement.Total total=NotesView.total(note.rows.get(i),note.imperial);
                if(total!=null) sums.merge(total.uom,total.quantity,BigDecimal::add);
            }
            row(NotesView.read(note,i),widths,false);
        }
        heading=()->{};
        if(sums.isEmpty()) return;
        StringBuilder text=new StringBuilder("Total");
        for(Map.Entry<String,BigDecimal> sum:sums.entrySet()) text.append("   ").append(ArchiCalc.number(sum.getValue())).append(' ').append(sum.getKey());
        y+=8;
        paragraph(text.toString(),paint(12,true));
    }

    /** One table row, as tall as its longest cell once wrapped. */
    private void row(String[] values,float[] widths,boolean bold) {
        float all=0;
        for(float part:widths) all+=part;
        StaticLayout[] cells=new StaticLayout[values.length];
        float tall=0;
        for(int i=0;i<values.length;i++) {
            cells[i]=layout(values[i],paint(10,bold),(int)((width-2*MARGIN)*widths[i]/all)-8);
            tall=Math.max(tall,cells[i].getHeight());
        }
        tall=Math.min(tall+8,height-2*MARGIN-20);
        if(y+tall>height-MARGIN) { breakPage(); }
        float x=MARGIN;
        for(int i=0;i<values.length;i++) {
            canvas.save(); canvas.clipRect(x,y,x+(width-2*MARGIN)*widths[i]/all,y+tall); canvas.translate(x+4,y+4);
            cells[i].draw(canvas); canvas.restore();
            x+=(width-2*MARGIN)*widths[i]/all;
        }
        y+=tall;
        Paint rule=new Paint(); rule.setColor(Tokens.GRAY_30); rule.setStrokeWidth(.6f);
        canvas.drawLine(MARGIN,y,width-MARGIN,y,rule);
    }

    /** Wrapped text that may run over several pages, line by line. */
    private void paragraph(String value,TextPaint paint) {
        StaticLayout text=layout(value.isEmpty()?" ":value,paint,width-2*MARGIN);
        for(int line=0;line<text.getLineCount();line++) {
            float tall=text.getLineBottom(line)-text.getLineTop(line);
            if(y+tall>height-MARGIN) breakPage();
            canvas.save();
            canvas.translate(MARGIN,y-text.getLineTop(line));
            canvas.clipRect(0,text.getLineTop(line),width-2*MARGIN,text.getLineBottom(line));
            text.draw(canvas);
            canvas.restore();
            y+=tall;
        }
    }

    private void breakPage() {
        document.finishPage(page);
        newPage();
        heading.run();
    }

    private void newPage() {
        page=document.startPage(new PdfDocument.PageInfo.Builder(width,height,++number).create());
        canvas=page.getCanvas();
        y=MARGIN;
        TextPaint small=paint(8,false);
        canvas.drawText(App.NAME+" · "+App.MOTTO,MARGIN,height-MARGIN/2f,small);
        canvas.drawText("Page "+number,width-MARGIN-small.measureText("Page "+number),height-MARGIN/2f,small);
    }

    private static StaticLayout layout(String value,TextPaint paint,int width) {
        return StaticLayout.Builder.obtain(value,0,value.length(),paint,width).setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
    }

    private static TextPaint paint(float size,boolean bold) {
        TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Tokens.BLACK); paint.setTextSize(size); paint.setTypeface(Md.print(bold?700:400));
        return paint;
    }
}

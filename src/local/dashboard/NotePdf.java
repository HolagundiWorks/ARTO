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
    private static final int LONG=842, SHORT=595, MARGIN=40, LOGO=26;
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
        else if((head[0]+head[1]).isEmpty()) { Brand.draw(canvas,MARGIN,y+LOGO,LOGO,Tokens.GRAY_100); y+=LOGO+16; return; }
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

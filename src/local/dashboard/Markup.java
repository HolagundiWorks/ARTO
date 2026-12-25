package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import java.util.List;

/** A photo with what is marked on it: freehand, an arrow, a circle or a few words. Nothing is marked until a tool is chosen. */
final class Markup extends View {
    private final Activity activity; private final Report.Photo photo; private final Runnable keep; private final List<Stroke> marks; private final RectF room=new RectF(); private final Paint soft=new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap picture; private char tool; private Stroke now;

    private Markup(Activity activity,Report.Photo photo,Runnable keep) { super(activity); this.activity=activity; this.photo=photo; this.keep=keep; marks=Stroke.read(photo.marks); setContentDescription("Photo"+(marks.isEmpty()?"":", with markings")); }

    /** @param keep stores the report after every mark. @param delete takes the photo away */
    static void show(Activity activity,Report.Photo photo,String project,Runnable keep,Runnable delete) {
        LinearLayout body=new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL); Markup view=new Markup(activity,photo,keep); body.addView(view,new LinearLayout.LayoutParams(-1,0,1)); float density=activity.getResources().getDisplayMetrics().density; int touch=Math.round(Md.TOUCH*density);
        TextView under=Popup.text(activity,photo.caption().replace('\n',' '),Type.CAPTION,Md.ON_SURFACE_VARIANT); if(under.length()>0) { under.setPadding(0,Math.round(4*density),0,0); body.addView(under); }
        LinearLayout tools=new LinearLayout(activity); tools.setGravity(Gravity.CENTER); char[] kinds={Stroke.DRAW,Stroke.ARROW,Stroke.CIRCLE,Stroke.TEXT}; String[] icons={"ic_draw","ic_arrow","ic_circle","ic_text"},names={"Draw","Arrow","Circle","Text"}; MaterialButton[] buttons=new MaterialButton[4];
        for(int i=0;i<4;i++) { int at=i; buttons[i]=Popup.icon(activity,icons[i],names[i],()->{ view.tool=view.tool==kinds[at]?0:kinds[at]; for(int k=0;k<4;k++) { boolean on=view.tool==kinds[k]; buttons[k].setSelected(on); buttons[k].setBackgroundTintList(ColorStateList.valueOf(on?Md.SECONDARY_CONTAINER:0)); } }); LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(touch,touch); size.setMargins(0,0,Math.round(Md.GAP*density),0); tools.addView(buttons[i],size); }
        tools.addView(Popup.icon(activity,"ic_undo","Undo",view::undo),new LinearLayout.LayoutParams(touch,touch)); tools.setPadding(0,Math.round(4*density),0,0); body.addView(tools,new LinearLayout.LayoutParams(-1,-2));
        Photos.later(()->{ Bitmap made=Photos.picture(activity,photo.id,1280); Photos.back(()->{ if(made!=null) { view.picture=made; view.invalidate(); } else { under.setText("This photo is not on the phone"); tools.setVisibility(GONE); if(under.getParent()==null) body.addView(under,1); } }); }); Dialog[] page={null};
        page[0]=Popup.page(activity,"Photo",body,Popup.close("Back"),new Popup.Action("Share",Popup.PLAIN,()->{
            if(android.os.Build.VERSION.SDK_INT<29) { Md.toast(body,"Sharing needs Android 10"); return false; }
            Photos.later(()->{ android.net.Uri[] made={null}; try { made[0]=Photos.export(activity,photo,project); } catch(java.io.IOException | RuntimeException | OutOfMemoryError error) { android.util.Log.w(App.NAME,"Could not share the photo",error); } Photos.back(()->{ if(activity.isFinishing() || activity.isDestroyed()) return; if(made[0]!=null) PcLink.offer(activity,"Photo saved",made[0],"image/jpeg"); else Md.toast(body,"Could not save the photo"); }); }); return false;
        }),new Popup.Action("Delete",Popup.DANGER,()->{ Popup.confirm(activity,"Delete this photo?","It cannot be brought back.","Keep","Delete",()->{ delete.run(); page[0].dismiss(); }); return false; }));
    }

    private void undo() { if(marks.isEmpty()) return; marks.remove(marks.size()-1); store(); }
    private void store() { photo.marks=Stroke.write(marks); keep.run(); invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        if(picture==null) return; float by=Math.min(getWidth()/(float)picture.getWidth(),getHeight()/(float)picture.getHeight()),wide=picture.getWidth()*by,tall=picture.getHeight()*by,x=(getWidth()-wide)/2,y=(getHeight()-tall)/2; room.set(x,y,x+wide,y+tall);
        canvas.drawBitmap(picture,null,room,soft); draw(canvas,room,marks); if(now!=null) draw(canvas,room,java.util.Collections.singletonList(now));
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
        if(tool==0 || picture==null || room.isEmpty()) return false; float x=(event.getX()-room.left)/room.width(),y=(event.getY()-room.top)/room.height();
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: if(x<0 || y<0 || x>1 || y>1) return false; now=new Stroke(tool,"").add(x,y); if(tool!=Stroke.TEXT) now.add(x,y); break;
            case MotionEvent.ACTION_MOVE: if(now==null || now.kind==Stroke.TEXT) break; if(now.kind==Stroke.DRAW) { for(int i=0;i<event.getHistorySize();i++) line((event.getHistoricalX(i)-room.left)/room.width(),(event.getHistoricalY(i)-room.top)/room.height()); line(x,y); } else { now.at.remove(3); now.at.remove(2); now.add(x,y); } break;
            case MotionEvent.ACTION_UP: Stroke made=now; now=null; if(made==null) break; if(made.kind==Stroke.TEXT) words(made.at.get(0),made.at.get(1)); else if(!made.slight()) { marks.add(made); store(); } performClick(); break;
            case MotionEvent.ACTION_CANCEL: now=null; break;
            default: }
        invalidate(); return true;
    }
    @Override public boolean performClick() { return super.performClick(); }
    /** No more points than show. */
    private void line(float x,float y) { int last=now.at.size(); if(Math.hypot(x-now.at.get(last-2),y-now.at.get(last-1))>.004) now.add(x,y); }
    private void words(float x,float y) { Popup.ask(activity,"Text on the photo","A few words","","Save",60,typed->{ if(typed.isEmpty()) return "Enter the words"; marks.add(new Stroke(Stroke.TEXT,typed).add(x,y)); store(); return null; }); }

    /** Draws them over a photo that fills this room, here and in a PDF: red, on white so that they show on anything. */
    static void draw(Canvas canvas,RectF room,List<Stroke> marks) {
        float size=Math.max(room.width(),room.height()),line=size*.006f; Paint red=new Paint(Paint.ANTI_ALIAS_FLAG); red.setStyle(Paint.Style.STROKE); red.setStrokeJoin(Paint.Join.ROUND); red.setStrokeCap(Paint.Cap.ROUND); Paint white=new Paint(red); red.setColor(Tokens.RED_60); red.setStrokeWidth(line); white.setColor(Tokens.WHITE); white.setStrokeWidth(line*2);
        canvas.save(); canvas.clipRect(room);
        for(Stroke one:marks) {
            float x=room.left+one.at.get(0)*room.width(),y=room.top+one.at.get(1)*room.height(); Path path=new Path();
            if(one.kind==Stroke.TEXT) {
                Paint text=new Paint(Paint.ANTI_ALIAS_FLAG); text.setTypeface(Md.print(700)); text.setTextSize(size*.036f); float wide=text.measureText(one.words),pad=size*.01f; if(wide>room.width()-pad*2) { text.setTextSize(text.getTextSize()*(room.width()-pad*2)/wide); wide=text.measureText(one.words); }
                float tall=text.getTextSize()*1.2f; x=Math.max(room.left+pad,Math.min(x,room.right-wide-pad)); y=Math.max(room.top+tall/2+pad,Math.min(y,room.bottom-tall/2-pad)); text.setColor(Tokens.RED_60); canvas.drawRoundRect(x-pad,y-tall/2-pad/2,x+wide+pad,y+tall/2+pad/2,pad,pad,text); text.setColor(Tokens.WHITE); canvas.drawText(one.words,x,y+text.getTextSize()*.36f,text); continue;
            }
            int last=one.at.size(); float x1=room.left+one.at.get(last-2)*room.width(),y1=room.top+one.at.get(last-1)*room.height();
            if(one.kind==Stroke.CIRCLE) path.addOval(Math.min(x,x1),Math.min(y,y1),Math.max(x,x1),Math.max(y,y1),Path.Direction.CW);
            else { path.moveTo(x,y); for(int i=2;i<last;i+=2) path.lineTo(room.left+one.at.get(i)*room.width(),room.top+one.at.get(i+1)*room.height()); if(one.kind==Stroke.ARROW) { double way=Math.atan2(y1-y,x1-x); float head=Math.min(size*.04f,(float)Math.hypot(x1-x,y1-y)*.5f); for(double turn:new double[]{2.6,-2.6}) { path.moveTo(x1,y1); path.lineTo(x1+(float)Math.cos(way+turn)*head,y1+(float)Math.sin(way+turn)*head); } } }
            canvas.drawPath(path,white); canvas.drawPath(path,red);
        }
        canvas.restore();
    }
}

package local.dashboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.math.BigDecimal;

/** The plot from above: its roads, the setbacks and what is left to build on. North is up. */
final class SitePlan extends View {
    private static final String[] SIDES={"North","East","South","West"};
    /** Beyond this a plot is drawn less slender than it is, so that both of its sides can be seen. */
    private static final double SLENDER=3.5;
    private ByloForm.Answer answer;

    SitePlan(Context context) { super(context); }

    void show(ByloForm.Answer answer) { this.answer=answer; setVisibility(answer.site==null?GONE:VISIBLE); if(answer.site!=null) setContentDescription(words(answer)); invalidate(); }

    static String words(ByloForm.Answer answer) {
        StringBuilder text=new StringBuilder("Plot ").append(metres(answer.site.eastWest)).append(" east to west by ").append(metres(answer.site.northSouth)).append(" north to south.");
        for(int i=0;i<4;i++) { if(road(answer,i)) text.append(' ').append(SIDES[i]).append(" road ").append(metres(answer.roads[i])).append('.'); if(answer.setbacks!=null && answer.setbacks[i]!=null) text.append(' ').append(SIDES[i]).append(" setback ").append(metres(answer.setbacks[i])).append('.'); }
        return text.toString();
    }
    private static boolean road(ByloForm.Answer answer,int side) { return answer.roads[side]!=null && answer.roads[side].signum()>0; }
    private static String metres(BigDecimal value) { return ArchiCalc.number(value)+" m"; }

    @Override protected void onDraw(Canvas canvas) {
        if(answer==null || answer.site==null) return;
        float sp=getResources().getDisplayMetrics().scaledDensity,dp=getResources().getDisplayMetrics().density;
        draw(canvas,new RectF(0,0,getWidth(),getHeight()),answer,dp,12*sp,Md.dark?Tokens.DARK:Tokens.LIGHT);
    }

    /** Into `room`, with `line` as the thinnest line and words of this size. */
    static void draw(Canvas canvas,RectF room,ByloForm.Answer answer,float line,float size,Tokens look) {
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG); paint.setTextSize(size); paint.setTypeface(Md.font(400)); paint.setTextAlign(Paint.Align.CENTER);
        double across=answer.site.eastWest.doubleValue(),down=answer.site.northSouth.doubleValue(); if(across<=0 || down<=0) return;
        double wide=across/down>SLENDER?SLENDER*down:across,tall=down/across>SLENDER?SLENDER*across:down; float band=size*2.2f,edge=band+size*.8f;
        double scale=Math.min((room.width()-2*edge)/wide,(room.height()-2*edge)/tall); if(!(scale>0)) return;
        float w=(float)(wide*scale),h=(float)(tall*scale),x=room.centerX()-w/2,y=room.centerY()-h/2; RectF plot=new RectF(x,y,x+w,y+h);

        for(int i=0;i<4;i++) if(road(answer,i)) {
            RectF road=i==0?new RectF(plot.left,plot.top-band-size*.4f,plot.right,plot.top-size*.4f):i==1?new RectF(plot.right+size*.4f,plot.top,plot.right+band+size*.4f,plot.bottom):i==2?new RectF(plot.left,plot.bottom+size*.4f,plot.right,plot.bottom+band+size*.4f):new RectF(plot.left-band-size*.4f,plot.top,plot.left-size*.4f,plot.bottom);
            paint.setStyle(Paint.Style.FILL); paint.setColor(look.field); canvas.drawRect(road,paint); paint.setColor(look.text); text(canvas,"Road "+metres(answer.roads[i]),road,i%2==1,paint);
        }
        paint.setStyle(Paint.Style.FILL); paint.setColor(look.background); canvas.drawRect(plot,paint);
        boolean laid=answer.setbacks!=null; RectF inner=new RectF(plot);
        if(laid) {
            // In proportion to the plot as drawn, so that the four of them never cross.
            double[] part=new double[4]; for(int i=0;i<4;i++) part[i]=answer.setbacks[i]==null?0:Math.max(0,answer.setbacks[i].doubleValue())/(i%2==0?down:across);
            inner.top+=h*Math.min(1,part[0]); inner.bottom-=h*Math.min(1,part[2]); inner.right-=w*Math.min(1,part[1]); inner.left+=w*Math.min(1,part[3]);
            if(inner.left<inner.right && inner.top<inner.bottom) {
                paint.setColor(look.highlight); canvas.drawRect(inner,paint); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(line); paint.setColor(look.link); paint.setPathEffect(new DashPathEffect(new float[]{4*line,3*line},0)); canvas.drawRect(inner,paint); paint.setPathEffect(null);
                BigDecimal ns=answer.site.northSouth.subtract(sum(answer.setbacks[0],answer.setbacks[2])),ew=answer.site.eastWest.subtract(sum(answer.setbacks[1],answer.setbacks[3]));
                paint.setStyle(Paint.Style.FILL); paint.setColor(look.text); String size2=ArchiCalc.number(ew)+" × "+ArchiCalc.number(ns)+" m"; text(canvas,size2,inner,paint.measureText(size2)>inner.width()*.96f && inner.height()>inner.width(),paint);
            }
        }
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2*line); paint.setColor(look.text); canvas.drawRect(plot,paint); paint.setStyle(Paint.Style.FILL);
        // The sides without a road carry the length of the plot.
        paint.setColor(look.textSecondary); if(!road(answer,2) || !road(answer,0)) { boolean under=!road(answer,2); text(canvas,metres(answer.site.eastWest),new RectF(plot.left,under?plot.bottom:plot.top-band,plot.right,under?plot.bottom+band:plot.top),false,paint); }
        if(!road(answer,3) || !road(answer,1)) { boolean left=!road(answer,3); text(canvas,metres(answer.site.northSouth),new RectF(left?plot.left-band:plot.right,plot.top,left?plot.left:plot.right+band,plot.bottom),true,paint); }
        if(wide!=across || tall!=down) { paint.setTextAlign(Paint.Align.LEFT); paint.setColor(look.textSecondary); canvas.drawText("Not to scale",room.left+size*.5f,room.bottom-size*.5f,paint); paint.setTextAlign(Paint.Align.CENTER); }
        float north=room.right-size; paint.setColor(look.text); android.graphics.Path arrow=new android.graphics.Path(); arrow.moveTo(north,room.top+size*.2f); arrow.lineTo(north+size*.5f,room.top+size*1.4f); arrow.lineTo(north,room.top+size*1.1f); arrow.lineTo(north-size*.5f,room.top+size*1.4f); arrow.close(); canvas.drawPath(arrow,paint); canvas.drawText("N",north,room.top+size*2.5f,paint);
    }
    private static BigDecimal sum(BigDecimal one,BigDecimal other) { return (one==null?BigDecimal.ZERO:one).add(other==null?BigDecimal.ZERO:other); }
    /** Centred in its box and no wider than it, on its side if asked. */
    private static void text(Canvas canvas,String words,RectF box,boolean turned,Paint paint) {
        float size=paint.getTextSize(),room=turned?box.height():box.width(),wide=paint.measureText(words); if(wide>room*.96f) paint.setTextSize(Math.max(size*.6f,size*room*.96f/wide));
        // Too long even so: it is among the results as well.
        if(paint.measureText(words)<=room*1.6f) { canvas.save(); canvas.translate(box.centerX(),box.centerY()); if(turned) canvas.rotate(-90); canvas.drawText(words,0,paint.getTextSize()*.35f,paint); canvas.restore(); }
        paint.setTextSize(size);
    }
}

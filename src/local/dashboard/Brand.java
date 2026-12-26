package local.dashboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import androidx.core.graphics.PathParser;

/**
 * The arto logo: four thin letters with a wave over the first, in one colour. The app icon is its a with the wave, white
 * on black. Drawn as shapes, so it is as sharp in a printed PDF as on screen.
 */
final class Brand {
    /** What the shapes measure, from the top of the wave to the foot of the letters. */
    static final float WIDTH=223.5f, HEIGHT=102;
    static final String SHAPES="M0 7C3.5 10.3 7 12 11.3 12C22.5 12 31 .1 42.7 .1C47 .1 51 2 53.7 5.2V22.6C51 19.4 47 17.5 42.7 17.5C31 17.5 22.5 29.4 11.3 29.4C7 29.4 3.5 27.7 0 24.4Z"
        +"M68.2 101V68.5A31.8 33.4 0 0 0 4.6 68.5A31.8 33.4 0 0 0 56.7 94.2V86.4A26.2 28.3 0 0 1 10.2 68.5A26.2 28.3 0 0 1 62.6 68.5V101Z"
        +"M84.1 36H89.7V48C93 40.5 99.5 36 107.5 36H114.7V41.2H108C99 41.2 89.7 48.5 89.7 63.5V101H84.1Z"
        +"M121.9 18H127.5V36H150.7V41.2H127.5V83C127.5 91.2 131.5 96 139 96H150.7V101H138.5C127.5 101 121.9 94.5 121.9 83Z"
        +"M156.7 68.5A33.4 33.4 0 1 0 223.5 68.5A33.4 33.4 0 1 0 156.7 68.5ZM162.2 68.5A27.9 27.9 0 1 0 218 68.5A27.9 27.9 0 1 0 162.2 68.5Z";
    private static final Path LOGO=PathParser.createPathFromPathData(SHAPES);
    static { LOGO.setFillType(Path.FillType.EVEN_ODD); }

    private Brand() { }

    static float width(float height) { return height*WIDTH/HEIGHT; }
    /** `height` tall, with its left end at `x` and its letters standing on `baseline`. */
    static void draw(Canvas canvas,float x,float baseline,float height,int color) {
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG); paint.setColor(color); canvas.save(); canvas.translate(x,baseline-height); canvas.scale(height/HEIGHT,height/HEIGHT); canvas.drawPath(LOGO,paint); canvas.restore();
    }
    /** For a screen, in the colour of its words. */
    static Drawable logo(Context context,float dp) {
        float tall=dp*context.getResources().getDisplayMetrics().density;
        return new Drawable() {
            @Override public int getIntrinsicWidth() { return (int)Math.ceil(width(tall)); }
            @Override public int getIntrinsicHeight() { return (int)Math.ceil(tall); }
            @Override public void draw(Canvas canvas) { Brand.draw(canvas,getBounds().left,getBounds().top+tall,tall,Md.ON_SURFACE); }
            @Override public void setAlpha(int alpha) { }
            @Override public void setColorFilter(ColorFilter filter) { }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }
}

package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** The pages of a PDF, or a picture, without another app. A tap makes them large enough to read a drawing, and small again. */
final class PaperPage {
    private static final int MOST=30, LARGE=3;
    private PaperPage() { }

    static boolean shows(String type) { return type!=null && (type.equals("application/pdf") || type.startsWith("image/")); }

    static void show(Activity activity,Uri file,String type,String name,Runnable failed) {
        LinearLayout pages=new LinearLayout(activity); pages.setOrientation(LinearLayout.VERTICAL); HorizontalScrollView across=new HorizontalScrollView(activity); across.setHorizontalScrollBarEnabled(false); across.addView(pages); ScrollView whole=new ScrollView(activity); whole.setVerticalScrollBarEnabled(false); whole.addView(across);
        Dialog page=Popup.page(activity,name,whole,Popup.close("Back")); float density=activity.getResources().getDisplayMetrics().density; int width=activity.getResources().getDisplayMetrics().widthPixels-Math.round(2*Md.MARGIN*density);
        Photos.later(()->{
            List<Bitmap> made=new ArrayList<>(); boolean[] all={true};
            try { if(type.equals("application/pdf")) all[0]=pdf(activity,file,width,made); else made.add(picture(activity,file,width*LARGE)); } catch(IOException | RuntimeException | OutOfMemoryError error) { Log.w(App.NAME,"Could not show the file",error); if(made.isEmpty()) { Photos.back(()->{ page.dismiss(); failed.run(); }); return; } all[0]=false; }
            Photos.back(()->{
                if(!page.isShowing()) return; boolean[] large={false}; List<ImageView> views=new ArrayList<>(); Runnable fit=()->{ int wide=large[0]?width*LARGE:width; for(int i=0;i<views.size();i++) { Bitmap one=made.get(i); LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(wide,Math.max(1,Math.round(wide*(one.getHeight()/(float)one.getWidth())))); size.setMargins(0,0,0,Math.round(Md.GAP*density)); views.get(i).setLayoutParams(size); } };
                for(int i=0;i<made.size();i++) { ImageView view=new ImageView(activity); view.setImageBitmap(made.get(i)); view.setBackgroundColor(Tokens.WHITE); view.setContentDescription("Page "+(i+1)); view.setOnTouchListener(new Spot(large,fit,across,whole)); views.add(view); pages.addView(view); } fit.run();
                if(!all[0]) pages.addView(Popup.text(activity,"There are more pages than can be shown here.",Type.BODY,Md.ON_SURFACE_VARIANT));
            });
        });
    }
    /** Enlarges about the place that was tapped. */
    private static final class Spot implements android.view.View.OnTouchListener {
        private final android.view.GestureDetector taps; private android.view.View view;
        Spot(boolean[] large,Runnable fit,HorizontalScrollView across,ScrollView whole) {
            taps=new android.view.GestureDetector(across.getContext(),new android.view.GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDown(android.view.MotionEvent event) { return true; }
                @Override public boolean onSingleTapUp(android.view.MotionEvent event) { float x=event.getX(),y=event.getY()+view.getTop(),by=large[0]?1f/LARGE:LARGE; large[0]=!large[0]; fit.run(); across.post(()->{ across.scrollTo(Math.round(x*by-across.getWidth()/2f),0); whole.scrollTo(0,Math.round(y*by-whole.getHeight()/2f)); }); return true; }
            });
        }
        @Override public boolean onTouch(android.view.View view,android.view.MotionEvent event) { this.view=view; return taps.onTouchEvent(event); }
    }
    /** False if there are more pages than the phone can hold. They are drawn sharper the fewer there are. */
    private static boolean pdf(Activity activity,Uri file,int width,List<Bitmap> into) throws IOException {
        try(ParcelFileDescriptor open=activity.getContentResolver().openFileDescriptor(file,"r")) { if(open==null) throw new IOException("The file cannot be opened"); try(PdfRenderer paper=new PdfRenderer(open)) {
            int count=Math.min(MOST,paper.getPageCount()),wide=width*(count<=3?LARGE:count<=8?2:1);
            for(int i=0;i<count;i++) try(PdfRenderer.Page one=paper.openPage(i)) { int most=one.getWidth()>one.getHeight()?Math.max(wide,Math.min(wide*2,3000)):wide; Bitmap made=Bitmap.createBitmap(most,Math.max(1,Math.round(most*(one.getHeight()/(float)one.getWidth()))),Bitmap.Config.ARGB_8888); made.eraseColor(Color.WHITE); one.render(made,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); into.add(made); }
            return count==paper.getPageCount(); } }
    }
    private static Bitmap picture(Activity activity,Uri file,int most) throws IOException {
        BitmapFactory.Options size=new BitmapFactory.Options(); size.inJustDecodeBounds=true; try(InputStream in=activity.getContentResolver().openInputStream(file)) { BitmapFactory.decodeStream(in,null,size); } BitmapFactory.Options read=new BitmapFactory.Options(); read.inSampleSize=Math.max(1,Integer.highestOneBit(Math.max(1,Math.max(size.outWidth,size.outHeight)/most)));
        try(InputStream in=activity.getContentResolver().openInputStream(file)) { Bitmap made=BitmapFactory.decodeStream(in,null,read); if(made==null) throw new IOException("Not a picture"); return made; }
    }
}

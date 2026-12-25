package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.util.Log;
import android.view.Gravity;
import android.view.OrientationEventListener;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/**
 * ARTO's own camera, as the phone may have no other app for it. A photo goes from here straight to where it is sealed, and
 * never lies open on the phone. It uses the older of Android's two interfaces, which does all that is needed here.
 */
@SuppressWarnings("deprecation")
final class CameraPage implements TextureView.SurfaceTextureListener {
    private static final int ENOUGH=1600;
    private final Activity activity; private final Consumer<byte[]> take; private final Room room; private final TextView count; private final Dialog page; private final OrientationEventListener held;
    private Camera camera; private int turned,angle,taken; private boolean busy,light,front; private MaterialButton flash;

    static void show(Activity activity,Consumer<byte[]> take) { new CameraPage(activity,take); }
    private CameraPage(Activity activity,Consumer<byte[]> take) {
        this.activity=activity; this.take=take; LinearLayout body=new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL); room=new Room(activity); TextureView view=new TextureView(activity); view.setSurfaceTextureListener(this); room.addView(view,new FrameLayout.LayoutParams(-1,-1)); body.addView(room,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout foot=new LinearLayout(activity); foot.setGravity(Gravity.CENTER_VERTICAL); count=Popup.text(activity,"",Type.BODY,Md.ON_SURFACE_VARIANT); count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); foot.addView(count,new LinearLayout.LayoutParams(0,-2,1));
        ImageView shutter=new ImageView(activity); shutter.setImageDrawable(Popup.drawable(activity,"ic_camera",24,Md.onAction)); shutter.setScaleType(ImageView.ScaleType.CENTER); GradientDrawable round=new GradientDrawable(); round.setShape(GradientDrawable.OVAL); round.setColor(Md.action); shutter.setBackground(round); shutter.setContentDescription("Take the photo"); shutter.setOnClickListener(v->shoot()); foot.addView(shutter,new LinearLayout.LayoutParams(dp(56),dp(56)));
        LinearLayout end=new LinearLayout(activity); end.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL); flash=Popup.icon(activity,"ic_flash","Light",this::light); end.addView(flash,new LinearLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH))); foot.addView(end,new LinearLayout.LayoutParams(0,-2,1)); foot.setPadding(0,dp(8),0,dp(8)); body.addView(foot,new LinearLayout.LayoutParams(-1,-2));
        // A photo stands upright however the phone was held.
        held=new OrientationEventListener(activity) { @Override public void onOrientationChanged(int now) { if(now!=ORIENTATION_UNKNOWN) turned=((now+45)/90*90)%360; } };
        page=Popup.page(activity,"Photo",body,Popup.close("Back")); page.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); page.setOnDismissListener(gone->{ held.disable(); stop(); }); held.enable();
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture surface,int width,int height) { start(surface); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface,int width,int height) { }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) { stop(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) { }

    private void start(SurfaceTexture surface) {
        if(camera!=null) return;
        try {
            int which=-1; Camera.CameraInfo info=new Camera.CameraInfo(); for(int i=0;i<Camera.getNumberOfCameras() && which<0;i++) { Camera.getCameraInfo(i,info); if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK) which=i; } if(which<0) { which=0; Camera.getCameraInfo(0,info); }
            front=info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT; angle=info.orientation; camera=Camera.open(which); int screen=activity.getWindowManager().getDefaultDisplay().getRotation()*90; camera.setDisplayOrientation(front?(360-(angle+screen)%360)%360:(angle-screen+360)%360);
            Camera.Parameters how=camera.getParameters(); Camera.Size picture=null,preview=null;
            for(Camera.Size one:how.getSupportedPictureSizes()) if(broad(one) && (picture==null || better(one.width,picture.width))) picture=one; if(picture!=null) how.setPictureSize(picture.width,picture.height);
            for(Camera.Size one:how.getSupportedPreviewSizes()) if(broad(one) && one.width<=1440 && (preview==null || one.width>preview.width)) preview=one; if(preview!=null) how.setPreviewSize(preview.width,preview.height);
            List<String> focus=how.getSupportedFocusModes(); if(focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) how.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE); else if(focus.contains(Camera.Parameters.FOCUS_MODE_AUTO)) how.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            how.setJpegQuality(92); camera.setParameters(how); List<String> lights=how.getSupportedFlashModes(); flash.setVisibility(lights!=null && lights.contains(Camera.Parameters.FLASH_MODE_TORCH)?View.VISIBLE:View.GONE);
            Camera.Size shown=camera.getParameters().getPreviewSize(); room.shape(shown.height/(float)shown.width); camera.setPreviewTexture(surface); camera.startPreview(); busy=false; if(light) { light=false; light(); }
        } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not start the camera",error); stop(); count.setText("The camera cannot be used now"); }
    }
    /** Four by three, as the camera itself sees. */
    private static boolean broad(Camera.Size one) { return Math.abs(one.width*3-one.height*4)<=16; }
    /** The smallest that is large enough, or else the largest. */
    private static boolean better(int one,int than) { return than>=ENOUGH?one>=ENOUGH && one<than:one>than; }
    private void stop() { if(camera==null) return; try { camera.stopPreview(); } catch(RuntimeException gone) { Log.i(App.NAME,"The camera had stopped"); } camera.release(); camera=null; }

    private void light() {
        if(camera==null) return; light=!light; try { Camera.Parameters how=camera.getParameters(); how.setFlashMode(light?Camera.Parameters.FLASH_MODE_TORCH:Camera.Parameters.FLASH_MODE_OFF); camera.setParameters(how); } catch(RuntimeException refused) { light=!light; }
        flash.setIconTint(ColorStateList.valueOf(light?Md.PRIMARY:Md.ON_SURFACE)); flash.setContentDescription(light?"Light, on":"Light");
    }
    private void shoot() {
        if(camera==null || busy) return; busy=true;
        try {
            Camera.Parameters how=camera.getParameters(); how.setRotation(front?(angle-turned+360)%360:(angle+turned)%360); camera.setParameters(how);
            camera.takePicture(null,null,(jpeg,from)->{ busy=false; if(jpeg!=null) { taken++; count.setText(taken==1?"1 photo taken":taken+" photos taken"); take.accept(jpeg); } if(camera!=null) try { camera.startPreview(); } catch(RuntimeException gone) { Log.w(App.NAME,"Could not go on",gone); } });
        } catch(RuntimeException error) { busy=false; Log.w(App.NAME,"Could not take the photo",error); count.setText("The photo was not taken"); }
    }
    private int dp(float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }

    /** Holds what the camera sees in its own proportions, as large as there is room for. */
    private static final class Room extends FrameLayout {
        private float shape=.75f;
        Room(Activity activity) { super(activity); }
        void shape(float shape) { this.shape=shape; requestLayout(); }
        @Override protected void onMeasure(int width,int height) {
            int w=MeasureSpec.getSize(width),h=MeasureSpec.getSize(height),wide=Math.min(w,Math.round(h*shape)); setMeasuredDimension(w,h); for(int i=0;i<getChildCount();i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(wide,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.round(wide/shape),MeasureSpec.EXACTLY));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b) { for(int i=0;i<getChildCount();i++) { View one=getChildAt(i); int x=(r-l-one.getMeasuredWidth())/2,y=(b-t-one.getMeasuredHeight())/2; one.layout(x,y,x+one.getMeasuredWidth(),y+one.getMeasuredHeight()); } }
    }
}

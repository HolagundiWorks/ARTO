package local.dashboard;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.Consumer;

/** The architect and the company. They stand on Home and at the head of the PDFs. */
final class Profile {
    /** Its name, for the backup too. */
    static final String NAME="profile";
    private static final String LOGO="logo"; private static final int MOST=600;
    private static final String[][] ARCHITECT={{"name","Name","120"},{"registration","COA registration number","40"},{"phone","Phone","24"},{"email","Email","120"}},
        COMPANY={{"practice","Company name","120"},{"address","Address","200"},{"company-phone","Office phone","24"},{"website","Website","120"},{"gstin","GSTIN","15"}};
    /** Lets the user pick a picture and hands it over; the activity sets it, as only it can start another app and hear back. */
    static Consumer<Consumer<Uri>> picker=then->{ };
    private Profile() { }

    private static SharedPreferences store(Context context) { return Vault.open(context,NAME); }
    private static String get(Context context,String fact) { return store(context).getString(fact,""); }
    static String about(Context context) { String all=join(get(context,"name"),get(context,"practice")); return all.isEmpty()?"Your name and company, for Home and your PDFs":all; }
    /** For Home: the architect, what is under the name, the company, and what is under that. All empty while nothing is filled in. */
    static String[] card(Context context) { String number=get(context,"registration"); return new String[]{get(context,"name"),join(coa(number),get(context,"phone"),get(context,"email")),get(context,"practice"),join(get(context,"address"),get(context,"company-phone"),get(context,"website"))}; }
    /** What heads a PDF: the company or the architect, and under it the rest. Both empty while nothing is filled in. */
    static String[] head(Context context) {
        String name=get(context,"name"),company=get(context,"practice"),tax=get(context,"gstin"),office=get(context,"company-phone"); boolean firm=!company.isEmpty();
        return new String[]{firm?company:name,join(firm && !name.isEmpty()?"Ar. "+name.replaceFirst("(?i)^ar\\.?\\s+",""):"",coa(get(context,"registration")),office.isEmpty()?get(context,"phone"):office,get(context,"email"),get(context,"website"),get(context,"address"),tax.isEmpty()?"":"GSTIN "+tax)};
    }
    /** By the hour of the day, with the architect's name once there is one. */
    static String greeting(Context context) {
        int hour=java.time.LocalTime.now(PersonalData.HOSPET).getHour(); String name=get(context,"name").replaceFirst("(?i)^ar\\.?\\s+",""); return (hour>=4 && hour<12?"Good morning":hour>=12 && hour<17?"Good afternoon":"Good evening")+(name.isEmpty()?"":", Ar. "+name);
    }
    /** What stands under the greeting on the desk: the company, or what ARTO is. */
    static String under(Context context) { String company=get(context,"practice"); return company.isEmpty()?App.MOTTO:company; }
    /** Whoever uses the app, as others know them. */
    static String me(Context context) { String name=get(context,"name"),company=get(context,"practice"); return !name.isEmpty()?name:!company.isEmpty()?company:"Architect"; }
    private static String coa(String number) { return number.isEmpty()?"":"COA "+number.replaceFirst("(?i)^coa\\s*",""); }
    private static String join(String... parts) { StringBuilder all=new StringBuilder(); for(String part:parts) if(!part.isEmpty()) all.append(all.length()==0?"":" · ").append(part); return all.toString(); }

    /** The company's logo, or null. */
    static Bitmap logo(Context context) { String text=get(context,LOGO); if(text.isEmpty()) return null; try { byte[] file=Base64.decode(text,Base64.NO_WRAP); return BitmapFactory.decodeByteArray(file,0,file.length); } catch(IllegalArgumentException damaged) { return null; } }
    private static boolean logo(Context context,Uri picture) {
        try {
            BitmapFactory.Options size=new BitmapFactory.Options(); size.inJustDecodeBounds=true; try(InputStream in=context.getContentResolver().openInputStream(picture)) { BitmapFactory.decodeStream(in,null,size); }
            int longest=Math.max(size.outWidth,size.outHeight); if(longest<=0) return false; BitmapFactory.Options read=new BitmapFactory.Options(); read.inSampleSize=Math.max(1,Integer.highestOneBit(longest/MOST)); Bitmap made; try(InputStream in=context.getContentResolver().openInputStream(picture)) { made=BitmapFactory.decodeStream(in,null,read); }
            if(made==null) return false; float by=Math.min(1,MOST/(float)Math.max(made.getWidth(),made.getHeight())); if(by<1) made=Bitmap.createScaledBitmap(made,Math.max(1,Math.round(made.getWidth()*by)),Math.max(1,Math.round(made.getHeight()*by)),true);
            ByteArrayOutputStream file=new ByteArrayOutputStream(); made.compress(Bitmap.CompressFormat.PNG,100,file); store(context).edit().putString(LOGO,Base64.encodeToString(file.toByteArray(),Base64.NO_WRAP)).apply(); return true;
        } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not read the logo",error); return false; }
    }

    static void show(Activity activity,Runnable changed) {
        LinearLayout body=new LinearLayout(activity); body.setOrientation(LinearLayout.VERTICAL); fill(activity,body,changed); ScrollView whole=new ScrollView(activity); whole.setVerticalScrollBarEnabled(false); whole.addView(body); Popup.page(activity,"Profile",whole,Popup.close("Back"));
    }
    private static void fill(Activity activity,LinearLayout body,Runnable changed) {
        body.removeAllViews(); Runnable again=()->{ fill(activity,body,changed); changed.run(); };
        section(activity,body,"Architect"); for(String[] one:ARCHITECT) fact(activity,body,one,again); section(activity,body,"Company"); for(String[] one:COMPANY) fact(activity,body,one,again);
        float density=activity.getResources().getDisplayMetrics().density; Bitmap logo=logo(activity); LinearLayout line=Popup.item(activity,"","Logo",logo==null?"A picture from this phone":"Tap to change it",()->picker.accept(picture->{ if(logo(activity,picture)) again.run(); else Md.toast(body,"That picture could not be read"); }));
        if(logo!=null) { line.addView(picture(activity,logo),new LinearLayout.LayoutParams(Math.round(72*density),Math.round(40*density))); LinearLayout.LayoutParams end=new LinearLayout.LayoutParams(Math.round(Md.TOUCH*density),Math.round(Md.TOUCH*density)); end.setMargins(0,0,-Math.round(16*density),0); line.addView(Popup.icon(activity,"ic_trash","Remove the logo",()->{ store(activity).edit().remove(LOGO).apply(); again.run(); }),end); }
        body.addView(line,new LinearLayout.LayoutParams(-1,-2)); rule(activity,body); TextView note=Popup.text(activity,"This stands on Home and at the head of the PDFs you share from ARTO. It is encrypted on this phone.",Type.CAPTION,Md.ON_SURFACE_VARIANT); note.setPadding(0,Math.round(12*density),0,0); body.addView(note);
    }
    /** A logo on white, as most are made for paper. */
    static android.widget.ImageView picture(Activity activity,Bitmap logo) { android.widget.ImageView view=new android.widget.ImageView(activity); int room=Math.round(4*activity.getResources().getDisplayMetrics().density); view.setImageBitmap(logo); view.setBackground(Md.shape(activity,Tokens.WHITE)); view.setPadding(room,room,room,room); view.setContentDescription("Logo"); return view; }
    private static void section(Activity activity,LinearLayout body,String name) { body.addView(Popup.section(activity,name)); rule(activity,body); }
    private static void rule(Activity activity,LinearLayout body) { View rule=new View(activity); rule.setBackgroundColor(Md.OUTLINE_VARIANT); body.addView(rule,new LinearLayout.LayoutParams(-1,Math.round(activity.getResources().getDisplayMetrics().density))); }
    private static void fact(Activity activity,LinearLayout body,String[] one,Runnable again) {
        String value=get(activity,one[0]); boolean tall=value.length()>22; LinearLayout line=Popup.item(activity,"",one[1],tall?value:"",()->Popup.ask(activity,one[1],one[1],value,"Save",Integer.parseInt(one[2]),typed->{ String wrong=Directory.wrong(one[0],typed); if(!wrong.isEmpty()) return wrong; store(activity).edit().putString(one[0],one[0].equals("gstin")?typed.toUpperCase(java.util.Locale.ENGLISH):typed).apply(); again.run(); return null; }));
        if(!tall) { TextView end=Popup.text(activity,value.isEmpty()?"Add":value,Type.BODY,value.isEmpty()?Md.PRIMARY:Md.ON_SURFACE_VARIANT); end.setGravity(Gravity.RIGHT); line.addView(end); line.setContentDescription(one[1]+", "+(value.isEmpty()?"empty":value)); } body.addView(line,new LinearLayout.LayoutParams(-1,-2)); rule(activity,body);
    }
}

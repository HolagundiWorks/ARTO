package local.dashboard;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.GeneralSecurityException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The photos of site visits and snags: made smaller, and each sealed in a file of the app's own with the key of the Vault. */
final class Photos {
    private static final int LONGEST=1280,QUALITY=80;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor(); private static final Handler main=new Handler(Looper.getMainLooper());
    private static final LruCache<String,Bitmap> small=new LruCache<String,Bitmap>(8<<20) { @Override protected int sizeOf(String key,Bitmap value) { return value.getByteCount(); } };
    private Photos() { }

    static File folder(Context context) { File folder=new File(context.getFilesDir(),"photos"); folder.mkdirs(); return folder; }
    /** The names of all there are. */
    static String[] all(Context context) { String[] names=folder(context).list((folder,name)->PhotoPack.known(name)); if(names==null) return new String[0]; java.util.Arrays.sort(names); return names; }


    /** When a picture says it was taken, or 0. */
    static long taken(byte[] picture) {
        try(InputStream in=new java.io.ByteArrayInputStream(picture)) {
            String when=new ExifInterface(in).getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL); if(when==null) return 0;
            SimpleDateFormat form=new SimpleDateFormat("yyyy:MM:dd HH:mm:ss",Locale.ENGLISH); form.setTimeZone(java.util.TimeZone.getTimeZone(PersonalData.HOSPET)); return form.parse(when).getTime();
        } catch(IOException | ParseException | RuntimeException none) { return 0; }
    }
    /** Keeps a copy, upright and of a moderate size, under a strip that says where, when, by whom and for which project it was taken, as far as that is known. */
    static Report.Photo take(Context context,byte[] picture,long at,String place,int near,String project) throws IOException {
        BitmapFactory.Options size=new BitmapFactory.Options(); size.inJustDecodeBounds=true; BitmapFactory.decodeByteArray(picture,0,picture.length,size);
        int longest=Math.max(size.outWidth,size.outHeight); if(longest<=0) throw new IOException("Not a picture"); int turn=0;
        try(InputStream in=new java.io.ByteArrayInputStream(picture)) { switch(new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,0)) { case ExifInterface.ORIENTATION_ROTATE_90: turn=90; break; case ExifInterface.ORIENTATION_ROTATE_180: turn=180; break; case ExifInterface.ORIENTATION_ROTATE_270: turn=270; break; default: } } catch(IOException none) { /* a picture without such notes */ }
        BitmapFactory.Options read=new BitmapFactory.Options(); read.inSampleSize=Math.max(1,Integer.highestOneBit(longest/LONGEST)); Bitmap made=BitmapFactory.decodeByteArray(picture,0,picture.length,read); if(made==null) throw new IOException("Not a picture");
        float by=Math.min(1,LONGEST/(float)Math.max(made.getWidth(),made.getHeight())); Matrix how=new Matrix(); how.postScale(by,by); how.postRotate(turn); made=Bitmap.createBitmap(made,0,0,made.getWidth(),made.getHeight(),how,true);
        String who=Profile.me(context); if(who.equals("Architect")) who=""; made=stamp(made,who,project,new Report.Photo("",at,place,near).caption().replace("\n","  \u00b7  "));
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(); made.compress(Bitmap.CompressFormat.JPEG,QUALITY,bytes); String id=ReportStore.fresh(); put(context,id,Exif.with(bytes.toByteArray(),at,place,near,project,who)); return new Report.Photo(id,at,place,near);
    }
    /** The strip stands over the photo and hides nothing of it. */
    private static Bitmap stamp(Bitmap photo,String by,String project,String where) {
        int wide=photo.getWidth(),pad=Math.round(wide*.02f),size=Math.round(wide*.026f),tall=Math.round(size*2.7f)+pad*2; Bitmap made=Bitmap.createBitmap(wide,photo.getHeight()+tall,Bitmap.Config.ARGB_8888); android.graphics.Canvas canvas=new android.graphics.Canvas(made); canvas.drawColor(Tokens.WHITE); canvas.drawBitmap(photo,0,tall,null);
        float logo=wide*.064f; Brand.draw(canvas,pad,tall/2f+logo/2,logo,Tokens.BLACK); float from=pad*2+Brand.width(logo),room=wide-pad-from; android.graphics.Paint words=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); words.setColor(Tokens.BLACK); words.setTextAlign(android.graphics.Paint.Align.RIGHT);
        String first=by.isEmpty()?project:project.isEmpty()?by:by+"  ·  "+project; float y=where.isEmpty() || first.isEmpty()?tall/2f+size*.36f:pad+size;
        for(int i=0;i<2;i++) { String line=i==0?first:where; if(line.isEmpty()) continue; words.setTypeface(Md.print(i==0?700:400)); words.setTextSize(size); float long1=words.measureText(line); if(long1>room) words.setTextSize(size*room/long1); canvas.drawText(line,wide-pad,y,words); y+=size*1.5f; } return made;
    }
    /** A copy with its marks drawn in, for others, in Downloads. */
    static Uri export(Context context,Report.Photo photo,String project) throws IOException {
        byte[] jpeg=get(context,photo.id); BitmapFactory.Options read=new BitmapFactory.Options(); read.inMutable=true; Bitmap made=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,read); if(made==null) throw new IOException("Not a picture"); String by=Profile.me(context);
        if(!photo.marks.isEmpty()) { Markup.draw(new android.graphics.Canvas(made),new android.graphics.RectF(0,0,made.getWidth(),made.getHeight()),Stroke.read(photo.marks)); ByteArrayOutputStream bytes=new ByteArrayOutputStream(); made.compress(Bitmap.CompressFormat.JPEG,90,bytes); jpeg=Exif.with(bytes.toByteArray(),photo.at,photo.place,photo.near,project,by.equals("Architect")?"":by); }
        android.content.ContentValues values=new android.content.ContentValues(); values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME,Backup.name(project.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+"," ").trim()+" photo").replace(".json",".jpg")); values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE,"image/jpeg"); values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,"Download/"+App.NAME);
        android.content.ContentResolver files=context.getContentResolver(); Uri uri=files.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,values); if(uri==null) throw new IOException("Downloads refused the file");
        try(OutputStream out=files.openOutputStream(uri)) { out.write(jpeg); } catch(IOException | RuntimeException error) { files.delete(uri,null,null); throw error; } return uri;
    }
    /** The whole of a picture that was picked. */
    static byte[] read(Context context,Uri from) throws IOException {
        ByteArrayOutputStream all=new ByteArrayOutputStream(); try(InputStream in=context.getContentResolver().openInputStream(from)) { if(in==null) throw new IOException("Nothing there"); byte[] part=new byte[65536]; for(int count;(count=in.read(part))>0;) { all.write(part,0,count); if(all.size()>60<<20) throw new IOException("Too large"); } } return all.toByteArray();
    }

    static void put(Context context,String id,byte[] jpeg) throws IOException {
        File whole=new File(folder(context),id),part=new File(folder(context),id+".part");
        try(FileOutputStream out=new FileOutputStream(part)) { out.write(Vault.seal(context,about(id),jpeg)); out.getFD().sync(); } catch(GeneralSecurityException error) { throw new IOException(error); }
        if(!part.renameTo(whole)) throw new IOException("Could not keep the photo");
    }
    static byte[] get(Context context,String id) throws IOException {
        if(!PhotoPack.known(id)) throw new IOException("Not a photo"); File file=new File(folder(context),id); byte[] whole=new byte[(int)file.length()];
        try(java.io.DataInputStream in=new java.io.DataInputStream(new FileInputStream(file))) { in.readFully(whole); return Vault.open(context,about(id),whole); } catch(GeneralSecurityException error) { throw new IOException(error); }
    }
    private static String about(String id) { return "photo/"+id; }
    static void delete(Context context,String id) { if(PhotoPack.known(id)) new File(folder(context),id).delete(); small.remove(id); }

    /** Not much larger than `most` on its longest side; null if it is gone or damaged. */
    static Bitmap picture(Context context,String id,int most) {
        try {
            byte[] jpeg=get(context,id); BitmapFactory.Options size=new BitmapFactory.Options(); size.inJustDecodeBounds=true; BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,size);
            size.inSampleSize=1; while(Math.max(size.outWidth,size.outHeight)/(size.inSampleSize*2)>=most) size.inSampleSize*=2; size.inJustDecodeBounds=false; return BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,size);
        } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not open a photo",error); return null; }
    }
    /** Puts it into a view once it is open. */
    static void show(ImageView view,String id) {
        Bitmap ready=small.get(id); if(ready!=null) { view.setImageBitmap(ready); return; }
        Context app=view.getContext().getApplicationContext(); worker.execute(()->{ Bitmap made=picture(app,id,160); if(made!=null) { small.put(id,made); main.post(()->view.setImageBitmap(made)); } });
    }
    /** Does slow work with photos in turn, away from the screen. */
    static void later(Runnable work) { worker.execute(work); }
    static void back(Runnable work) { main.post(work); }
}

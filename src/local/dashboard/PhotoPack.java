package local.dashboard;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.crypto.spec.SecretKeySpec;

/**
 * The photos of site visits and snags in one ZIP file, beside the backup, which would grow too large with them. With a
 * backup password each photo is encrypted under a key of the file's own, and that key under the password.
 */
final class PhotoPack {
    private static final String KEY="key.json",PLAIN=".jpg",SEALED=".sealed"; private static final int LARGEST=8<<20;

    private PhotoPack() { }

    static Uri export(Context context) throws IOException {
        ContentResolver files=context.getContentResolver(); ContentValues values=new ContentValues(); values.put(MediaStore.MediaColumns.DISPLAY_NAME,Backup.name(App.NAME+" photos").replace(".json",".zip")); values.put(MediaStore.MediaColumns.MIME_TYPE,"application/zip"); values.put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/"+App.NAME);
        Uri uri=files.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values); if(uri==null) throw new IOException("Downloads refused the file");
        try(OutputStream out=files.openOutputStream(uri)) { write(out,Photos.all(context),name->Photos.get(context,name),BackupPassword.of(context)); return uri; } catch(IOException | GeneralSecurityException | RuntimeException error) { files.delete(uri,null,null); throw error instanceof IOException?(IOException)error:new IOException(error); }
    }
    interface Source { byte[] get(String name) throws IOException; }
    interface Taker { void put(String name,byte[] jpeg) throws IOException; }
    static void write(OutputStream to,String[] names,Source from,String password) throws IOException, GeneralSecurityException {
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(to))) {
            zip.setLevel(0); SecretKeySpec key=null; if(!password.isEmpty()) { byte[] own=Crypt.random(32); key=new SecretKeySpec(own,"AES"); entry(zip,KEY,Crypt.lock(App.NAME,password,Base64.getEncoder().encodeToString(own)).getBytes(StandardCharsets.UTF_8)); }
            for(String name:names) { byte[] jpeg; try { jpeg=from.get(name); } catch(IOException damaged) { continue; } entry(zip,name+(key==null?PLAIN:SEALED),key==null?jpeg:Crypt.seal(key,name,jpeg)); }
        }
    }
    /** Such a name is one that this app gave, and leads to no other folder. */
    static boolean known(String name) { return name.matches("[0-9a-f-]{36}"); }
    private static void entry(ZipOutputStream zip,String name,byte[] bytes) throws IOException { zip.putNextEntry(new ZipEntry(name)); zip.write(bytes); zip.closeEntry(); }
    static boolean is(byte[] head) { return head.length>=4 && head[0]=='P' && head[1]=='K' && head[2]==3 && head[3]==4; }
    /** Its key as it is locked under the password, or nothing if it has none. */
    static String lock(InputStream from) throws IOException { try(ZipInputStream zip=new ZipInputStream(from)) { ZipEntry first=zip.getNextEntry(); return first!=null && first.getName().equals(KEY)?new String(whole(zip),StandardCharsets.UTF_8):""; } }
    /** Gives how many it held. One of another name than this app gives is passed over. `own` is the opened key, or nothing. */
    static int read(InputStream from,String own,Taker to) throws IOException, GeneralSecurityException {
        int count=0; SecretKeySpec key=own.isEmpty()?null:new SecretKeySpec(Base64.getDecoder().decode(own),"AES");
        try(ZipInputStream zip=new ZipInputStream(from)) {
            for(ZipEntry one;(one=zip.getNextEntry())!=null;) {
                String name=one.getName(); boolean sealed=name.endsWith(SEALED); if(!sealed && !name.endsWith(PLAIN)) continue; name=name.substring(0,name.length()-(sealed?SEALED:PLAIN).length()); if(!known(name)) continue;
                byte[] bytes=whole(zip); if(sealed) { if(key==null) throw new GeneralSecurityException("No key in the file"); bytes=Crypt.open(key,name,bytes); } if(bytes.length<3 || bytes[0]!=(byte)0xff || bytes[1]!=(byte)0xd8) continue;
                to.put(name,bytes); count++;
            }
        }
        return count;
    }
    private static byte[] whole(InputStream in) throws IOException { ByteArrayOutputStream bytes=new ByteArrayOutputStream(); byte[] part=new byte[16384]; for(int count;(count=in.read(part))>0;) { bytes.write(part,0,count); if(bytes.size()>LARGEST) throw new IOException("Too large for a photo"); } return bytes.toByteArray(); }

}

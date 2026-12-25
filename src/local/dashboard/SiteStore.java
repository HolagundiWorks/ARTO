package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Contractors' rate lists and the measurements taken by them, each as the file it came in or will be sent as. */
final class SiteStore {
    /** Its name, for the backup too. */
    static final String NAME="site";
    private static final String LIST="list-", SHEET="sheet-", OF="project-";
    private final SharedPreferences data;

    SiteStore(Context context) { data=Vault.open(context,NAME); }

    /** Newest first. One that is damaged is passed over, kept, and hides no other. */
    List<SiteFile> lists() { return all(LIST); }
    List<SiteFile> sheets() { return all(SHEET); }
    private List<SiteFile> all(String kind) {
        List<SiteFile> files=new ArrayList<>();
        for(java.util.Map.Entry<String,?> one:data.getAll().entrySet()) if(one.getKey().startsWith(kind)) try { files.add(SiteFile.read((String)one.getValue())); }
        catch(IOException error) { Log.w("ARLU","Could not read "+one.getKey(),error); }
        files.sort((a,b)->Long.compare(b.made,a.made));
        return files;
    }

    /** Measurements by this rate list, not stored until saved. They hold a copy of it, so they need the list no more. */
    SiteFile start(SiteFile list,String code) {
        try {
            SiteFile sheet=SiteFile.read(list.text()); sheet.sheet=UUID.randomUUID().toString(); sheet.code=SiteFile.plain(code); sheet.made=System.currentTimeMillis(); sheet.imperial=data.getBoolean("imperial",true);
            return sheet;
        } catch(IOException impossible) { throw new IllegalStateException(impossible); }
    }
    /** Measurements by items made here. */
    SiteFile own(String work) { SiteFile sheet=SiteFile.own(UUID.randomUUID().toString(),UUID.randomUUID().toString(),work,System.currentTimeMillis()); sheet.imperial=data.getBoolean("imperial",true); return sheet; }
    void rememberUnit(boolean imperial) { data.edit().putBoolean("imperial",imperial).apply(); }

    private static String key(SiteFile file) { return file.measured()?SHEET+file.sheet:LIST+file.get("contract"); }
    void save(SiteFile file) { data.edit().putString(key(file),file.text()).apply(); }
    void delete(SiteFile file) { data.edit().remove(key(file)).remove(OF+file.sheet).apply(); }

    /** The project the measurements are kept under, by its id in the Directory; empty if under none. It stays on this phone and is not sent with them. */
    String project(SiteFile sheet) { return data.getString(OF+sheet.sheet,""); }
    void place(SiteFile sheet,String project) { if(project.isEmpty()) data.edit().remove(OF+sheet.sheet).apply(); else data.edit().putString(OF+sheet.sheet,project).apply(); }
    /** Those of a project, newest first. With an empty id, those under no project, or under one that is gone. */
    List<SiteFile> sheets(String project,Directory directory) {
        java.util.Set<String> known=new java.util.HashSet<>(); for(Directory.Entry one:directory.all(Directory.Kind.PROJECT)) known.add(one.id);
        List<SiteFile> found=sheets(); found.removeIf(one->{ String of=project(one); return project.isEmpty()?known.contains(of):!of.equals(project); }); return found;
    }
}

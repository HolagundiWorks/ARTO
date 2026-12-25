package local.dashboard;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;


import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** ARTO: Home, projects with their clients and contractors, tasks, the schedule, and the architect's tools. */
public final class ArtoActivity extends AppCompatActivity implements Host, MeasureEditor.Speaker {
    private static final int HOME=0, PROJECTS=1, TASKS=2, SCHEDULE=3, TOOLS=4, SUN=5, CALCULATOR=6, BYELAWS=7, NOTES=8, SITE=9, REPORT=10, RECORD=11;
    private final ActivityResultLauncher<String[]> calendar=registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),given->schedule().permitted());
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ActivityResultLauncher<String> microphone=registerForActivityResult(new ActivityResultContracts.RequestPermission(),yes->voice().permitted(yes));
    private Outside outside; private HomeView home; private DirectoryView projects; private TasksView tasks; private ScheduleView schedule; private SunWindView sun; private CalculatorView calculator; private ByloView bylo; private View back; private TextView title; private NotesView notes; private SiteView site; private ReportView reports; private RecordView records; private View[] pages; private SidePanel menu; private boolean viaTools; private int page=HOME; private Voice voice; private long lastBackup; private int battery=-1; private String charging="Unknown";

    private final BroadcastReceiver power=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) {
            int level=intent.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=intent.getIntExtra(BatteryManager.EXTRA_SCALE,100),status=intent.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
            battery=level<0 || scale<=0?-1:Math.round(100f*level/scale); charging=status==BatteryManager.BATTERY_STATUS_FULL?"Full":status==BatteryManager.BATTERY_STATUS_CHARGING?"Charging":intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0?"Plugged in":"On battery";
        }
    };
    private final Runnable tick=new Runnable() {
        @Override public void run() { home.update(); if(page==HOME) { String now=Profile.greeting(ArtoActivity.this); if(!now.contentEquals(title.getText())) title.setText(now); } outside.refresh(); if(System.currentTimeMillis()-lastBackup>=3600000) backUp(); Esti.often(ArtoActivity.this,ArtoActivity.this::hasWindowFocus,ArtoActivity.this::synced); handler.postDelayed(this,1000); }
    };

    @Override protected void onCreate(Bundle state) {
        Look.before(this); super.onCreate(state); Md.init(this); Look.apply(this); edges(); City.chosen(this).use();
        outside=new Outside(this,()->{ if(home!=null) home.refresh(); Widgets.update(this); });
        home=new HomeView(this,outside,()->show(SCHEDULE),()->show(TASKS),()->City.pick(this,this::moved)); projects=new DirectoryView(this); projects.changed=this::top; projects.laws=(project,one)->{ bylo.project(project,one); show(BYELAWS); }; projects.sites=(project,file,begin)->{ show(SITE); if(file!=null) site.open(project,file); else if(begin) site.begin(project); else site.project(project); }; tasks=new TasksView(this); schedule=new ScheduleView(this,()->calendar.launch(CalendarSync.ASK)); sun=new SunWindView(this,outside); calculator=new CalculatorView(this); bylo=new ByloView(this,open->top(),keys->{ }); notes=new NotesView(this); site=new SiteView(this,()->pick(ratePicker));
        reports=new ReportView(this); reports.camera=this::photograph; reports.pictures=()->{ try { photoPicker.launch(new String[]{"image/*"}); } catch(ActivityNotFoundException missing) { reports.say("This phone has no file picker"); } }; reports.leave=()->show(PROJECTS); projects.reports=(project,kind,one,begin)->{ reports.open(project,kind,one,begin); show(REPORT); }; schedule.minutes=this::minutes;
        records=new RecordView(this); records.leave=()->show(PROJECTS); records.show=()->show(RECORD); records.weather=this::sky; records.files=take->{ attach=take; try { filePicker.launch(new String[]{"*/*"}); } catch(ActivityNotFoundException missing) { toast("This phone has no file picker"); } }; projects.records=(project,kind,one)->{ if(one==null) records.begin(project,kind); else records.open(project,one); };
        pages=new View[]{home,projects,tasks,schedule,tools(),sun,calculator,bylo,notes,site,reports,records};
        voice=new Voice(this,this::perform,()->microphone.launch(android.Manifest.permission.RECORD_AUDIO)); notes.dictation(voice::dictate); notes.whole=open->top(); site.whole=open->top();
        LinearLayout screen=new LinearLayout(this); screen.setOrientation(LinearLayout.VERTICAL); screen.setPadding(0,above,0,0); Popup.logo(this,screen,Md.MARGIN); screen.addView(topBar(),new LinearLayout.LayoutParams(-1,dp(Md.BAR)));
        FrameLayout room=new FrameLayout(this); for(View page:pages) room.addView(page,new FrameLayout.LayoutParams(-1,-1)); screen.addView(room,new LinearLayout.LayoutParams(-1,0,1));
        screen.setBackgroundColor(Md.SURFACE); menu=new SidePanel(this,screen,MENU,above,this::choose); setContentView(menu);
        Profile.picker=then->{ picture=then; try { logoPicker.launch(new String[]{"image/*"}); } catch(ActivityNotFoundException missing) { toast("This phone has no file picker"); } }; App.host=this; if(state!=null) { calculator.type(state.getString("typed","")); bylo.place(state.getString("project","")); reports.pending(state.getString("photo","")); } int first=state==null?HOME:state.getInt("page",HOME); show(first==REPORT && !reports.place(state.getString("report","")) || first==RECORD && !records.place(state.getString("record",""))?PROJECTS:first);
        if(Vault.lost(this)) handler.post(()->Popup.show(this,"This phone has lost its key",Popup.text(this,"Notes, plans and site measurements are kept encrypted, and the phone no longer has the key to them, as can happen when its security is reset. Restore them from the last backup in Downloads/ARTO, under Settings, Backup.",Type.TITLE,Md.ON_SURFACE),600,Popup.close("Close")));
        // Not again when Android brings the screen back.
        if(state==null) opened(getIntent());
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration now) { super.onConfigurationChanged(now); Look.follow(this); }
    @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); Look.follow(this); }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state); state.putInt("page",page); state.putString("typed",calculator.typed()); state.putString("project",bylo.place()); state.putString("report",reports.place()); state.putString("record",records.place()); state.putString("photo",reports.pending()); }
    private Voice voice() { return voice; }
    private ScheduleView schedule() { return schedule; }

    /** The page reaches under the phone's own bars; only its top bar keeps clear of the clock. */
    private int above;
    private void edges() {
        float density=getResources().getDisplayMetrics().density; int under;
        if(Build.VERSION.SDK_INT>=30) { android.graphics.Insets in=getWindowManager().getCurrentWindowMetrics().getWindowInsets().getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout()); above=in.top; under=in.bottom; }
        else { above=system("status_bar_height"); under=system("navigation_bar_height"); }
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(),false); getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0); if(Build.VERSION.SDK_INT>=29) getWindow().setNavigationBarContrastEnforced(false);
        Md.edge=Math.round(under/density)+4; Md.below=Md.edge+Md.GAP;
    }
    private int system(String name) { int id=getResources().getIdentifier(name,"dimen","android"); return id==0?0:getResources().getDimensionPixelSize(id); }

    private static final int MODEL=-1, DESK=-2;
    private void stand() { standing.launch(new Intent(this,DeskActivity.class)); }
    private View desk;
    /** Home on its side, on a desk. A list tapped there opens here. */
    private final ActivityResultLauncher<Intent> standing=registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),result->{ if(result.getData()!=null) show(result.getData().getBooleanExtra(DeskActivity.TASKS,false)?TASKS:SCHEDULE); });

    /** The same on every page: the way back out of what is open, where one is, the microphone and the settings. */
    private View topBar() {
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(dp(Md.MARGIN),0,0,0);
        back=tool("ic_back","Back",this::back); LinearLayout.LayoutParams first=new LinearLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); first.setMargins(-dp(Md.EDGE),0,0,0); top.addView(back,first);
        title=Popup.text(this,"",Type.TITLE,Md.ON_SURFACE); Md.face(title,600); Md.heading(title); title.setSingleLine(true); title.setEllipsize(android.text.TextUtils.TruncateAt.END); top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        desk=tool("ic_desk","Desk display",this::stand); top.addView(desk,new LinearLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH))); top.addView(tool("ic_mic","Speak a command",()->voice.command()),new LinearLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH))); top.addView(tool("carbon_settings","Settings",()->SettingsPage.show(this)),new LinearLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH))); top.addView(tool("ic_menu","Menu",()->menu.toggle()),new LinearLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH))); return top;
    }
    private MaterialButton tool(String icon,String name,Runnable click) {
        return Popup.icon(this,icon,name,click);
    }
    /** The places of the side panel, by their pages, with name and icon. */
    private static final int[] ORDER={HOME,PROJECTS,TASKS,SCHEDULE,CALCULATOR,NOTES,TOOLS};
    private static final String[][] MENU={{"Home","carbon_home"},{"Projects","ic_project"},{"Tasks","plan_checklist"},{"Schedule","carbon_calendar"},{"Calculator","tool_square"},{"Notes","tool_notes"},{"Tools","ic_tools"}};
    private static final String[][] PLACES={{"Home","carbon_home","Home"},{"Projects","ic_project","Projects"},{"Tasks","plan_checklist","Tasks"},{"Schedule","carbon_calendar","Schedule"},{"Tools","ic_tools","Tools"}};
    /** The pages after Tools, in their order: icon, name and what each is for. */
    private static final String[][] TOOLBOX={{"tool_sun","Sun path and wind","Any day of the year"},{"tool_square","Calculator","Feet, inches and metres"},{"tool_laws","Bye-laws","FAR, setbacks, parking"},{"tool_notes","Notes","Text, sizes, selections"},{"tool_tape","Site measurements","Own items or a rate list"}};
    /** Two in a row, parted by rules: a sign, the name and a word about it. */
    private View tools() {
        LinearLayout list=new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); list.setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),dp(Md.below)); LinearLayout[] line={null}; int[] places={SUN,MODEL,BYELAWS,NOTES,CALCULATOR,DESK};
        for(int i=0;i<places.length;i++) {
            int to=places[i]; String[] one=to==MODEL?new String[]{"tool_model","Building model","Storeys and surroundings"}:to==DESK?new String[]{"ic_desk","Desk display","On its side, screen always on"}:TOOLBOX[to-TOOLS-1]; if(i%2==0) { line[0]=new LinearLayout(this); list.addView(line[0],new LinearLayout.LayoutParams(-1,-2)); View rule=new View(this); rule.setBackgroundColor(Md.OUTLINE_VARIANT); list.addView(rule,new LinearLayout.LayoutParams(-1,dp(1))); } else { View rule=new View(this); rule.setBackgroundColor(Md.OUTLINE_VARIANT); line[0].addView(rule,new LinearLayout.LayoutParams(dp(1),-1)); }
            LinearLayout tile=new LinearLayout(this); tile.setOrientation(LinearLayout.VERTICAL); tile.setPadding(i%2==0?0:dp(12),dp(12),dp(8),dp(12)); ImageView sign=new ImageView(this); sign.setImageDrawable(Popup.drawable(this,one[0],28,Md.PRIMARY)); tile.addView(sign,new LinearLayout.LayoutParams(dp(28),dp(28)));
            TextView name=Popup.text(this,one[1],Type.TITLE,Md.ON_SURFACE); Md.face(name,500); name.setPadding(0,dp(8),0,dp(2)); tile.addView(name); tile.addView(Popup.text(this,one[2],Type.CAPTION,Md.ON_SURFACE_VARIANT)); tile.setBackground(Md.press(this,0)); tile.setContentDescription(one[1]+", "+one[2]);
            tile.setOnClickListener(v->{ if(to==DESK) stand(); else if(to==MODEL) ModelPage.show(this,java.time.LocalDate.now(PersonalData.HOSPET),600,sun::remodel); else { if(to==BYELAWS) bylo.tool(); viaTools=true; show(to); } }); line[0].addView(tile,new LinearLayout.LayoutParams(0,-2,1));
        }
        if(places.length%2==1) { View rule=new View(this); rule.setBackgroundColor(Md.OUTLINE_VARIANT); line[0].addView(rule,new LinearLayout.LayoutParams(dp(1),-1)); line[0].addView(new View(this),new LinearLayout.LayoutParams(0,1,1)); }
        android.widget.ScrollView whole=new android.widget.ScrollView(this); whole.setBackgroundColor(Md.SURFACE); whole.setVerticalScrollBarEnabled(false); whole.addView(list); return whole;
    }
    /** A place tapped in the side panel. The one that is open goes back to its beginning. */
    private void choose(int place) { int to=ORDER[place]; viaTools=false; if(to==NOTES) notes.closeNote(); if(to==page) { if(to==PROJECTS) projects.showAll(); if(to==SCHEDULE) schedule.toToday(); } show(to); }
    private void show(int to) {
        page=to; for(int i=0;i<pages.length;i++) pages[i].setVisibility(i==to?View.VISIBLE:View.GONE); menu.mark(place(to)); if(to!=BYELAWS) bylo.rest(); if(to!=NOTES) notes.hideKeyboard();
        if(to==HOME) home.refresh(); if(to==PROJECTS) projects.refresh(); if(to==TASKS) tasks.reload(); if(to==SCHEDULE) schedule.reload(); if(to==SUN) sun.open(); top();
    }
    /** Where a page is in the side panel, or the place it belongs to. */
    private int place(int page) { int of=page==SITE || page==REPORT || page==RECORD || page==BYELAWS && bylo.within()?PROJECTS:page==SUN || page==BYELAWS?TOOLS:page; for(int i=0;i<ORDER.length;i++) if(ORDER[i]==of) return i; return -1; }
    /** Opened from the side panel, where the calculator and the notes are places of their own. */
    private boolean first(int page) { return page<=TOOLS || (page==CALCULATOR || page==NOTES) && !viaTools; }
    /** What the top bar says of the page. */
    private void top() {
        if(title==null || menu==null) return; boolean open=!first(page) || page==PROJECTS && projects.opened() || page==NOTES && notes.opened();
        back.setVisibility(open?View.VISIBLE:View.GONE); desk.setVisibility(page==HOME?View.VISIBLE:View.GONE); title.setText(page==HOME?Profile.greeting(this):page==REPORT?reports.title():page==RECORD?records.title():page>TOOLS?TOOLBOX[page-TOOLS-1][1]:PLACES[page][2]);
    }

    @Override public void dictate(java.util.function.Consumer<String> into) { voice.dictate(into); }

    private boolean back() {
        if(at(PROJECTS) && projects.back() || at(BYELAWS) && bylo.back() || at(NOTES) && notes.back() || at(SITE) && site.back()) return true;
        if(first(page)) return false; show(page==SITE || page==REPORT || page==RECORD || page==BYELAWS && bylo.within()?PROJECTS:TOOLS); return true;
    }
    private boolean at(int page) { return pages[page].getVisibility()==View.VISIBLE; }

    /** Another city, or another setting of what Home shows. */
    /** Shows what came from the office. Anything open here was saved before. */
    void synced() { switch(page) { case PROJECTS: projects.reload(); break; case TASKS: tasks.reload(); break; case SITE: site.reload(); break; case REPORT: reports.reload(); break; case RECORD: records.reload(); break; default: home.update(); } }
    void moved() {
        City.chosen(this).use();
        home.moved(); outside.again(); if(at(SUN)) sun.open();
    }

    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); opened(intent); }
    /** A contractor's rate list that another app opened with ARTO or shared to it. */
    private void opened(Intent intent) {
        if((intent.getFlags()&Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)!=0) return;
        if(Widgets.OPEN.equals(intent.getAction())) { widget(String.valueOf(intent.getStringExtra(Widgets.PLACE))); return; }
        Uri file=Intent.ACTION_VIEW.equals(intent.getAction())?intent.getData():Intent.ACTION_SEND.equals(intent.getAction())?intent.getParcelableExtra(Intent.EXTRA_STREAM):null;
        if(file!=null && "content".equals(file.getScheme())) { if(!at(SITE)) site.project(""); show(SITE); site.receive(file); }
    }
    /** From a widget on the home screen. */
    private void widget(String place) {
        if(menu.shown()) menu.toggle(); viaTools=false;
        switch(place) {
            case "projects": show(PROJECTS); break;
            case "tasks": show(TASKS); break;
            case "task": show(TASKS); tasks.begin(false,""); break;
            case "schedule": show(SCHEDULE); break;
            case "meeting": show(SCHEDULE); schedule.begin(""); break;
            case "calculator": show(CALCULATOR); break;
            case "notes": notes.closeNote(); show(NOTES); break;
            case "measure": site.project(""); show(SITE); break;
            default: show(HOME);
        }
    }
    @Override public void onBackPressed() { if(menu.shown()) { menu.toggle(); return; } if(back()) return; if(!at(HOME)) show(HOME); else moveTaskToBack(true); }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] results) { super.onRequestPermissionsResult(request,names,results); if(request==Site.ASK) { if(at(REPORT)) reports.answered(); else site.answered(); } }

    // Minutes, site visits and snags

    /** The minutes of a meeting in the schedule. New ones first need the project they are kept in. */
    private void minutes(PersonalData.Entry meeting) {
        Report there=new ReportStore(this).minutes(meeting.id); Directory.Entry of=there==null?null:new Directory(this).find(Directory.Kind.PROJECT,there.project); if(of!=null) { projects.open(of); reports.open(of,there.kind,there,false); show(REPORT); return; }
        projects.project("Minutes for which project?",project->{ projects.open(project); reports.meeting(project,meeting); show(REPORT); });
    }
    /** As it stands on Home, for the daily site log. */
    private String sky() { double degrees=outside.temperature(); return Double.isNaN(degrees)?"":Math.round(degrees)+"°C, "+outside.sky().toLowerCase(Locale.ENGLISH); }
    private java.util.function.Consumer<Uri> attach=uri->{ };
    /** For the file of a drawing. The leave to read it has to outlast this run of the app. */
    private final ActivityResultLauncher<String[]> filePicker=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{ if(uri==null) return; try { getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch(SecurityException once) { Log.w(App.NAME,"This file can only be read now",once); toast("That place does not let ARTO keep a file"); return; } attach.accept(uri); });
    private java.util.function.Consumer<byte[]> shot=jpeg->{ };
    private void photograph(java.util.function.Consumer<byte[]> take) { shot=take; if(checkSelfPermission(android.Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) CameraPage.show(this,take); else cameraAllowed.launch(android.Manifest.permission.CAMERA); }
    private final ActivityResultLauncher<String> cameraAllowed=registerForActivityResult(new ActivityResultContracts.RequestPermission(),yes->{ if(yes) CameraPage.show(this,shot); else reports.say("ARTO needs the camera permission for this. Allow it in the phone’s settings."); });
    private final ActivityResultLauncher<String[]> photoPicker=registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments() {
        // Among the pictures, rather than wherever a file was last looked for.
        @Override public Intent createIntent(Context context,String[] types) { return super.createIntent(context,types).putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildRootUri("com.android.providers.media.documents","images_root")); }
    },uris->reports.take(uris));

    @Override protected void onStart() { super.onStart(); registerReceiver(power,new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); PomodoroTimer.restore(this); calculator.show(); backUp(); handler.post(tick); voice.started(true); if(page==SCHEDULE) schedule.reload(); }
    @Override protected void onStop() { voice.started(false); Widgets.update(this); backUp(); handler.removeCallbacks(tick); unregisterReceiver(power); super.onStop(); }
    @Override protected void onDestroy() { if(App.host==this) { App.host=null; Profile.picker=then->{ }; } voice.close(); outside.close(); super.onDestroy(); }
    private void backUp() { lastBackup=System.currentTimeMillis(); DailyBackup.run(this); }

    // For the PC's page

    @Override public JSONObject day() throws JSONException { outside.refresh(); return home.day(battery,charging); }
    @Override public Bitmap moon() { return outside.moon.snapshot(Instant.now()).image; }
    @Override public boolean free(String note) { return notes.free(note); }
    @Override public void noteChanged(String note) { notes.changed(note); }
    @Override public void planChanged() { tasks.reload(); schedule.reload(); home.refresh(); home.focus.update(); Widgets.update(this); }

    /** Carries out a spoken command. Whatever carries words opens for a look before it counts. */
    private void perform(VoiceCommand command) {
        switch(command.act) {
            case HOME: show(HOME); break;
            case PROJECTS: show(PROJECTS); projects.show(Directory.Kind.PROJECT); break;
            case CLIENTS: show(PROJECTS); projects.show(Directory.Kind.CLIENT); break;
            case CONTRACTORS: show(PROJECTS); projects.show(Directory.Kind.CONTRACTOR); break;
            case TASKS: show(TASKS); break;
            case SCHEDULE: show(SCHEDULE); break;
            case TOOLS: show(TOOLS); break;
            case SUN: show(SUN); break;
            case CALCULATOR: show(CALCULATOR); break;
            case BYELAWS: bylo.tool(); show(BYELAWS); break;
            case NOTES: show(NOTES); notes.closeNote(); break;
            case SITE: site.project(""); show(SITE); break;
            case SETTINGS: SettingsPage.show(this); break;
            case NOTE: show(NOTES); if(command.text.isEmpty()) voice.dictate(said->notes.begin(NoteStore.Kind.BLANK,said+".")); else notes.begin(NoteStore.Kind.BLANK,command.text+"."); break;
            case MEASURE: show(NOTES); notes.begin(NoteStore.Kind.MEASURE,""); break;
            case SELECTION: show(NOTES); notes.begin(NoteStore.Kind.SELECTION,""); break;
            case TASK: case FOLLOW_UP: case VISIT:
                show(command.act==VoiceCommand.Act.VISIT?SCHEDULE:TASKS); if(!command.text.isEmpty()) { plan(command.act,command.text); break; }
                voice.sentence(command.act==VoiceCommand.Act.TASK?"New task":command.act==VoiceCommand.Act.FOLLOW_UP?"New follow-up":"New site visit or meeting",said->plan(command.act,VoiceCommand.sentence(said))); break;
            case FOCUS_START: case FOCUS_PAUSE:
                show(HOME); boolean start=command.act==VoiceCommand.Act.FOCUS_START; PomodoroTimer.State timer=PomodoroTimer.state(this); if(timer.running!=start) PomodoroTimer.toggle(this); String kind=timer.focus?"Focus":"Break";
                toast(timer.running==start?(start?kind+" is already running":"The timer is not running"):start && timer.remaining==0?"Set the length on the ring first":kind+(start?" started":" paused")); home.focus.update(); break;
            case CANCEL: break;
            default: toast("That is not in ARTO");
        }
    }
    private void plan(VoiceCommand.Act act,String words) { if(act==VoiceCommand.Act.VISIT) schedule.begin(words); else tasks.begin(act==VoiceCommand.Act.FOLLOW_UP,words); }
    private void toast(String words) { Md.toast(findViewById(android.R.id.content),words); }

    // Backup

    /** The phone's own file picker, opened where ARLU's and ARTO's backups are. */
    private final ActivityResultLauncher<String[]> backupPicker=registerForActivityResult(new ActivityResultContracts.OpenDocument() {
        @Override public Intent createIntent(Context context,String[] types) { return super.createIntent(context,types).putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:Download/"+App.NAME)); }
    },uri->{ if(uri!=null) askRestore(uri); });
    private final ActivityResultLauncher<String[]> ratePicker=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{ if(uri!=null) site.receive(uri); });
    private java.util.function.Consumer<Uri> picture=picked->{ };
    private final ActivityResultLauncher<String[]> logoPicker=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{ if(uri!=null) picture.accept(uri); });
    /** Where in Google Drive the daily backup goes. The grant has to outlast this run of the app. */
    private final ActivityResultLauncher<String> drivePicker=registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json") {
        @Override public Intent createIntent(Context context,String name) { return super.createIntent(context,name).addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION); }
    },uri->{ if(uri!=null) connectDrive(uri); });
    private void pick(ActivityResultLauncher<String[]> picker) { try { picker.launch(new String[]{"*/*"}); } catch(ActivityNotFoundException missing) { toast("This phone has no file picker"); } }

    private void askDrive() {
        if(!DailyBackup.hasDrive(this)) { say("Google Drive is not on this phone","Install the Google Drive app and sign in to it, then connect it here. Until then the daily backup stays in Downloads/ARTO on this phone."); return; }
        Popup.show(this,"Connect Google Drive",Popup.text(this,"On the next screen, open the menu at the top left and choose Drive. Go to the folder you want and tap Save.\n\nARTO makes one file there and keeps it up to date. It cannot see anything else in your Drive.",Type.TITLE,Md.ON_SURFACE),600,Popup.close("Cancel"),Popup.run("Choose a place",Popup.FILLED,()->{ try { drivePicker.launch(DailyBackup.FILE); } catch(ActivityNotFoundException missing) { toast("This phone has no file picker"); } }));
    }
    private void say(String title,String words) { Popup.show(this,title,Popup.text(this,words,Type.TITLE,Md.ON_SURFACE),600,Popup.close("Close")); }
    /** The file made for the backups. One made elsewhere, such as on the phone itself, is taken away again. */
    private void connectDrive(Uri file) {
        if(DailyBackup.DRIVE.equals(file.getAuthority())) { DailyBackup.connect(this,file); toast("Google Drive connected"); return; }
        new Thread(()->{ try { DocumentsContract.deleteDocument(getContentResolver(),file); } catch(FileNotFoundException | RuntimeException error) { Log.w(App.NAME,"Could not remove the empty file",error); } },"arto-drive").start();
        say("That place is not in Google Drive","Connect again, and choose Drive from the menu at the top left before you tap Save.");
    }

    /** One line of the backup popup: a name over how it is doing, and what changes it. */
    private TextView backupLine(LinearLayout body,String name,View control) {
        LinearLayout line=new LinearLayout(this),words=new LinearLayout(this); words.setOrientation(LinearLayout.VERTICAL); line.setGravity(Gravity.CENTER_VERTICAL); line.setMinimumHeight(dp(40)); words.addView(Popup.text(this,name,Type.TITLE,Md.ON_SURFACE)); TextView about=Popup.text(this,"",Type.CAPTION,Md.ON_SURFACE_VARIANT); words.addView(about);
        LinearLayout.LayoutParams room=new LinearLayout.LayoutParams(0,-2,1); room.setMargins(0,0,dp(8),0); line.addView(words,room); line.addView(control,new LinearLayout.LayoutParams(-2,dp(Md.TOUCH))); body.addView(line,new LinearLayout.LayoutParams(-1,-2)); return about;
    }
    /** The photos of site visits and snags, which the backup itself is too small for. */
    private void exportPhotos() {
        if(Build.VERSION.SDK_INT<29) { toast("Export needs Android 10"); return; } toast("Saving the photos");
        Photos.later(()->{ Uri[] made={null}; try { made[0]=PhotoPack.export(this); } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not export the photos",error); } Photos.back(()->{ if(isFinishing() || isDestroyed()) return; if(made[0]!=null) PcLink.offer(this,"Photos saved",made[0],"application/zip"); else toast("Could not save the photos"); }); });
    }
    private void restorePhotos(Uri uri) {
        String lock; try(java.io.InputStream in=getContentResolver().openInputStream(uri)) { lock=PhotoPack.lock(in); } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not open the photos",error); toast("The file could not be opened"); return; }
        java.util.function.Consumer<String> go=key->Popup.confirm(this,"Bring back these photos?","They are added to those here. They show in the site visits and snags they belong to, so restore the backup as well.","Cancel","Restore",()->Photos.later(()->{
            int count=0; try(java.io.InputStream in=getContentResolver().openInputStream(uri)) { count=PhotoPack.read(in,key,(name,jpeg)->Photos.put(this,name,jpeg)); } catch(IOException | java.security.GeneralSecurityException | RuntimeException error) { Log.w(App.NAME,"Could not read the photos",error); count=-1; }
            int all=count; Photos.back(()->toast(all<0?"The photos could not all be read":all==1?"1 photo is here":all+" photos are here"));
        }));
        if(lock.isEmpty()) go.accept(""); else BackupPassword.unlock(this,lock,go);
    }
    void showBackup() {
        LinearLayout body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); Dialog[] shown={null}; MaterialSwitch daily=new MaterialSwitch(this); Md.style(daily); daily.setChecked(DailyBackup.on(this)); daily.setContentDescription("Daily backup"); daily.setOnCheckedChangeListener((button,on)->DailyBackup.turn(this,on));
        TextView phone=backupLine(body,"Daily backup",daily); MaterialButton connect=Popup.button(this,"Disconnect",Popup.PLAIN,()->{}); TextView drive=backupLine(body,"Google Drive",connect);
        Runnable news=()->{
            TextView[] lines={phone,drive}; for(int i=0;i<2;i++) { String about=DailyBackup.about(this,i==1); lines[i].setText(about); lines[i].setVisibility(about.isEmpty()?View.GONE:View.VISIBLE); lines[i].setTextColor(DailyBackup.wrong(this,i==1)?Md.ERROR:Md.ON_SURFACE_VARIANT); }
            boolean on=DailyBackup.connected(this); connect.setText(on?"Disconnect":"Connect"); connect.setTextColor(on?Md.ERROR:Md.PRIMARY); connect.setOnClickListener(v->{ if(on) DailyBackup.disconnect(this); else { shown[0].dismiss(); askDrive(); } });
        };
        news.run(); DailyBackup.watcher=news; body.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() { @Override public void onViewAttachedToWindow(View view) { } @Override public void onViewDetachedFromWindow(View view) { if(DailyBackup.watcher==news) DailyBackup.watcher=null; } });
        BackupPassword.line(this,(name,control)->backupLine(body,name,control),()->DailyBackup.again(this));
        int photos=Photos.all(this).length; MaterialButton pack=Popup.button(this,"Export",Popup.PLAIN,()->{ shown[0].dismiss(); exportPhotos(); }); pack.setTextColor(Md.PRIMARY); if(photos>0) backupLine(body,"Photos",pack).setText((photos==1?"1 photo":photos+" photos")+", not in the backups. Export them now and then");
        TextView text=Popup.text(this,"A backup holds your projects, clients, contractors, consultants, minutes, site visits, snags, drawings lists, queries, orders, fees and other project records, notes, site measurements, tasks, schedule, profile, calculator tape and settings. Daily ones are in Downloads/ARTO, one for each day with changes, the last 30 of them. Restore replaces what is here with a file you pick. One from ARLU works too.",Type.BODY,Md.ON_SURFACE_VARIANT); text.setPadding(0,dp(8),0,0); body.addView(text);
        shown[0]=Popup.show(this,"Backup",body,640,Popup.close("Close"),Popup.run("Restore",Popup.TONAL,()->pick(backupPicker)),Popup.run("Export",Popup.FILLED,this::exportBackup));
    }
    private void exportBackup() {
        if(Build.VERSION.SDK_INT<29) { toast("Export needs Android 10"); return; }
        try { PcLink.offer(this,"Backup saved",Backup.export(this,App.NAME+" backup"),"application/json"); } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not export",error); toast("Could not save the backup"); }
    }
    private void askRestore(Uri uri) {
        try(java.io.InputStream in=getContentResolver().openInputStream(uri)) { byte[] head=new byte[4]; if(in!=null && in.read(head)==4 && PhotoPack.is(head)) { restorePhotos(uri); return; } } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not open the file",error); }
        String file; try { file=Backup.file(this,uri); } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not open the backup",error); toast("The file could not be opened"); return; }
        BackupPassword.unlock(this,file,this::offerRestore);
    }
    private void offerRestore(String text) {
        Backup.Contents contents; try { contents=Backup.read(text); } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not read the backup",error); toast("That file is not a backup of ARTO or ARLU"); return; }
        String saved=DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a",Locale.ENGLISH).format(Instant.ofEpochMilli(contents.saved).atZone(PersonalData.HOSPET));
        Popup.confirm(this,"Restore this backup?","Saved "+saved+". It replaces the projects and all that is kept in them, notes, site measurements, tasks, schedule and settings in ARTO. A copy of what is here now goes to Downloads/ARTO first.","Cancel","Restore",()->restore(contents));
    }
    private void restore(Backup.Contents contents) {
        if(Build.VERSION.SDK_INT>=29) try { Backup.export(this,App.NAME+" before restore"); } catch(IOException | RuntimeException error) { Log.w(App.NAME,"Could not keep a copy",error); toast("Nothing restored: could not save a copy first"); return; }
        // ARLU's backup has no city: the one chosen here stays.
        SharedPreferences settings=DashboardSettings.store(this); City city=City.chosen(this); boolean shown=Almanac.on(this),fullMoon=Almanac.fullMoon(this);
        if(!Backup.restore(this,contents)) { toast("Some of the backup could not be written"); return; }
        if(!settings.contains("city")) { city.choose(this); settings.edit().putBoolean(Almanac.ON,shown).putBoolean(Almanac.FULL_MOON,fullMoon).apply(); }
        // Every screen reads its data again.
        recreate();
    }

    void showAbout() {
        Maker.about(this,App.NAME,Brand.logo(this,56),App.MOTTO,App.HOME,"Weather, air and places: Open-Meteo.com and GeoNames (CC BY 4.0). Moon: NASA’s Scientific Visualization Studio. Notes, plans, measurements and the calculator’s tape are encrypted on this phone.");
    }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

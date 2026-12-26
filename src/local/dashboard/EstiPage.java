package local.dashboard;

import android.app.Dialog;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Joins ARTO to the office's ARTO: signing in once, choosing which projects belong together, and syncing by hand. */
final class EstiPage {
    private final ArtoActivity activity; private final Runnable changed; private LinearLayout body; private Dialog page;
    private EstiPage(ArtoActivity activity,Runnable changed) { this.activity=activity; this.changed=changed; }

    static void show(ArtoActivity activity,Runnable changed) { EstiPage made=new EstiPage(activity,changed); if(Esti.on(activity)) made.joined(); else made.signIn(); }

    // Signing in

    private void signIn() {
        android.content.SharedPreferences had=Esti.store(activity); LinearLayout form=column(); String host=had.getString("host",""); int port=had.getInt("port",EstiLink.PORT);
        TextView about=Popup.text(activity,"In ARTO on the office PC, open Administration, then Network sharing, and start it. It shows the address to enter here. Sign in as you do in ARTO on the desktop.",Type.BODY,Md.ON_SURFACE_VARIANT); about.setPadding(0,0,0,dp(8)); form.addView(about);
        EditText address=field(form,"Address, such as 192.168.1.10",host.isEmpty()?"":port==EstiLink.PORT?host:host+":"+port,200),user=field(form,"User name",had.getString("user",""),80),password=field(form,"Password","",200);
        password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD); Md.face(password,400); password.setShowSoftInputOnFocus(false);
        EditText[] typing={host.isEmpty()?address:password}; Dialog[] shown={null}; boolean[] busy={false};
        Runnable go=()->{
            if(busy[0]) return; String where=address.getText().toString().trim().replaceFirst("(?i)^https?://","").replaceFirst("/.*$",""),name=user.getText().toString().trim(),secret=password.getText().toString(); int at=where.lastIndexOf(':'),gate=EstiLink.PORT;
            if(at>0) { try { gate=Integer.parseInt(where.substring(at+1)); } catch(NumberFormatException no) { gate=0; } where=where.substring(0,at); }
            if(where.isEmpty() || !where.matches("[A-Za-z0-9._\\-]+") || gate<1 || gate>65535) { Popup.wrong(activity,address,"Enter the address ARTO shows under Network sharing"); return; } if(name.isEmpty()) { Popup.wrong(activity,user,"Enter your user name"); return; } if(secret.isEmpty()) { Popup.wrong(activity,password,"Enter your password"); return; }
            busy[0]=true; String to=where; int door=gate; away(()->EstiLink.fingerprint(to,door),(print,wrong)->{
                busy[0]=false; if(!shown[0].isShowing()) return; if(!wrong.isEmpty()) { Popup.wrong(activity,address,wrong); return; }
                compare(print,()->{ busy[0]=true; away(()->{ EstiLink link=new EstiLink(to,door,print); link.signIn(name,secret); link.send("site-projects",null); return ""; },(ok,no)->{ busy[0]=false; if(!no.isEmpty()) { if(shown[0].isShowing()) Popup.wrong(activity,password,no); return; } Esti.join(activity,to,door,name,secret,print); shown[0].dismiss(); changed.run(); joined(); sync(); }); });
            });
        };
        TextKeyboard keys=new TextKeyboard(activity,()->typing[0],"Next",()->{ EditText after=typing[0]==address?user:typing[0]==user?password:null; if(after==null) go.run(); else after.requestFocus(); }).exact(); for(EditText one:new EditText[]{address,user,password}) { View.OnFocusChangeListener frame=one.getOnFocusChangeListener(); one.setOnFocusChangeListener((view,on)->{ frame.onFocusChange(view,on); if(on) typing[0]=one; }); }
        form.addView(new View(activity),new LinearLayout.LayoutParams(-1,0,1)); form.addView(keys,new LinearLayout.LayoutParams(-1,dp(TextKeyboard.HEIGHT))); shown[0]=Popup.page(activity,"Connect to the office",form,Popup.close("Back")); typing[0].requestFocus();
    }
    /** Once, by eye: from then on only this server is spoken to. */
    private void compare(String print,Runnable same) {
        LinearLayout words=column(); words.addView(Popup.text(activity,"Compare this with the fingerprint in ARTO on the office PC, under Network sharing. It has to be the same in every group.",Type.TITLE,Md.ON_SURFACE));
        String[] groups=print.split(" "); StringBuilder all=new StringBuilder(); for(int i=0;i<groups.length;i++) all.append(i==0?"":i%4==0?"\n":"  ").append(groups[i]); TextView code=Popup.text(activity,all.toString(),Type.HEADLINE,Md.ON_SURFACE); code.setTypeface(Md.font(400)); code.setPadding(0,dp(16),0,dp(8)); words.addView(code);
        Popup.page(activity,"Is this your office?",words,Popup.close("Cancel"),Popup.run("It is the same",Popup.FILLED,same));
    }

    // Once joined

    private void joined() { body=column(); ScrollView scroll=new ScrollView(activity); scroll.setVerticalScrollBarEnabled(false); scroll.addView(body); fill(); page=Popup.page(activity,"ARTO at the office",scroll,Popup.close("Back"),Popup.run("Disconnect",Popup.DANGER,()->Popup.confirm(activity,"Disconnect from the office?","Nothing is deleted here or at the office. Changes are no longer exchanged until you connect again.","Stay","Disconnect",()->{ Esti.leave(activity); changed.run(); }))); }
    private void sync() { Esti.now(activity,activity::synced,(wrong,count)->{ if(page!=null && page.isShowing()) fill(); if(!wrong.isEmpty()) Md.toast(body,wrong); changed.run(); }); }
    private void fill() {
        body.removeAllViews(); android.content.SharedPreferences data=Esti.store(activity); body.addView(Popup.section(activity,"Office")); rule();
        line(data.getString("host",""),"Signed in as "+data.getString("user",""),"",null); line("Sync now",Esti.about(activity),"",this::sync);
        body.addView(Popup.section(activity,"Projects at the office")); rule(); Directory directory=new Directory(activity); List<JSONObject> projects=Esti.projects(activity);
        for(JSONObject one:projects) { Directory.Entry here=joinedTo(directory,Esti.text(one,"Id")); line(Esti.name(one),Esti.text(one,"Location"),here==null?"Add":here.name(),()->choose(directory,one,here)); }
        if(projects.isEmpty()) body.addView(Popup.empty(activity,"ic_project","No projects yet","Those shared by ARTO on the office PC appear here after a sync."));
        TextView note=Popup.text(activity,"Tasks, drawings, snags, visits, the daily log and running bills of a joined project go to the office, and its answers, agreements and bills come here. Fees, contacts and photos stay on this phone.",Type.CAPTION,Md.ON_SURFACE_VARIANT); note.setPadding(0,dp(12),0,dp(12)); body.addView(note);
    }
    private static Directory.Entry joinedTo(Directory directory,String id) { for(Directory.Entry one:directory.all(Directory.Kind.PROJECT)) if(one.get(Esti.FACT).equals(id)) return one; return null; }

    /** Which project here is the same as this one there. */
    private void choose(Directory directory,JSONObject there,Directory.Entry now) {
        List<String> names=new ArrayList<>(); List<Runnable> acts=new ArrayList<>(); String id=Esti.text(there,"Id"); Consumer<Directory.Entry> take=one->{ if(now!=null) { now.facts.remove(Esti.FACT); directory.save(now); } if(one!=null) { one.facts.put(Esti.FACT,id); directory.save(one); } Esti.joined(activity); activity.synced(); fill(); sync(); };
        if(now!=null) { names.add("Not joined"); acts.add(()->take.accept(null)); } else { names.add("New project in ARTO"); acts.add(()->{ Directory.Entry made=directory.begin(Directory.Kind.PROJECT,Esti.text(there,"Name")); if(!Esti.text(there,"Location").isEmpty()) made.facts.put("site",Esti.text(there,"Location")); take.accept(made); }); }
        for(Directory.Entry one:directory.all(Directory.Kind.PROJECT)) if(one.get(Esti.FACT).isEmpty()) { names.add(one.name()); acts.add(()->take.accept(one)); }
        RecordView.choose(activity,Esti.text(there,"Name")+" in ARTO",names.toArray(new String[0]),"",at->acts.get(at).run());
    }

    // Parts

    private interface Work { String get() throws IOException; }
    private void away(Work work,java.util.function.BiConsumer<String,String> then) {
        new Thread(()->{ String got="",wrong=""; try { got=work.get(); } catch(EstiLink.Refused no) { wrong=no.getMessage(); } catch(IOException | RuntimeException error) { android.util.Log.w(App.NAME,"Could not reach Esti",error); wrong="That address answers, but not as ARTO does"; } String all=got,no=wrong; Photos.back(()->{ if(!activity.isDestroyed()) then.accept(all,no); }); },"arto-esti").start();
    }
    private EditText field(LinearLayout into,String name,String value,int most) { EditText made=TextKeyboard.field(activity,value,name); made.setContentDescription(name); made.setFilters(new InputFilter[]{new InputFilter.LengthFilter(most)}); LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,dp(44)); size.setMargins(0,0,0,dp(4)); into.addView(made,size); return made; }
    private void line(String name,String about,String right,Runnable click) { RecordView.line(activity,body,name,about,right,click); }
    private void rule() { View rule=new View(activity); rule.setBackgroundColor(Md.OUTLINE_VARIANT); body.addView(rule,new LinearLayout.LayoutParams(-1,dp(1))); }
    private LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}

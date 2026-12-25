package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.checkbox.MaterialCheckBox;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** What is to be done, and what is to be followed up. */
final class TasksView extends ScrollView {
    private final Activity activity; private final PersonalData data; private final LinearLayout body;

    TasksView(Activity activity) {
        super(activity); this.activity=activity; data=new PersonalData(activity); setVerticalScrollBarEnabled(false); setClipToPadding(false); setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),dp(Md.below));
        body=column(activity); addView(body); reload();
    }

    void reload() {
        body.removeAllViews();
        section("Tasks","carbon_checkmark",data.tasks(),"No tasks yet",()->task(null),this::task);
        View gap=new View(activity); body.addView(gap,new LinearLayout.LayoutParams(-1,dp(Md.GROUP)));
        section("Follow-up","ic_followup",data.followUps(),"No follow-ups",()->followUp(null),this::followUp);
    }
    /** Tick to finish one; tap its words to change or delete it. */
    private void section(String name,String icon,List<PersonalData.Entry> items,String empty,Runnable add,Consumer<PersonalData.Entry> edit) {
        LinearLayout head=new LinearLayout(activity); head.setGravity(Gravity.CENTER_VERTICAL); TextView title=Popup.text(activity,name,Type.TITLE,Md.ON_SURFACE); Md.face(title,600); Md.heading(title);
        title.setCompoundDrawablesRelative(Popup.drawable(activity,icon,Md.ICON,Md.PRIMARY),null,null,null); title.setCompoundDrawablePadding(dp(8)); head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams end=new LinearLayout.LayoutParams(dp(Md.TOUCH),dp(Md.TOUCH)); end.setMargins(0,0,-dp(Md.EDGE),0); head.addView(Popup.icon(activity,"ic_add","Add to "+name,add),end); body.addView(head,new LinearLayout.LayoutParams(-1,dp(Md.TOUCH))); body.addView(rule(),new LinearLayout.LayoutParams(-1,dp(1)));
        if(items.isEmpty()) { TextView none=Popup.text(activity,empty,Type.BODY,Md.ON_SURFACE_VARIANT); none.setPadding(0,dp(12),0,dp(12)); body.addView(none); }
        for(PersonalData.Entry item:items) {
            boolean done=data.done(item.id); LinearLayout line=new LinearLayout(activity); line.setGravity(Gravity.CENTER_VERTICAL);
            CheckBox box=new MaterialCheckBox(activity); box.setChecked(done); box.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{Md.PRIMARY,Md.OUTLINE})); box.setPadding(0,0,0,0); box.setContentDescription("Complete "+item.text);
            box.setOnCheckedChangeListener((button,on)->{ data.done(item.id,on); post(this::reload); }); LinearLayout.LayoutParams first=new LinearLayout.LayoutParams(dp(40),dp(Md.TOUCH)); first.setMargins(-dp(8),0,dp(4),0); line.addView(box,first);
            TextView words=Popup.text(activity,item.text,Type.BODY,done?Md.OUTLINE:Md.ON_SURFACE); Md.face(words,500); words.setMaxLines(2); words.setEllipsize(TextUtils.TruncateAt.END); words.setGravity(Gravity.CENTER_VERTICAL); words.setMinHeight(dp(Md.TOUCH)); words.setOnClickListener(v->edit.accept(item));
            line.addView(words,new LinearLayout.LayoutParams(0,-2,1)); body.addView(line); body.addView(rule(),new LinearLayout.LayoutParams(-1,dp(1)));
        }
    }

    private void task(PersonalData.Entry one) { edit("task",one,one==null?"":one.text,words->data.task(one==null?null:one.id,words),one==null?null:()->data.removeTask(one.id)); }
    private void followUp(PersonalData.Entry one) { edit("follow-up",one,one==null?"":one.text,words->data.followUp(one==null?null:one.id,words),one==null?null:()->data.removeFollowUp(one.id)); }
    /** Opens the page for a new one with these words already in it; nothing is stored until Save. */
    void begin(boolean followUp,String words) { edit(followUp?"follow-up":"task",null,words,typed->{ if(followUp) data.followUp(null,typed); else data.task(null,typed); },null); }
    private void edit(String kind,PersonalData.Entry one,String words,Consumer<String> store,Runnable delete) {
        entry(activity,(one==null?"New ":"Edit ")+kind,words,"Describe the "+kind,"Enter the "+kind,null,typed->{ store.accept(typed); return true; },delete,this::reload);
    }

    /** A page for typing some words over the app's own keyboard. `extra` stands between the field and the keys; `delete` may be null. */
    static void entry(Activity activity,String title,String value,String hint,String missing,View extra,Predicate<String> save,Runnable delete,Runnable after) {
        float density=activity.getResources().getDisplayMetrics().density; LinearLayout body=column(activity); EditText field=TextKeyboard.field(activity,value,hint); body.addView(field,new LinearLayout.LayoutParams(-1,Math.round(44*density)));
        if(extra!=null) { LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,Math.round(Md.TOUCH*density)); size.setMargins(0,Math.round(8*density),0,0); body.addView(extra,size); }
        Dialog[] page={null}; Runnable commit=()->{ String typed=field.getText().toString().trim(); if(typed.isEmpty()) { field.setError(missing); return; } if(save.test(typed)) { page[0].dismiss(); after.run(); } };
        // The keys keep their own height at the foot of the page.
        body.addView(new View(activity),new LinearLayout.LayoutParams(-1,0,1)); TextKeyboard keyboard=new TextKeyboard(activity,()->field,"Save",commit); body.addView(keyboard,new LinearLayout.LayoutParams(-1,Math.round(TextKeyboard.HEIGHT*density)));
        List<Popup.Action> actions=new java.util.ArrayList<>(); actions.add(Popup.close("Close")); if(delete!=null) actions.add(Popup.run("Delete",Popup.DANGER,()->{ delete.run(); after.run(); })); actions.add(new Popup.Action("Save",Popup.FILLED,()->{ commit.run(); return false; }));
        page[0]=Popup.page(activity,title,body,actions.toArray(new Popup.Action[0])); field.requestFocus(); keyboard.follow();
    }

    private View rule() { View view=new View(activity); view.setBackgroundColor(Md.OUTLINE_VARIANT); return view; }
    private static LinearLayout column(Activity activity) { LinearLayout view=new LinearLayout(activity); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

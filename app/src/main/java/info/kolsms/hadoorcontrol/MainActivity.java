package info.kolsms.hadoorcontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.WindowInsets;
import android.widget.*;
import org.json.*;
import java.util.List;

/** Alpha 1 is deliberately offline: no network permission or command transport. */
public final class MainActivity extends Activity {
    private static final int BG=0xff101d24, CARD=0xff1a2c34, FG=0xffeff8f5, MUTED=0xffaec2c5, GREEN=0xff70e3bd;
    private DoorList doors = new DoorList();
    private LinearLayout content;
    private ScrollView scroll;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        restore();
        scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            content.setPadding(dp(20)+in.left,dp(22)+in.top,dp(20)+in.right,dp(22)+in.bottom);
            return i;
        });
        render();
    }
    private void restore(){
        String saved=getPreferences(MODE_PRIVATE).getString("demo_profiles",null);
        if(saved==null){
            doors.add(DoorProfile.create(getString(R.string.front_door),DoorProfile.Type.BUTTON,true,false));
            doors.add(DoorProfile.create(getString(R.string.apartment_door),DoorProfile.Type.LOCK,true,false));
            doors.add(DoorProfile.create(getString(R.string.garage),DoorProfile.Type.COVER,true,false));
            return;
        }
        try {
            DoorList loaded=new DoorList();JSONArray a=new JSONArray(saved);
            for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);
                loaded.add(new DoorProfile(o.getString("id"),o.getString("name"),DoorProfile.Type.valueOf(o.getString("type")),o.getBoolean("confirm"),o.getBoolean("biometric")));
            }
            doors=loaded;
        }catch(JSONException|IllegalArgumentException ex){doors=new DoorList();}
    }
    private void persist(){
        JSONArray a=new JSONArray();
        try{
            for(DoorProfile p:doors.all()){
                a.put(new JSONObject().put("id",p.id).put("name",p.name).put("type",p.type.name()).put("confirm",p.confirmation).put("biometric",p.biometric));
            }
            getPreferences(MODE_PRIVATE).edit().putString("demo_profiles",a.toString()).apply();
        }catch(JSONException impossible){throw new IllegalStateException(impossible);}
    }
    private GradientDrawable shape(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    private TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void gap(LinearLayout l,int n){l.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,dp(n)));}
    private Button btn(String label, boolean primary){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(primary?0xff12382e:FG);
        b.setBackground(shape(primary?GREEN:0xff30464c,12));b.setMinHeight(dp(48));return b;
    }
    private int label(DoorProfile.Type type){
        switch(type){
            case BUTTON:return R.string.button_type;case LOCK:return R.string.lock_type;
            case SWITCH:return R.string.switch_type;case SCRIPT:return R.string.script_type;
            default:return R.string.cover_type;
        }
    }
    private void render(){
        content.removeAllViews();
        content.addView(text(getString(R.string.app_name),30,FG,true));
        gap(content,8);content.addView(text(getString(R.string.demo),14,GREEN,false));
        gap(content,22);content.addView(text(getString(R.string.my_doors),22,FG,true));gap(content,12);
        List<DoorProfile> list=doors.all();
        if(list.isEmpty())content.addView(text(getString(R.string.empty),16,MUTED,false));
        for(int i=0;i<list.size();i++){
            DoorProfile p=list.get(i);LinearLayout card=column();card.setPadding(dp(16),dp(16),dp(16),dp(16));card.setBackground(shape(CARD,20));
            LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
            ImageView image=new ImageView(this);image.setImageResource(p.type==DoorProfile.Type.LOCK?R.drawable.apartment:R.drawable.door);
            image.setBackground(shape(0xff14392f,14));head.addView(image,new LinearLayout.LayoutParams(dp(54),dp(54)));
            LinearLayout titles=column();LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(0,-2,1);tl.leftMargin=dp(12);
            titles.addView(text(p.name,21,FG,true));titles.addView(text(getString(label(p.type)),14,MUTED,false));head.addView(titles,tl);card.addView(head);
            gap(card,10);card.addView(text(getString(R.string.status_demo),12,MUTED,false));
            String state=p.type==DoorProfile.Type.LOCK?getString(R.string.closed)+" · "+getString(R.string.locked):p.type==DoorProfile.Type.COVER?getString(R.string.closed):getString(R.string.available);
            card.addView(text(state,15,GREEN,true));gap(card,12);
            Button open=btn(getString(R.string.open),true);open.setOnClickListener(v->simulate(p));card.addView(open);
            gap(card,8);
            LinearLayout tools=new LinearLayout(this);
            Button edit=btn(getString(R.string.edit),false);edit.setOnClickListener(v->editor(p));tools.addView(edit,new LinearLayout.LayoutParams(0,-2,1));
            Button up=btn("↑",false);up.setContentDescription(getString(R.string.move_up));up.setEnabled(i>0);up.setOnClickListener(v->{doors.move(p.id,-1);persist();render();});
            Button down=btn("↓",false);down.setContentDescription(getString(R.string.move_down));down.setEnabled(i+1<list.size());down.setOnClickListener(v->{doors.move(p.id,1);persist();render();});
            for(Button b:new Button[]{up,down}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(48),-2);lp.leftMargin=dp(6);tools.addView(b,lp);}
            card.addView(tools);content.addView(card);gap(content,12);
        }
        Button add=btn("+ "+getString(R.string.add),true);add.setOnClickListener(v->editor(null));content.addView(add);
        gap(content,18);content.addView(text(getString(R.string.version),12,MUTED,false));
    }
    private void simulate(DoorProfile p){
        if(p.confirmation)new AlertDialog.Builder(this).setTitle(getString(R.string.opening_question,p.name))
            .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.open,(d,w)->done()).show();
        else done();
    }
    private void done(){Toast.makeText(this,R.string.done,Toast.LENGTH_LONG).show();}
    private void editor(DoorProfile existing){
        LinearLayout form=column();form.setPadding(dp(22),dp(12),dp(22),dp(12));
        form.addView(text(getString(R.string.name),14,FG,true));EditText name=new EditText(this);name.setSingleLine(true);if(existing!=null)name.setText(existing.name);form.addView(name);
        form.addView(text(getString(R.string.type),14,FG,true));Spinner types=new Spinner(this);
        DoorProfile.Type[] values=DoorProfile.Type.values();String[] labels=new String[values.length];for(int i=0;i<values.length;i++)labels[i]=getString(label(values[i]));
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels);types.setAdapter(a);
        if(existing!=null)types.setSelection(existing.type.ordinal());form.addView(types);
        CheckBox confirm=new CheckBox(this);confirm.setText(R.string.confirm);confirm.setChecked(existing==null||existing.confirmation);form.addView(confirm);
        CheckBox bio=new CheckBox(this);bio.setText(R.string.bio);bio.setChecked(existing!=null&&existing.biometric);bio.setEnabled(false);form.addView(bio);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(existing==null?R.string.add:R.string.edit).setView(form).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save,null);
        if(existing!=null)b.setNeutralButton(R.string.remove,(d,w)->new AlertDialog.Builder(this).setMessage(R.string.delete_question).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.remove,(dd,ww)->{doors.remove(existing.id);persist();render();}).show());
        AlertDialog dialog=b.create();dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                String n=name.getText().toString();DoorProfile.Type t=values[types.getSelectedItemPosition()];
                if(existing==null)doors.add(DoorProfile.create(n,t,confirm.isChecked(),false));else doors.update(existing.edit(n,t,confirm.isChecked(),false));
                persist();render();dialog.dismiss();
            }catch(IllegalArgumentException e){name.setError(getString(R.string.invalid));}
        });
    }
}

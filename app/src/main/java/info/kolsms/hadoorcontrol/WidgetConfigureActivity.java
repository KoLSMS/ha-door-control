package info.kolsms.hadoorcontrol;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.*;
import java.util.*;

/** User must explicitly choose a saved access before a widget displays its label and status. */
public final class WidgetConfigureActivity extends Activity {
    private int widgetId=AppWidgetManager.INVALID_APPWIDGET_ID;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        widgetId=getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
        Intent result=new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId);
        setResult(RESULT_CANCELED,result);
        android.appwidget.AppWidgetProviderInfo info=AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId);
        if(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID||info==null||!new ComponentName(this,DoorWidgetProvider.class).equals(info.provider)){finish();return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        android.app.KeyguardManager keyguard=getSystemService(android.app.KeyguardManager.class);
        if(keyguard==null||keyguard.isDeviceLocked()){Toast.makeText(this,R.string.unlock_phone,Toast.LENGTH_LONG).show();finish();return;}
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff101d24);
        int pad=dp(20);root.setPadding(pad,pad,pad,pad);
        root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets in=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());root.setPadding(pad+in.left,pad+in.top,pad+in.right,pad+in.bottom);return i;});
        TextView title=new TextView(this);title.setText(R.string.widget_choose);title.setTextSize(25);title.setTextColor(0xffeff8f5);title.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);root.addView(title);
        TextView help=new TextView(this);help.setText(R.string.widget_privacy);help.setTextSize(14);help.setTextColor(0xffaec2c5);help.setPadding(0,dp(12),0,dp(12));root.addView(help);
        List<DoorProfile> doors=new ArrayList<>();List<String> labels=new ArrayList<>();
        try{
            if(SecureStore.exists(this)){
                ServerProfiles session=SecureStore.load(this);
                for(ServerProfiles server:session.all())for(DoorProfile p:server.doors.all()){
                    if(AccessTarget.resolve(session,p.id)==null)continue;
                    doors.add(p);labels.add(p.name+(session.others.isEmpty()?"":"\n"+server.displayName()));
                }
            }
        }catch(Exception ignored){}
        if(doors.isEmpty()){
            TextView empty=new TextView(this);empty.setText(R.string.widget_no_access);empty.setTextSize(16);empty.setTextColor(0xffeff8f5);root.addView(empty);
        }else{
            ListView list=new ListView(this);list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
            list.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_single_choice,labels));
            root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
            String selected=DoorWidgetProvider.binding(this,widgetId);
            for(int i=0;i<doors.size();i++)if(doors.get(i).id.equals(selected))list.setItemChecked(i,true);
            Button save=new Button(this);save.setAllCaps(false);save.setText(R.string.save);root.addView(save);save.setOnClickListener(v->{
                int pos=list.getCheckedItemPosition();if(pos<0||pos>=doors.size()){Toast.makeText(this,R.string.widget_choose,Toast.LENGTH_SHORT).show();return;}
                try{if(DoorWidgetProvider.bind(this,widgetId,doors.get(pos))){setResult(RESULT_OK,result);finish();return;}}catch(RuntimeException ignored){}
                Toast.makeText(this,R.string.storage_error,Toast.LENGTH_LONG).show();
            });
        }
        Button cancel=new Button(this);cancel.setText(R.string.cancel);cancel.setAllCaps(false);cancel.setOnClickListener(v->finish());root.addView(cancel);setContentView(root);
    }
    private int dp(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
}

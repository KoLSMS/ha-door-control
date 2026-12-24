package info.kolsms.hadoorcontrol;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import java.text.DateFormat;
import java.util.*;

/** No network or periodic work. The launcher receives only an opted-in label and read-only summary. */
public final class DoorWidgetProvider extends AppWidgetProvider {
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("widget_bindings",Context.MODE_PRIVATE);}
    private static String key(int id){return "widget_"+id;}
    static String binding(Context c,int id){return prefs(c).getString(key(id),"");}
    static boolean bind(Context c,int widgetId,DoorProfile door){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        android.appwidget.AppWidgetProviderInfo info=manager.getAppWidgetInfo(widgetId);
        if(info==null||!new ComponentName(c,DoorWidgetProvider.class).equals(info.provider))return false;
        if(!prefs(c).edit().putString(key(widgetId),door.id).commit())return false;
        render(c,manager,widgetId,door,null,0);return true;
    }
    @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){
        // On system widget recreation there is deliberately no credential or cached sensor read.
        for(int id:ids)render(c,manager,id,null,null,0);
    }
    @Override public void onDeleted(Context c,int[] ids){
        SharedPreferences.Editor e=prefs(c).edit();
        for(int id:ids)e.remove(key(id));e.apply();
    }
    @Override public void onRestored(Context c,int[] oldIds,int[] newIds){
        // Bindings are device-local and not part of app backups. Never reassign them implicitly.
        SharedPreferences.Editor e=prefs(c).edit();
        for(int id:oldIds)e.remove(key(id));for(int id:newIds)e.remove(key(id));e.apply();
    }
    static void catalogChanged(Context c,ServerProfiles session){
        try{
            AppWidgetManager m=AppWidgetManager.getInstance(c);
            for(int id:m.getAppWidgetIds(new ComponentName(c,DoorWidgetProvider.class))){
                String bound=binding(c,id);AccessTarget target=AccessTarget.resolve(session,bound);
                if(!bound.isEmpty()&&target==null)prefs(c).edit().remove(key(id)).apply();
                render(c,m,id,target==null?null:target.door,null,0);
            }
        }catch(RuntimeException ignored){/* An unavailable launcher cannot affect door control. */}
    }
    static void foregroundSnapshot(Context c,ServerProfiles session,List<HaEntity> entities,Set<String> changed,boolean known){
        if(session==null)return;
        try{
            AppWidgetManager m=AppWidgetManager.getInstance(c);long now=System.currentTimeMillis();
            for(int id:m.getAppWidgetIds(new ComponentName(c,DoorWidgetProvider.class))){
                AccessTarget target=AccessTarget.resolve(session,binding(c,id));
                if(target==null||!target.server.credentials.origin.equals(session.credentials.origin)||!WidgetSnapshot.affected(target.door,changed))continue;
                render(c,m,id,target.door,known?WidgetSnapshot.from(target.door,entities):null,known?now:0);
            }
        }catch(RuntimeException ignored){}
    }
    private static int label(AccessStatus s){
        switch(s){
            case AVAILABLE:return R.string.available;case UNAVAILABLE:return R.string.unavailable;
            case OPEN:return R.string.open_state;case CLOSED:return R.string.closed;
            case LOCKED:return R.string.locked;case UNLOCKED:return R.string.unlocked;
            case JAMMED:return R.string.jammed;case OPENING:return R.string.opening;
            case CLOSING:return R.string.closing;case LOCKING:return R.string.locking;
            case UNLOCKING:return R.string.unlocking;default:return R.string.unknown;
        }
    }
    private static String summary(Context c,WidgetSnapshot state){
        if(state.availability!=AccessStatus.AVAILABLE)return c.getString(label(state.availability));
        ArrayList<String> items=new ArrayList<>();
        if(state.position!=null)items.add(c.getString(R.string.widget_position,c.getString(label(state.position))));
        if(state.lock!=null)items.add(c.getString(R.string.widget_lock,c.getString(label(state.lock))));
        return items.isEmpty()?c.getString(R.string.available):String.join("\n",items);
    }
    private static void render(Context c,AppWidgetManager m,int id,DoorProfile door,WidgetSnapshot state,long timestamp){
        String bound=binding(c,id);
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.door_widget);
        v.setTextViewText(R.id.widget_name,door==null?c.getString(R.string.app_name):door.name);
        v.setImageViewResource(R.id.widget_icon,door==null?R.drawable.door:AccessIcons.icon(door));
        v.setTextViewText(R.id.widget_status,state==null?c.getString(bound.isEmpty()?R.string.widget_unconfigured:R.string.widget_no_status):summary(c,state));
        v.setTextViewText(R.id.widget_time,timestamp==0?c.getString(R.string.widget_open):c.getString(R.string.widget_last,DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(timestamp))));
        // Explicit immutable activity launch; no receiver, command action or mutable extras.
        PendingIntent open=PendingIntent.getActivity(c,id,AccessNavigation.open(c,bound),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.widget_root,open);m.updateAppWidget(id,v);
    }
}

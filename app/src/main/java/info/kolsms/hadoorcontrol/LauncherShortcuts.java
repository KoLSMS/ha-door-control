package info.kolsms.hadoorcontrol;

import android.content.Context;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import java.util.*;
import java.util.concurrent.*;

/** Opt-in launcher quick entries, all navigation only. No token, entity ID or command is shared. */
final class LauncherShortcuts {
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"launcher-shortcuts");t.setDaemon(true);return t;});
    static ShortcutInfo info(Context c,DoorProfile p,String id,int rank){
        String name=p.name.length()>40?p.name.substring(0,40):p.name;
        return new ShortcutInfo.Builder(c,id).setShortLabel(name).setLongLabel(p.name)
            .setIcon(Icon.createWithResource(c,R.mipmap.ic_launcher)).setIntent(AccessNavigation.open(c,p.id)).setRank(rank).build();
    }
    static void refresh(Context context,ServerProfiles session,boolean enabled){
        Context c=context.getApplicationContext();
        List<DoorProfile> doors=enabled&&session!=null?session.doors.all():Collections.emptyList();
        WORKER.execute(()->{
            try{
                ShortcutManager manager=c.getSystemService(ShortcutManager.class);if(manager==null)return;
                if(!enabled||doors.isEmpty()){manager.removeAllDynamicShortcuts();return;}
                int count=Math.min(4,Math.min(doors.size(),manager.getMaxShortcutCountPerActivity()));
                ArrayList<ShortcutInfo> entries=new ArrayList<>();
                for(int i=0;i<count;i++){DoorProfile p=doors.get(i);if(AccessTarget.resolve(session,p.id)!=null)entries.add(info(c,p,"quick:"+p.id,i));}
                manager.setDynamicShortcuts(entries);
            }catch(RuntimeException ignored){/* Launcher-specific failures cannot affect door control. */}
        });
    }
}

package info.kolsms.hadoorcontrol;

import android.app.Application;

/** Best-effort crash marker; leave Android's original crash handling intact. */
public final class DoorControlApplication extends Application {
    @Override public void onCreate(){
        super.onCreate();
        Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        if(previous!=null)Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            try{DiagnosticLog.record(this,DiagnosticHistory.Code.APP_CRASH,true);}
            catch(Throwable ignored){}
            finally{previous.uncaughtException(thread,error);}
        });
    }
}

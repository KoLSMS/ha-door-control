package info.kolsms.hadoorcontrol;

import android.content.Context;
import android.content.SharedPreferences;

final class DiagnosticLog {
    private static SharedPreferences prefs(Context context){return context.getSharedPreferences("technical_diagnostics",Context.MODE_PRIVATE);}
    static synchronized void record(Context context,DiagnosticHistory.Code code){record(context,code,false);}
    static synchronized void record(Context context,DiagnosticHistory.Code code,boolean durable){
        try{
            SharedPreferences p=prefs(context);
            SharedPreferences.Editor e=p.edit().putString("events",DiagnosticHistory.append(p.getString("events",""),code,System.currentTimeMillis()/60000L));
            if(durable)e.commit();else e.apply();
        }catch(RuntimeException ignored){/* Diagnostics must not interrupt normal operation. */}
    }
    static synchronized String read(Context context){
        try{return DiagnosticHistory.sanitize(prefs(context).getString("events",""));}catch(RuntimeException ex){return "";}
    }
    static synchronized void clear(Context context){prefs(context).edit().clear().apply();}
}

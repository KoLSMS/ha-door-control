package info.kolsms.hadoorcontrol;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

final class AccessNavigation {
    static final String SHOW="info.kolsms.hadoorcontrol.SHOW_ACCESS";
    static Intent open(Context context,String id){
        Intent intent=new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if(id!=null&&!id.isEmpty())intent.setAction(SHOW).setData(Uri.fromParts("hadoorcontrol-access",id,null)).putExtra("access",id);
        else intent.setAction(Intent.ACTION_MAIN);
        return intent;
    }
}

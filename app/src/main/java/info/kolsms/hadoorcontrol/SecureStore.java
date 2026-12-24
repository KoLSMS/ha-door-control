package info.kolsms.hadoorcontrol;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import java.nio.charset.StandardCharsets;

/** All live profiles and credentials are stored in one authenticated encrypted envelope. */
final class SecureStore {
    private static final String ALIAS="ha_door_control_connection_v1";
    private static final byte[] AAD="ha-door-control/live/v1".getBytes(StandardCharsets.UTF_8);
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("private_live",Context.MODE_PRIVATE);}
    static boolean exists(Context c){return prefs(c).contains("payload");}
    private static SecretKey key(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!create)throw new IllegalStateException("Missing key");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).setRandomizedEncryptionRequired(true).setUnlockedDeviceRequired(true).build());
        return g.generateKey();
    }
    private static JSONObject encode(ServerProfiles session)throws JSONException{
        JSONArray profiles=new JSONArray();
        for(DoorProfile p:session.doors.all()){
            profiles.put(new JSONObject().put("id",p.id).put("name",p.name).put("type",p.type.name())
                .put("confirm",p.confirmation).put("biometric",p.biometric).put("entity",p.entity).put("contact",p.contactEntity)
                .put("lock",p.lockEntity).put("availability",p.availabilityEntity).put("battery",p.batteryEntity).put("icon",p.icon.name()).put("contact_inverted",p.contactInverted).put("availability_inverted",p.availabilityInverted));
        }
        return new JSONObject().put("name",session.name).put("origin",session.credentials.origin).put("token",session.credentials.token).put("profiles",profiles);
    }
    private static JSONObject encodeAll(ServerProfiles session)throws JSONException{
        JSONObject obj=encode(session);JSONArray other=new JSONArray();
        for(ServerProfiles s:session.others)other.put(encode(s));
        obj.put("other_servers",other);return obj;
    }
    static void save(Context c,ServerProfiles session)throws Exception{
        JSONObject obj=encodeAll(session);
        Cipher enc=Cipher.getInstance("AES/GCM/NoPadding");enc.init(Cipher.ENCRYPT_MODE,key(true));enc.updateAAD(AAD);
        byte[] ciphertext=enc.doFinal(obj.toString().getBytes(StandardCharsets.UTF_8));
        if(!prefs(c).edit().putString("iv",Base64.encodeToString(enc.getIV(),Base64.NO_WRAP))
            .putString("payload",Base64.encodeToString(ciphertext,Base64.NO_WRAP)).commit()) throw new IllegalStateException("Save failed");
    }
    static ServerProfiles load(Context c)throws Exception{
        SharedPreferences p=prefs(c);
        Cipher dec=Cipher.getInstance("AES/GCM/NoPadding");dec.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(p.getString("iv",""),Base64.NO_WRAP)));dec.updateAAD(AAD);
        JSONObject obj=new JSONObject(new String(dec.doFinal(Base64.decode(p.getString("payload",""),Base64.NO_WRAP)),StandardCharsets.UTF_8));
        return decodeAll(obj);
    }
    private static ServerProfiles decodeAll(JSONObject obj)throws JSONException{
        ServerProfiles active=decode(obj);List<ServerProfiles> others=new ArrayList<>();Set<String> seen=new HashSet<>();seen.add(active.credentials.origin);
        JSONArray array=obj.optJSONArray("other_servers");
        if(array!=null)for(int i=0;i<array.length();i++){
            ServerProfiles s=decode(array.getJSONObject(i));if(!seen.add(s.credentials.origin))throw new IllegalStateException("Duplicate server");others.add(s);
        }
        return new ServerProfiles(active.credentials,active.doors,active.name,others);
    }
    private static ServerProfiles decode(JSONObject obj)throws JSONException{
        DoorList list=new DoorList();JSONArray profiles=obj.getJSONArray("profiles");
        for(int i=0;i<profiles.length();i++){
            JSONObject o=profiles.getJSONObject(i);DoorProfile.Icon icon=DoorProfile.Icon.AUTO;
            try{icon=DoorProfile.Icon.valueOf(o.optString("icon","AUTO"));}catch(IllegalArgumentException ignored){}
            list.add(DoorProfile.live(o.getString("id"),o.getString("name"),DoorProfile.Type.valueOf(o.getString("type")),o.getBoolean("confirm"),o.optBoolean("biometric",false),o.getString("entity"),o.getString("contact"),o.getString("lock"),o.getString("availability"),icon,o.optBoolean("contact_inverted",false),o.optBoolean("availability_inverted",false),o.optString("battery","")));
        }
        return new ServerProfiles(new HaCredentials(obj.getString("origin"),obj.getString("token")),list,obj.optString("name",""),Collections.emptyList());
    }
    static void clear(Context c)throws Exception{
        if(!prefs(c).edit().clear().commit())throw new IllegalStateException("Clear failed");
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);ks.deleteEntry(ALIAS);
    }
}

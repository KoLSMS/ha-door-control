package info.kolsms.hadoorcontrol;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import java.nio.charset.StandardCharsets;

/** All live profiles and credentials are stored in one authenticated encrypted envelope. */
final class SecureStore {
    private static final String ALIAS="ha_door_control_connection_v1";
    private static final byte[] AAD="ha-door-control/live/v1".getBytes(StandardCharsets.UTF_8);
    static final class Session{
        final HaCredentials credentials;final DoorList doors;
        Session(HaCredentials c,DoorList d){credentials=c;doors=d;}
    }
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
    static void save(Context c,Session session)throws Exception{
        JSONArray profiles=new JSONArray();
        for(DoorProfile p:session.doors.all()){
            profiles.put(new JSONObject().put("id",p.id).put("name",p.name).put("type",p.type.name())
                .put("confirm",p.confirmation).put("biometric",p.biometric).put("entity",p.entity).put("contact",p.contactEntity)
                .put("lock",p.lockEntity).put("availability",p.availabilityEntity));
        }
        JSONObject obj=new JSONObject().put("origin",session.credentials.origin).put("token",session.credentials.token).put("profiles",profiles);
        Cipher enc=Cipher.getInstance("AES/GCM/NoPadding");enc.init(Cipher.ENCRYPT_MODE,key(true));enc.updateAAD(AAD);
        byte[] ciphertext=enc.doFinal(obj.toString().getBytes(StandardCharsets.UTF_8));
        if(!prefs(c).edit().putString("iv",Base64.encodeToString(enc.getIV(),Base64.NO_WRAP))
            .putString("payload",Base64.encodeToString(ciphertext,Base64.NO_WRAP)).commit()) throw new IllegalStateException("Save failed");
    }
    static Session load(Context c)throws Exception{
        SharedPreferences p=prefs(c);
        Cipher dec=Cipher.getInstance("AES/GCM/NoPadding");dec.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(p.getString("iv",""),Base64.NO_WRAP)));dec.updateAAD(AAD);
        JSONObject obj=new JSONObject(new String(dec.doFinal(Base64.decode(p.getString("payload",""),Base64.NO_WRAP)),StandardCharsets.UTF_8));
        DoorList list=new DoorList();JSONArray profiles=obj.getJSONArray("profiles");
        for(int i=0;i<profiles.length();i++){
            JSONObject o=profiles.getJSONObject(i);
            list.add(DoorProfile.live(o.getString("id"),o.getString("name"),DoorProfile.Type.valueOf(o.getString("type")),o.getBoolean("confirm"),o.optBoolean("biometric",false),o.getString("entity"),o.getString("contact"),o.getString("lock"),o.getString("availability")));
        }
        return new Session(new HaCredentials(obj.getString("origin"),obj.getString("token")),list);
    }
    static void clear(Context c)throws Exception{
        if(!prefs(c).edit().clear().commit())throw new IllegalStateException("Clear failed");
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);ks.deleteEntry(ALIAS);
    }
}

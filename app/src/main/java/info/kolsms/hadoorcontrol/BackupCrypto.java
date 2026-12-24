package info.kolsms.hadoorcontrol;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;

/** Portable v1 backup: fixed magic/version, random salt and nonce, authenticated ciphertext.
 *  Work factor is a fixed format constant, never controlled by the input file. */
final class BackupCrypto {
    private static final byte[] MAGIC="HADCBAK1".getBytes(StandardCharsets.US_ASCII);
    private static final int SALT=16,NONCE=12,HEADER=MAGIC.length+SALT+NONCE,TAG=16,ITERATIONS=600000;
    static final int MAX_PLAINTEXT=8*1024*1024,MAX_FILE=MAX_PLAINTEXT+HEADER+TAG;
    static byte[] encrypt(byte[] plain,char[] password)throws GeneralSecurityException{
        if(plain.length==0||plain.length>MAX_PLAINTEXT||password.length<12||password.length>256)throw new GeneralSecurityException("Invalid backup input");
        byte[] header=new byte[HEADER],random=new byte[SALT+NONCE];
        new SecureRandom().nextBytes(random);System.arraycopy(MAGIC,0,header,0,MAGIC.length);System.arraycopy(random,0,header,MAGIC.length,random.length);
        byte[] cipher=crypt(Cipher.ENCRYPT_MODE,plain,header,password);
        byte[] out=Arrays.copyOf(header,header.length+cipher.length);System.arraycopy(cipher,0,out,header.length,cipher.length);return out;
    }
    static byte[] decrypt(byte[] data,char[] password)throws GeneralSecurityException{
        if(data.length<=HEADER+TAG||data.length>MAX_FILE||password.length<12||password.length>256)throw new GeneralSecurityException("Invalid backup");
        for(int i=0;i<MAGIC.length;i++)if(data[i]!=MAGIC[i])throw new GeneralSecurityException("Invalid backup");
        return crypt(Cipher.DECRYPT_MODE,Arrays.copyOfRange(data,HEADER,data.length),Arrays.copyOf(data,HEADER),password);
    }
    private static byte[] crypt(int mode,byte[] value,byte[] header,char[] password)throws GeneralSecurityException{
        byte[] salt=Arrays.copyOfRange(header,MAGIC.length,MAGIC.length+SALT);
        byte[] nonce=Arrays.copyOfRange(header,MAGIC.length+SALT,HEADER);
        PBEKeySpec spec=new PBEKeySpec(password,salt,ITERATIONS,256);byte[] key=null;
        try{
            key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));cipher.updateAAD(header);
            return cipher.doFinal(value);
        }finally{spec.clearPassword();if(key!=null)Arrays.fill(key,(byte)0);}
    }
}

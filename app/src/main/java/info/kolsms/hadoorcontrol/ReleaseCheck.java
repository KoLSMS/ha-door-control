package info.kolsms.hadoorcontrol;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Explicit user-triggered check, entirely separate from Home Assistant credentials. */
final class ReleaseCheck {
    static String latest()throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://api.github.com/repos/KoLSMS/ha-door-control/releases/latest").openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(6000);
            c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("User-Agent","HA-Door-Control");
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream();ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(data.size()+n>1024*1024)throw new IOException();data.write(b,0,n);}
                JSONObject j=new JSONObject(new String(data.toByteArray(),StandardCharsets.UTF_8));
                String tag=j.getString("tag_name");
                if(j.optBoolean("draft")||j.optBoolean("prerelease")||!tag.matches("v[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}"))throw new IOException();
                return tag.substring(1);
            }
        }finally{c.disconnect();}
    }
    static boolean newer(String latest,String installed){
        String[] x=latest.split("\\."),y=installed.split("\\.");
        for(int i=0;i<3;i++){int a=Integer.parseInt(x[i]),b=Integer.parseInt(y[i]);if(a!=b)return a>b;}return false;
    }
}

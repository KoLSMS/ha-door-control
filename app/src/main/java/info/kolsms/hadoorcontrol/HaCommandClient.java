package info.kolsms.hadoorcontrol;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** One authorized command at a time; no automatic retry and no fallback action. */
final class HaCommandClient {
    interface Gate { boolean allowed(); }
    enum Failure { CANCELLED, UNAVAILABLE, UNSUPPORTED, AUTH, REDIRECT, TLS, NETWORK, REJECTED, UNCERTAIN }
    static final class Problem extends Exception {
        private static final long serialVersionUID=1L;
        final Failure failure;Problem(Failure f){super(f.name());failure=f;}
    }
    private static HttpsURLConnection connect(HaCredentials c,String path,String method)throws IOException{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(c.origin+path).openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(5000);conn.setReadTimeout(7000);
        conn.setRequestMethod(method);conn.setUseCaches(false);
        conn.setRequestProperty("Authorization","Bearer "+c.token);
        conn.setRequestProperty("Accept","application/json");
        return conn;
    }
    private static JSONObject state(HaCredentials c,String id,Gate gate)throws Problem{
        if(!gate.allowed())throw new Problem(Failure.CANCELLED);
        HttpsURLConnection conn=null;
        try{
            conn=connect(c,"/api/states/"+id,"GET");
            int code=conn.getResponseCode();
            if(code==401||code==403)throw new Problem(Failure.AUTH);
            if(code>=300&&code<400)throw new Problem(Failure.REDIRECT);
            if(code!=200)throw new Problem(Failure.UNAVAILABLE);
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[2048];int n;long started=System.nanoTime();
                while((n=in.read(buf))!=-1){
                    if(!gate.allowed())throw new Problem(Failure.CANCELLED);
                    if(out.size()+n>262144||System.nanoTime()-started>15_000_000_000L)throw new Problem(Failure.NETWORK);
                    out.write(buf,0,n);
                }
                JSONObject o=new JSONObject(out.toString("UTF-8"));
                if(!id.equals(o.optString("entity_id")))throw new Problem(Failure.UNAVAILABLE);
                return o;
            }
        }catch(Problem e){throw e;}
        catch(javax.net.ssl.SSLException e){throw new Problem(Failure.TLS);}
        catch(Exception e){throw new Problem(Failure.NETWORK);}
        finally{if(conn!=null)conn.disconnect();}
    }
    static void execute(HaCredentials c,DoorProfile p,DoorAction action,Gate gate)throws Problem{
        final String path;
        try{path=action.path(p);}catch(IllegalArgumentException e){throw new Problem(Failure.UNSUPPORTED);}
        if(!gate.allowed())throw new Problem(Failure.CANCELLED);
        JSONObject target=state(c,p.entity,gate);
        String status=target.optString("state","");
        JSONObject attrs=target.optJSONObject("attributes");
        int features=attrs==null?0:attrs.optInt("supported_features",0);
        if("unavailable".equals(status)||status.isEmpty())throw new Problem(Failure.UNAVAILABLE);
        if(!action.supports(status,features))throw new Problem(Failure.UNSUPPORTED);
        if(!p.availabilityEntity.isEmpty()&&AccessStatus.availabilityReported(state(c,p.availabilityEntity,gate).optString("state"),p.availabilityInverted)!=AccessStatus.AVAILABLE)
            throw new Problem(Failure.UNAVAILABLE);
        // This is the last check before creating/sending the single POST.
        if(!gate.allowed())throw new Problem(Failure.CANCELLED);
        HttpsURLConnection conn=null;boolean sending=false;
        try{
            byte[] body=new JSONObject().put("entity_id",p.entity).toString().getBytes(StandardCharsets.UTF_8);
            conn=connect(c,path,"POST");
            conn.setDoOutput(true);conn.setRequestProperty("Content-Type","application/json");
            // Fixed-length streaming prevents transparent replay on redirects/auth challenges.
            conn.setFixedLengthStreamingMode(body.length);
            if(!gate.allowed())throw new Problem(Failure.CANCELLED);
            sending=true;
            // Acquiring the stream may block during DNS, TLS or connection setup.
            // Recheck the original foreground authorization AFTER that wait.
            final HttpsURLConnection request=conn;
            if(!CommandTransmission.write(request::getOutputStream,body,gate::allowed))
                throw new Problem(Failure.CANCELLED);
            int code=conn.getResponseCode();
            if(code>=200&&code<300)return;
            if(code==401||code==403)throw new Problem(Failure.AUTH);
            if(code>=300&&code<400)throw new Problem(Failure.UNCERTAIN);
            // After sending an action, even an error can follow a successful side effect.
            throw new Problem(Failure.UNCERTAIN);
        }catch(Problem e){throw e;}
        catch(javax.net.ssl.SSLException e){throw new Problem(sending?Failure.UNCERTAIN:Failure.TLS);}
        catch(Exception e){throw new Problem(sending?Failure.UNCERTAIN:Failure.NETWORK);}
        finally{if(conn!=null)conn.disconnect();}
    }
}

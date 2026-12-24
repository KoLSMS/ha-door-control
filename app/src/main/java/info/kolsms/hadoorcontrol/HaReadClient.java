package info.kolsms.hadoorcontrol;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import android.util.JsonReader;
import android.util.JsonToken;

/** The status client exposes only a GET operation, never an action or a state write. */
final class HaReadClient {
    enum Failure { AUTH, REDIRECT, TLS, NETWORK, RESPONSE, TOO_LARGE }
    static final class Problem extends Exception {
        private static final long serialVersionUID=1L;
        final Failure failure; Problem(Failure f){super(f.name());failure=f;}
    }
    private static final long MAX_BYTES=16L*1024*1024;
    private static final int MAX_ENTITIES=20000;
    static List<HaEntity> snapshot(HaCredentials c) throws Problem {
        HttpsURLConnection conn=null;
        try {
            conn=(HttpsURLConnection)new URL(c.origin+"/api/states").openConnection();
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(6000);conn.setReadTimeout(10000);
            conn.setRequestMethod("GET");conn.setUseCaches(false);
            conn.setRequestProperty("Authorization","Bearer "+c.token);
            conn.setRequestProperty("Accept","application/json");
            int status=conn.getResponseCode();
            if(status==401||status==403)throw new Problem(Failure.AUTH);
            if(status>=300&&status<400)throw new Problem(Failure.REDIRECT);
            if(status!=200)throw new Problem(Failure.RESPONSE);
            try(InputStream in=conn.getInputStream();
                JsonReader r=new JsonReader(new InputStreamReader(new Limited(in),StandardCharsets.UTF_8))) {
                return parse(r);
            }
        } catch(Problem e){throw e;}
        catch(javax.net.ssl.SSLException e){throw new Problem(Failure.TLS);}
        catch(LimitExceeded e){throw new Problem(Failure.TOO_LARGE);}
        catch(java.io.IOException e){throw new Problem(Failure.NETWORK);}
        catch(RuntimeException e){throw new Problem(Failure.RESPONSE);}
        finally{if(conn!=null)conn.disconnect();}
    }
    private static List<HaEntity> parse(JsonReader r) throws IOException,Problem {
        ArrayList<HaEntity> entities=new ArrayList<>();Set<String> seen=new HashSet<>();
        r.beginArray();
        int count=0;
        while(r.hasNext()){
            if(++count>MAX_ENTITIES)throw new Problem(Failure.TOO_LARGE);
            String id="",state="",name="",deviceClass="",unit="";int features=0;
            r.beginObject();
            while(r.hasNext()){
                switch(r.nextName()){
                    case "entity_id":id=stringOrEmpty(r);break;
                    case "state":state=stringOrEmpty(r);break;
                    case "attributes":
                        if(r.peek()!=JsonToken.BEGIN_OBJECT){r.skipValue();break;}
                        r.beginObject();
                        while(r.hasNext()){
                            String attr=r.nextName();
                            if("friendly_name".equals(attr))name=stringOrEmpty(r);
                            else if("device_class".equals(attr))deviceClass=stringOrEmpty(r);
                            else if("unit_of_measurement".equals(attr))unit=stringOrEmpty(r);
                            else if("supported_features".equals(attr)&&r.peek()==JsonToken.NUMBER)features=r.nextInt();
                            else r.skipValue();
                        }
                        r.endObject();break;
                    default:r.skipValue();
                }
            }
            r.endObject();
            if(HaEntity.supported(id)&&seen.add(id)){
                if(name.length()>160)name=name.substring(0,160);
                if(state.length()>80)state="";
                if(!HaEntity.validId(id,"sensor")||"%".equals(unit))entities.add(new HaEntity(id,name,state,features,deviceClass.length()>40?"":deviceClass,unit.length()>16?"":unit));
            }
        }
        r.endArray();
        if(r.peek()!=JsonToken.END_DOCUMENT)throw new Problem(Failure.RESPONSE);
        entities.sort(Comparator.comparing((HaEntity e)->e.name,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.id));
        return entities;
    }
    private static String stringOrEmpty(JsonReader r)throws IOException{
        if(r.peek()==JsonToken.STRING)return r.nextString();
        r.skipValue();return "";
    }
    private static final class LimitExceeded extends IOException {private static final long serialVersionUID=1L;}
    private static final class Limited extends FilterInputStream{
        private long count;private final long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
        Limited(InputStream in){super(in);}
        private void add(int n)throws LimitExceeded{if(n>0)count+=n;if(count>MAX_BYTES||System.nanoTime()>deadline)throw new LimitExceeded();}
        @Override public int read()throws IOException{int b=in.read();add(b<0?0:1);return b;}
        @Override public int read(byte[] b,int off,int len)throws IOException{int n=in.read(b,off,len);add(n);return n;}
    }
}

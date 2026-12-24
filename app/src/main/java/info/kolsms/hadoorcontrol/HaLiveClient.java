package info.kolsms.hadoorcontrol;

import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.nio.charset.*;
import java.security.*;
import java.util.*;
import javax.net.ssl.*;
import java.util.concurrent.*;

/**
 * Foreground, read-only HA WebSocket. Uses the same validated TLS origin as REST.
 * No redirects, no service calls, no automatic reconnect or recurring requests.
 * Bounded messages, masked client frames and normal TLS hostname verification.
 */
final class HaLiveClient implements AutoCloseable {
    interface Listener {
        void snapshot(List<HaEntity> list);
        void changed(String id,HaEntity state);
        void disconnected();
    }
    private static final int LIMIT=16*1024*1024;
    private static final SecureRandom RANDOM=new SecureRandom();
    private final HaCredentials creds;
    private final Set<String> watched;
    private static final ExecutorService CLOSER=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"ha-live-close");t.setDaemon(true);return t;
    });
    private final LiveConnectionLifetime lifetime=new LiveConnectionLifetime(CLOSER);
    private DataInputStream in;
    private OutputStream out;
    HaLiveClient(HaCredentials creds,Set<String> watched){this.creds=creds;this.watched=new HashSet<>(watched);}
    void start(Listener listener){
        Thread t=new Thread(()->{
            try{run(listener);}catch(Exception ignored){/* Never log connection data or credentials. */}
            finally{close();listener.disconnected();}
        },"ha-read-only-live");t.setDaemon(true);t.start();
    }
    public void close(){lifetime.close();}
    private void run(Listener listener)throws Exception{
        URI origin=new URI(creds.origin);String host=origin.getHost();
        if(host.startsWith("[")&&host.endsWith("]"))host=host.substring(1,host.length()-1);
        int port=origin.getPort()<0?443:origin.getPort();
        Socket raw=new Socket();if(!lifetime.attach(raw))return;
        raw.connect(new InetSocketAddress(host,port),6000);raw.setSoTimeout(10000);raw.setKeepAlive(true);
        SSLSocket tls=(SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault()).createSocket(raw,host,port,true);
        try{
        if(lifetime.isClosed())return;
        SSLParameters params=tls.getSSLParameters();params.setEndpointIdentificationAlgorithm("HTTPS");tls.setSSLParameters(params);tls.startHandshake();
        in=new DataInputStream(new BufferedInputStream(tls.getInputStream()));out=new BufferedOutputStream(tls.getOutputStream());
        byte[] nonce=new byte[16];RANDOM.nextBytes(nonce);String key=Base64.encodeToString(nonce,Base64.NO_WRAP);
        String request="GET /api/websocket HTTP/1.1\r\nHost: "+origin.getRawAuthority()+"\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: "+key+"\r\nSec-WebSocket-Version: 13\r\n\r\n";
        out.write(request.getBytes(StandardCharsets.US_ASCII));out.flush();
        String status=line();if(!status.matches("HTTP/1\\.[01] 101(?: .*)?"))throw new IOException();
        Map<String,String> headers=new HashMap<>();
        int count=0;for(String h=line();!h.isEmpty();h=line()){
            if(++count>64)throw new IOException();int split=h.indexOf(':');if(split<1)throw new IOException();
            String name=h.substring(0,split).trim().toLowerCase(Locale.ROOT);
            if(headers.put(name,h.substring(split+1).trim())!=null)throw new IOException();
        }
        String expect=Base64.encodeToString(MessageDigest.getInstance("SHA-1").digest((key+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)),Base64.NO_WRAP);
        if(!expect.equals(headers.get("sec-websocket-accept"))||!"websocket".equalsIgnoreCase(headers.get("upgrade"))||
            !Arrays.asList(headers.getOrDefault("connection","").toLowerCase(Locale.ROOT).replace(" ","").split(",")).contains("upgrade")||
            headers.containsKey("sec-websocket-extensions")||headers.containsKey("sec-websocket-protocol"))throw new IOException();
        if(!"auth_required".equals(read(65536).optString("type")))throw new IOException();
        send(new JSONObject().put("type","auth").put("access_token",creds.token));
        if(!"auth_ok".equals(read(65536).optString("type")))throw new IOException();
        send(new JSONObject().put("id",1).put("type","subscribe_events").put("event_type","state_changed"));
        JSONObject ack=read(65536);
        if(!"result".equals(ack.optString("type"))||ack.optInt("id")!=1||!ack.optBoolean("success"))throw new IOException();
        send(new JSONObject().put("id",2).put("type","get_states"));
        boolean ready=false;
        while(!lifetime.isClosed()){
            JSONObject message=read(ready?4*1024*1024:LIMIT);String type=message.optString("type");
            if("result".equals(type)&&message.optInt("id")==2&&!ready){
                if(!message.optBoolean("success"))throw new IOException();
                JSONArray states=message.getJSONArray("result");if(states.length()>20000)throw new IOException();
                List<HaEntity> list=new ArrayList<>();Set<String> seen=new HashSet<>();
                for(int i=0;i<states.length();i++){HaEntity e=entity(states.getJSONObject(i));if(e!=null&&seen.add(e.id))list.add(e);}
                ready=true;listener.snapshot(list);tls.setSoTimeout(0);
            }else if(ready&&"event".equals(type)&&message.optInt("id")==1){
                JSONObject event=message.optJSONObject("event");if(event==null||!"state_changed".equals(event.optString("event_type")))continue;
                JSONObject data=event.optJSONObject("data");if(data==null)continue;String id=data.optString("entity_id");
                if(!watched.contains(id))continue;
                JSONObject state=data.optJSONObject("new_state");HaEntity e=state==null?null:entity(state);
                if(e!=null&&!id.equals(e.id))throw new IOException();
                listener.changed(id,e);
            }
        }
        }finally{
            // Closing the raw transport first prevents a TLS close-notify from blocking.
            LiveConnectionLifetime.closeQuietly(raw);
            LiveConnectionLifetime.closeQuietly(tls);
            LiveConnectionLifetime.closeQuietly(in);LiveConnectionLifetime.closeQuietly(out);
        }
    }
    private static HaEntity entity(JSONObject state){
        String id=state.optString("entity_id"),value=state.optString("state");
        if(!HaEntity.supported(id)||value.length()>80)return null;
        JSONObject attrs=state.optJSONObject("attributes");String name=attrs==null?id:attrs.optString("friendly_name",id);
        if(name.length()>160)name=name.substring(0,160);
        String cls=attrs==null?"":attrs.optString("device_class"),unit=attrs==null?"":attrs.optString("unit_of_measurement");
        if(HaEntity.validId(id,"sensor")&&!"%".equals(unit))return null;
        return new HaEntity(id,name,value,attrs==null?0:attrs.optInt("supported_features"),cls.length()>40?"":cls,unit.length()>16?"":unit);
    }
    private String line()throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        while(bytes.size()<8192){int c=in.readUnsignedByte();if(c=='\r'){if(in.readUnsignedByte()!='\n')throw new IOException();return bytes.toString("US-ASCII");}
            if(c=='\n'||c==0)throw new IOException();bytes.write(c);}
        throw new IOException();
    }
    private void send(JSONObject obj)throws IOException{frame(1,obj.toString().getBytes(StandardCharsets.UTF_8));}
    private void frame(int op,byte[] data)throws IOException{
        if(lifetime.isClosed())throw new IOException();
        out.write(0x80|op);
        if(data.length<126)out.write(0x80|data.length);
        else if(data.length<=65535){out.write(0x80|126);out.write(data.length>>>8);out.write(data.length);}
        else throw new IOException();
        byte[] mask=new byte[4];RANDOM.nextBytes(mask);out.write(mask);
        for(int i=0;i<data.length;i++)out.write(data[i]^mask[i%4]);out.flush();
    }
    private JSONObject read(int limit)throws Exception{
        ByteArrayOutputStream message=new ByteArrayOutputStream();boolean fragmented=false;
        while(!lifetime.isClosed()){
            int a=in.readUnsignedByte(),b=in.readUnsignedByte(),op=a&15;boolean fin=(a&128)!=0;
            if((a&112)!=0||(b&128)!=0)throw new IOException();
            long size=b&127;
            if(size==126){size=in.readUnsignedShort();if(size<126)throw new IOException();}
            else if(size==127){size=in.readLong();if(size<65536)throw new IOException();}
            if(size<0||size>limit||size+message.size()>limit)throw new IOException();
            if(op>=8&&(!fin||size>125))throw new IOException();
            byte[] data=new byte[(int)size];in.readFully(data);
            if(op==8)throw new EOFException();
            if(op==9){frame(10,data);continue;}
            if(op==10)continue;
            if(op==1&&!fragmented)fragmented=!fin;
            else if(op==0&&fragmented){if(fin)fragmented=false;}
            else throw new IOException();
            message.write(data);
            if(fin){
                String json=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(message.toByteArray())).toString();
                return new JSONObject(json);
            }
        }
        throw new EOFException();
    }
}

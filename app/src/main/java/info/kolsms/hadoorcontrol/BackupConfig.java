package info.kolsms.hadoorcontrol;

import java.io.*;
import java.util.*;

/** Versioned, bounded backup payload; independent of Android so round trips can be tested. */
final class BackupConfig {
    final ServerProfiles session;
    final String theme;
    final boolean compact,live,haptic;
    BackupConfig(ServerProfiles session,String theme,boolean compact,boolean live,boolean haptic){
        this.session=Objects.requireNonNull(session);
        if(!Arrays.asList("dark","light","system").contains(theme))throw new IllegalArgumentException("Invalid theme");
        this.theme=theme;this.compact=compact;this.live=live;this.haptic=haptic;
    }
    byte[] encode()throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(bytes)){
            out.writeInt(2);out.writeUTF(theme);out.writeBoolean(compact);out.writeBoolean(live);out.writeBoolean(haptic);
            List<ServerProfiles> servers=session.all();out.writeInt(servers.size());
            for(ServerProfiles server:servers){
                out.writeUTF(server.credentials.origin);out.writeUTF(server.credentials.token);out.writeUTF(server.name);
                List<DoorProfile> doors=server.doors.all();out.writeInt(doors.size());
                for(DoorProfile d:doors){
                    out.writeUTF(d.id);out.writeUTF(d.name);out.writeUTF(d.type.name());
                    out.writeBoolean(d.confirmation);out.writeBoolean(d.biometric);
                    out.writeUTF(d.entity);out.writeUTF(d.contactEntity);out.writeUTF(d.lockEntity);out.writeUTF(d.availabilityEntity);
                    out.writeUTF(d.icon.name());out.writeBoolean(d.contactInverted);out.writeBoolean(d.availabilityInverted);out.writeUTF(d.batteryEntity);
                    if(bytes.size()>BackupCrypto.MAX_PLAINTEXT)throw new IOException("Backup too large");
                }
                if(bytes.size()>BackupCrypto.MAX_PLAINTEXT)throw new IOException("Backup too large");
            }
        }
        return bytes.toByteArray();
    }
    static BackupConfig decode(byte[] plain)throws IOException{
        if(plain.length==0||plain.length>BackupCrypto.MAX_PLAINTEXT)throw new IOException("Invalid backup size");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(plain))){
            int version=in.readInt();if(version!=1&&version!=2)throw new IOException("Invalid backup version");
            String theme=in.readUTF();boolean compact=in.readBoolean(),live=in.readBoolean(),haptic=in.readBoolean();
            int servers=in.readInt();if(servers<1||servers>in.available()/8)throw new IOException("Invalid server count");
            List<ServerProfiles> result=new ArrayList<>();Set<String> origins=new HashSet<>(),ids=new HashSet<>();
            for(int i=0;i<servers;i++){
                HaCredentials creds=new HaCredentials(in.readUTF(),in.readUTF());String name=in.readUTF();
                if(!origins.add(creds.origin))throw new IllegalArgumentException("Duplicate server");
                DoorList doors=new DoorList();int count=in.readInt();
                if(count<0||count>in.available()/16)throw new IOException("Invalid access count");
                for(int d=0;d<count;d++){
                    String id=in.readUTF(),label=in.readUTF();DoorProfile.Type type=DoorProfile.Type.valueOf(in.readUTF());
                    if(!UUID.fromString(id).toString().equals(id)||!ids.add(id))throw new IllegalArgumentException("Invalid access identifier");
                    boolean confirm=in.readBoolean(),bio=in.readBoolean();
                    String entity=in.readUTF(),contact=in.readUTF(),lock=in.readUTF(),availability=in.readUTF();
                    DoorProfile.Icon icon=DoorProfile.Icon.valueOf(in.readUTF());boolean invertContact=in.readBoolean(),invertAvailability=in.readBoolean();
                    doors.add(DoorProfile.live(id,label,type,confirm,bio,entity,contact,lock,availability,icon,invertContact,invertAvailability,version>=2?in.readUTF():""));
                }
                result.add(new ServerProfiles(creds,doors).withName(name));
            }
            if(in.read()!=-1)throw new IOException("Unexpected backup data");
            ServerProfiles active=result.remove(0);
            return new BackupConfig(new ServerProfiles(active.credentials,active.doors,active.name,result),theme,compact,live,haptic);
        }
    }
    int accessCount(){int count=0;for(ServerProfiles server:session.all())count+=server.doors.all().size();return count;}
}

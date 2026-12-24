package info.kolsms.hadoorcontrol;
import java.util.*;

/** Active server plus isolated saved connections. No cross-server profile copying. */
final class ServerProfiles{
        final HaCredentials credentials;final DoorList doors;
        final List<ServerProfiles> others;
        ServerProfiles(HaCredentials c,DoorList d){this(c,d,Collections.emptyList());}
        ServerProfiles(HaCredentials c,DoorList d,List<ServerProfiles> other){
            credentials=c;doors=d;others=Collections.unmodifiableList(new ArrayList<>(other));
        }
        ServerProfiles withDoors(DoorList d){return new ServerProfiles(credentials,d,others);}
        ServerProfiles withCredentials(HaCredentials c){
            if(!credentials.origin.equals(c.origin))throw new IllegalArgumentException("Server mismatch");
            return new ServerProfiles(c,doors,others);
        }
        List<ServerProfiles> all(){List<ServerProfiles> all=new ArrayList<>();all.add(new ServerProfiles(credentials,doors));all.addAll(others);return all;}
        ServerProfiles select(String origin){
            List<ServerProfiles> all=all();
            for(ServerProfiles s:all)if(s.credentials.origin.equals(origin)){all.remove(s);return new ServerProfiles(s.credentials,s.doors,all);}
            throw new IllegalArgumentException("Unknown server");
        }
        ServerProfiles add(HaCredentials c){
            List<ServerProfiles> all=all();
            for(ServerProfiles s:all)if(s.credentials.origin.equals(c.origin))throw new IllegalArgumentException("Duplicate server");
            return new ServerProfiles(c,new DoorList(),all);
        }
        ServerProfiles removeActive(){
            if(others.isEmpty())return null;
            return new ServerProfiles(others.get(0).credentials,others.get(0).doors,others.subList(1,others.size()));
        }
    }

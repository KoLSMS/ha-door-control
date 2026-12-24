package info.kolsms.hadoorcontrol;
import java.util.*;

/** Active server plus isolated saved connections. No cross-server profile copying. */
final class ServerProfiles{
    final HaCredentials credentials;final DoorList doors;
    final String name;
    final List<ServerProfiles> others;
    ServerProfiles(HaCredentials c,DoorList d){this(c,d,"",Collections.emptyList());}
    ServerProfiles(HaCredentials c,DoorList d,List<ServerProfiles> other){this(c,d,"",other);}
    ServerProfiles(HaCredentials c,DoorList d,String name,List<ServerProfiles> other){
        credentials=Objects.requireNonNull(c);doors=Objects.requireNonNull(d);this.name=validateName(name);
        others=Collections.unmodifiableList(new ArrayList<>(other));
    }
    static String validateName(String name){
        String n=Objects.requireNonNull(name).trim();
        if(n.length()>80||n.matches("(?s).*\\p{Cntrl}.*"))throw new IllegalArgumentException("Invalid instance name");
        return n;
    }
    String displayName(){return name.isEmpty()?credentials.origin:name;}
    ServerProfiles withDoors(DoorList d){return new ServerProfiles(credentials,d,name,others);}
    ServerProfiles withName(String n){return new ServerProfiles(credentials,doors,n,others);}
    ServerProfiles withCredentials(HaCredentials c){
        if(!credentials.origin.equals(c.origin))throw new IllegalArgumentException("Server mismatch");
        return new ServerProfiles(c,doors,name,others);
    }
    List<ServerProfiles> all(){List<ServerProfiles> all=new ArrayList<>();all.add(new ServerProfiles(credentials,doors,name,Collections.emptyList()));all.addAll(others);return all;}
    ServerProfiles select(String origin){
        List<ServerProfiles> all=all();
        for(ServerProfiles s:all)if(s.credentials.origin.equals(origin)){all.remove(s);return new ServerProfiles(s.credentials,s.doors,s.name,all);}
        throw new IllegalArgumentException("Unknown server");
    }
    ServerProfiles add(HaCredentials c){return add(c,"");}
    ServerProfiles add(HaCredentials c,String n){
        List<ServerProfiles> all=all();
        for(ServerProfiles s:all)if(s.credentials.origin.equals(c.origin))throw new IllegalArgumentException("Duplicate server");
        return new ServerProfiles(c,new DoorList(),n,all);
    }
    ServerProfiles removeActive(){
        if(others.isEmpty())return null;
        ServerProfiles s=others.get(0);return new ServerProfiles(s.credentials,s.doors,s.name,others.subList(1,others.size()));
    }
}

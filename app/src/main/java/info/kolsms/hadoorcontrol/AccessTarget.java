package info.kolsms.hadoorcontrol;

/** Resolve only a unique opaque access identifier. A shortcut can select a view, never an action. */
final class AccessTarget {
    final ServerProfiles server;final DoorProfile door;
    private AccessTarget(ServerProfiles server,DoorProfile door){this.server=server;this.door=door;}
    static AccessTarget resolve(ServerProfiles session,String id){
        if(session==null||id==null||id.isEmpty()||id.length()>80)return null;
        AccessTarget found=null;
        for(ServerProfiles s:session.all())for(DoorProfile d:s.doors.all())if(d.id.equals(id)){
            if(found!=null)return null;found=new AccessTarget(s,d);
        }
        return found;
    }
}

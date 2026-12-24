package info.kolsms.hadoorcontrol;
import java.util.*;

/** A read-only summary of an actual foreground snapshot. No network, commands or timestamps here. */
final class WidgetSnapshot {
    final AccessStatus availability,position,lock;
    private WidgetSnapshot(AccessStatus a,AccessStatus p,AccessStatus l){availability=a;position=p;lock=l;}
    static WidgetSnapshot from(DoorProfile door,List<HaEntity> entities){
        Map<String,HaEntity> states=new HashMap<>();
        for(HaEntity e:entities)states.put(e.id,e);
        AccessStatus device=AccessStatus.device(states.get(door.entity),door.type);
        AccessStatus available=device;
        if(device==AccessStatus.AVAILABLE&&!door.availabilityEntity.isEmpty())available=AccessStatus.availability(states.get(door.availabilityEntity),door.availabilityInverted);
        if(available!=AccessStatus.AVAILABLE)return new WidgetSnapshot(available,null,null);
        String lock=door.type==DoorProfile.Type.LOCK?door.entity:door.lockEntity;
        AccessStatus position=door.contactEntity.isEmpty()?(door.type==DoorProfile.Type.COVER?AccessStatus.cover(states.get(door.entity)):null):AccessStatus.contact(states.get(door.contactEntity),door.contactInverted);
        return new WidgetSnapshot(available,position,lock.isEmpty()?null:AccessStatus.lock(states.get(lock)));
    }
    static boolean affected(DoorProfile p,Set<String> changed){
        return changed==null||changed.contains(p.entity)||changed.contains(p.contactEntity)||changed.contains(p.lockEntity)||changed.contains(p.availabilityEntity);
    }
}

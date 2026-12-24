package info.kolsms.hadoorcontrol;
import java.util.Objects;
import java.util.UUID;

/** Access profiles require validated domain bindings. */
final class DoorProfile {
    enum Type { BUTTON, LOCK, SWITCH, SCRIPT, COVER, INPUT_BUTTON;
        String domain(){return name().toLowerCase(java.util.Locale.ROOT);}
    }
    final String id,name,entity,contactEntity,lockEntity,availabilityEntity,batteryEntity;
    enum Icon { AUTO, DOOR, APARTMENT, GARAGE, GATE, LOCK, KEY }
    final Icon icon;
    final Type type;
    final boolean confirmation,biometric,contactInverted,availabilityInverted;
    private DoorProfile(String id,String name,Type type,boolean confirmation,boolean biometric,
                String entity,String contact,String lock,String availability,Icon icon,boolean contactInverted,boolean availabilityInverted,String battery) {
        this.id=Objects.requireNonNull(id);this.name=Objects.requireNonNull(name).trim();
        if(this.name.isEmpty()||this.name.length()>80)throw new IllegalArgumentException("Invalid name");
        this.icon=Objects.requireNonNull(icon);this.type=Objects.requireNonNull(type);this.confirmation=confirmation;this.biometric=biometric;
        this.entity=validate(entity,type.domain());this.contactEntity=validate(contact,"binary_sensor");
        this.lockEntity=validate(lock,"lock");this.availabilityEntity=validate(availability,"binary_sensor");this.batteryEntity=validate(battery,"sensor");
        this.contactInverted=!this.contactEntity.isEmpty()&&contactInverted;this.availabilityInverted=!this.availabilityEntity.isEmpty()&&availabilityInverted;
    }
    private static String validate(String s,String domain){
        if(s==null||s.isEmpty())return "";
        if(!HaEntity.validId(s,domain))throw new IllegalArgumentException("Invalid entity domain");
        return s;
    }
    static DoorProfile live(String id,String name,Type type,boolean confirmation,String entity,String contact,String lock,String availability){
        if(!HaEntity.validId(entity,type.domain()))throw new IllegalArgumentException("Invalid action entity");
        return live(id,name,type,confirmation,false,entity,contact,lock,availability);
    }
    static DoorProfile live(String id,String name,Type type,boolean confirmation,boolean biometric,String entity,String contact,String lock,String availability){
        return live(id,name,type,confirmation,biometric,entity,contact,lock,availability,Icon.AUTO);
    }
    static DoorProfile live(String id,String name,Type type,boolean confirmation,boolean biometric,String entity,String contact,String lock,String availability,Icon icon){
        return live(id,name,type,confirmation,biometric,entity,contact,lock,availability,icon,false,false);
    }
    static DoorProfile live(String id,String name,Type type,boolean confirmation,boolean biometric,String entity,String contact,String lock,String availability,Icon icon,boolean contactInverted,boolean availabilityInverted){
        return live(id,name,type,confirmation,biometric,entity,contact,lock,availability,icon,contactInverted,availabilityInverted,"");
    }
    static DoorProfile live(String id,String name,Type type,boolean confirmation,boolean biometric,String entity,String contact,String lock,String availability,Icon icon,boolean contactInverted,boolean availabilityInverted,String battery){
        if(!HaEntity.validId(entity,type.domain()))throw new IllegalArgumentException("Invalid action entity");
        return new DoorProfile(id==null?UUID.randomUUID().toString():id,name,type,confirmation,biometric,entity,contact,lock,availability,icon,contactInverted,availabilityInverted,battery);
    }
}

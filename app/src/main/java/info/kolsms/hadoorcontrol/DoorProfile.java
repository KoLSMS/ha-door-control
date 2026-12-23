package info.kolsms.hadoorcontrol;
import java.util.Objects;
import java.util.UUID;

/** Demo profiles have no entity IDs; live profiles have validated domain bindings. */
final class DoorProfile {
    enum Type { BUTTON, LOCK, SWITCH, SCRIPT, COVER;
        String domain(){return name().toLowerCase(java.util.Locale.ROOT);}
    }
    final String id,name,entity,contactEntity,lockEntity,availabilityEntity;
    final Type type;
    final boolean confirmation,biometric;
    DoorProfile(String id,String name,Type type,boolean confirmation,boolean biometric){
        this(id,name,type,confirmation,biometric,"","","","");
    }
    DoorProfile(String id,String name,Type type,boolean confirmation,boolean biometric,
                String entity,String contact,String lock,String availability) {
        this.id=Objects.requireNonNull(id);this.name=Objects.requireNonNull(name).trim();
        if(this.name.isEmpty()||this.name.length()>80)throw new IllegalArgumentException("Invalid name");
        this.type=Objects.requireNonNull(type);this.confirmation=confirmation;this.biometric=biometric;
        this.entity=validate(entity,type.domain());this.contactEntity=validate(contact,"binary_sensor");
        this.lockEntity=validate(lock,"lock");this.availabilityEntity=validate(availability,"binary_sensor");
    }
    private static String validate(String s,String domain){
        if(s==null||s.isEmpty())return "";
        if(!HaEntity.validId(s,domain))throw new IllegalArgumentException("Invalid entity domain");
        return s;
    }
    static DoorProfile create(String name,Type type,boolean confirmation,boolean biometric){
        return new DoorProfile(UUID.randomUUID().toString(),name,type,confirmation,biometric);
    }
    DoorProfile edit(String name,Type type,boolean confirmation,boolean biometric){
        return new DoorProfile(id,name,type,confirmation,biometric);
    }
    static DoorProfile live(String id,String name,Type type,boolean confirmation,String entity,String contact,String lock,String availability){
        if(!HaEntity.validId(entity,type.domain()))throw new IllegalArgumentException("Invalid action entity");
        return live(id,name,type,confirmation,false,entity,contact,lock,availability);
    }
    static DoorProfile live(String id,String name,Type type,boolean confirmation,boolean biometric,String entity,String contact,String lock,String availability){
        if(!HaEntity.validId(entity,type.domain()))throw new IllegalArgumentException("Invalid action entity");
        return new DoorProfile(id==null?UUID.randomUUID().toString():id,name,type,confirmation,biometric,entity,contact,lock,availability);
    }
}

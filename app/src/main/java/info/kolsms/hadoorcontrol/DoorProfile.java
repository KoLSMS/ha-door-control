package info.kolsms.hadoorcontrol;
import java.util.Objects;
import java.util.UUID;

/** Device-independent model. No credentials or real entity identifiers in demo data. */
final class DoorProfile {
    enum Type { BUTTON, LOCK, SWITCH, SCRIPT, COVER }
    final String id;
    final String name;
    final Type type;
    final boolean confirmation;
    final boolean biometric;
    DoorProfile(String id, String name, Type type, boolean confirmation, boolean biometric) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name).trim();
        if (this.name.isEmpty() || this.name.length() > 80) throw new IllegalArgumentException("Invalid name");
        this.type = Objects.requireNonNull(type);
        this.confirmation = confirmation;
        this.biometric = biometric;
    }
    static DoorProfile create(String name, Type type, boolean confirmation, boolean biometric) {
        return new DoorProfile(UUID.randomUUID().toString(), name, type, confirmation, biometric);
    }
    DoorProfile edit(String name, Type type, boolean confirmation, boolean biometric) {
        return new DoorProfile(id, name, type, confirmation, biometric);
    }
}

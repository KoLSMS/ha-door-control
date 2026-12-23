package info.kolsms.hadoorcontrol;

/** An unconfigured home never exposes demo profiles or a live action. */
enum AccessMode {
    UNCONFIGURED, LIVE, DEMO;
    static AccessMode resolve(boolean demoSelected, boolean connected) {
        return demoSelected ? DEMO : connected ? LIVE : UNCONFIGURED;
    }
    DoorList profiles(DoorList live, DoorList demo) {
        switch(this) {
            case LIVE: return java.util.Objects.requireNonNull(live);
            case DEMO: return java.util.Objects.requireNonNull(demo);
            default: return new DoorList();
        }
    }
}

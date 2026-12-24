package info.kolsms.hadoorcontrol;

/** Interprets reported states for display only; never authorizes commands. */
enum AccessStatus {
    AVAILABLE, UNAVAILABLE, UNKNOWN, OPEN, CLOSED, LOCKED, UNLOCKED,
    JAMMED, OPENING, CLOSING, LOCKING, UNLOCKING;

    boolean positive(){return this==AVAILABLE||this==CLOSED||this==LOCKED;}
    boolean error(){return this==UNAVAILABLE||this==JAMMED;}
    private static AccessStatus missing(HaEntity e){
        if(e==null||e.state==null||e.state.isEmpty()||"unknown".equals(e.state))return UNKNOWN;
        if("unavailable".equals(e.state))return UNAVAILABLE;
        return null;
    }
    static AccessStatus device(HaEntity e,DoorProfile.Type type){
        AccessStatus missing=missing(e);
        // A button may legitimately have no last-pressed timestamp.
        if(e!=null&&"unknown".equals(e.state)&&type==DoorProfile.Type.BUTTON)return AVAILABLE;
        return missing==null?AVAILABLE:missing;
    }
    static AccessStatus contact(HaEntity e){
        AccessStatus missing=missing(e);if(missing!=null)return missing;
        return "on".equals(e.state)?OPEN:"off".equals(e.state)?CLOSED:UNKNOWN;
    }
    static AccessStatus availability(HaEntity e){
        AccessStatus missing=missing(e);if(missing!=null)return missing;
        return "on".equals(e.state)?AVAILABLE:"off".equals(e.state)?UNAVAILABLE:UNKNOWN;
    }
    static AccessStatus lock(HaEntity e){
        AccessStatus missing=missing(e);if(missing!=null)return missing;
        switch(e.state){
            case "locked":return LOCKED;case "unlocked":return UNLOCKED;case "jammed":return JAMMED;
            case "open":return OPEN;case "opening":return OPENING;case "locking":return LOCKING;
            case "unlocking":return UNLOCKING;default:return UNKNOWN;
        }
    }
    static AccessStatus cover(HaEntity e){
        AccessStatus missing=missing(e);if(missing!=null)return missing;
        switch(e.state){
            case "open":return OPEN;case "closed":return CLOSED;
            case "opening":return OPENING;case "closing":return CLOSING;default:return UNKNOWN;
        }
    }
}

package info.kolsms.hadoorcontrol;

/** Interprets reported states consistently for display and availability preflight. */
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
        if(e!=null&&"unknown".equals(e.state)&&(type==DoorProfile.Type.BUTTON||type==DoorProfile.Type.INPUT_BUTTON))return AVAILABLE;
        return missing==null?AVAILABLE:missing;
    }
    static AccessStatus contact(HaEntity e){return contact(e,false);}
    static AccessStatus contact(HaEntity e,boolean inverted){
        AccessStatus missing=missing(e);if(missing!=null)return missing;
        return "on".equals(e.state)?(inverted?CLOSED:OPEN):"off".equals(e.state)?(inverted?OPEN:CLOSED):UNKNOWN;
    }
    static AccessStatus availability(HaEntity e){return availability(e,false);}
    static AccessStatus availability(HaEntity e,boolean inverted){
        AccessStatus missing=missing(e);if(missing!=null)return missing;
        return availabilityReported(e.state,inverted);
    }
    static AccessStatus availabilityReported(String state,boolean inverted){
        if("unavailable".equals(state))return UNAVAILABLE;
        return "on".equals(state)?(inverted?UNAVAILABLE:AVAILABLE):"off".equals(state)?(inverted?AVAILABLE:UNAVAILABLE):UNKNOWN;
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

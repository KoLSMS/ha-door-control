package info.kolsms.hadoorcontrol;

/** Closed action allowlist; never accepts a caller-provided service or path. */
enum DoorAction {
    PRESS(DoorProfile.Type.BUTTON,"press"),
    PRESS_HELPER(DoorProfile.Type.INPUT_BUTTON,"press"),
    OPEN_LOCK(DoorProfile.Type.LOCK,"open"),
    UNLOCK(DoorProfile.Type.LOCK,"unlock"),
    LOCK(DoorProfile.Type.LOCK,"lock"),
    SWITCH_ON(DoorProfile.Type.SWITCH,"turn_on"),
    SCRIPT_RUN(DoorProfile.Type.SCRIPT,"turn_on"),
    OPEN_COVER(DoorProfile.Type.COVER,"open_cover"),
    CLOSE_COVER(DoorProfile.Type.COVER,"close_cover"),
    STOP_COVER(DoorProfile.Type.COVER,"stop_cover");

    final DoorProfile.Type type;
    private final String service;
    DoorAction(DoorProfile.Type type,String service){this.type=type;this.service=service;}
    String path(DoorProfile p){
        if(p.type!=type||!HaEntity.validId(p.entity,type.domain()))throw new IllegalArgumentException("Invalid action target");
        return "/api/services/"+type.domain()+"/"+service;
    }
    boolean supports(String state,int features){
        if(state==null||state.isEmpty()||"unavailable".equals(state))return false;
        // Buttons can legitimately be unknown until their first press.
        if("unknown".equals(state)&&type!=DoorProfile.Type.BUTTON&&type!=DoorProfile.Type.INPUT_BUTTON)return false;
        if(type==DoorProfile.Type.LOCK&&("locking".equals(state)||"unlocking".equals(state)||"opening".equals(state)||"jammed".equals(state)))return false;
        if(this==OPEN_LOCK)return (features&1)!=0;
        if(this==OPEN_COVER)return (features&1)!=0;
        if(this==CLOSE_COVER)return (features&2)!=0;
        if(this==STOP_COVER)return (features&8)!=0;
        if(this==SCRIPT_RUN&&"on".equals(state))return false;
        return true;
    }
}

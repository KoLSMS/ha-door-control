package info.kolsms.hadoorcontrol;

final class AccessIcons {
    static int icon(DoorProfile p){return icon(p.icon,p.type);}
    static int icon(DoorProfile.Icon icon,DoorProfile.Type type){
        switch(icon){
            case DOOR:return R.drawable.door;case APARTMENT:return R.drawable.apartment;
            case GARAGE:return R.drawable.ic_garage;case GATE:return R.drawable.ic_gate;
            case LOCK:return R.drawable.ic_lock;case KEY:return R.drawable.ic_key;
            default:return type==DoorProfile.Type.LOCK?R.drawable.apartment:type==DoorProfile.Type.COVER?R.drawable.ic_garage:R.drawable.door;
        }
    }
}

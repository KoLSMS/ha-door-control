package info.kolsms.hadoorcontrol;

public final class DoorListTest {
    private static void check(boolean c){if(!c)throw new AssertionError();}
    public static void main(String[] args) {
        DoorList list=new DoorList();
        DoorProfile a=DoorProfile.create("A",DoorProfile.Type.BUTTON,true,false);
        DoorProfile b=DoorProfile.create("B",DoorProfile.Type.LOCK,true,false);
        list.add(a);list.add(b);check(list.all().size()==2);
        list.move(b.id,-1);check(list.all().get(0).id.equals(b.id));
        list.move(b.id,-1);check(list.all().get(0).id.equals(b.id));
        list.update(a.edit("Updated",DoorProfile.Type.SCRIPT,false,false));check(list.all().get(1).name.equals("Updated"));
        list.remove(a.id);check(list.all().size()==1);
        try{list.add(b);throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{DoorProfile.create(" ",DoorProfile.Type.BUTTON,true,false);throw new AssertionError();}catch(IllegalArgumentException expected){}
        DoorProfile live=DoorProfile.live(null,"Test",DoorProfile.Type.LOCK,true,"lock.demo","binary_sensor.demo","lock.demo","binary_sensor.online");
        check(live.entity.equals("lock.demo"));
        try{DoorProfile.live(null,"Test",DoorProfile.Type.LOCK,true,"button.demo","","","");throw new AssertionError();}catch(IllegalArgumentException expected){}
        DoorList demo=new DoorList();demo.add(a);
        DoorList configured=new DoorList();configured.add(live);
        check(AccessMode.resolve(false,false)==AccessMode.UNCONFIGURED);
        check(AccessMode.resolve(false,false).profiles(null,demo).all().isEmpty());
        check(AccessMode.resolve(false,true).profiles(configured,demo).all().get(0)==live);
        check(AccessMode.resolve(true,false).profiles(null,demo).all().get(0)==a);
        check(AccessMode.resolve(true,true).profiles(configured,demo).all().get(0)==a);
        check(AccessMode.resolve(false,true).profiles(configured,demo).all().size()==1);
        check(HaCredentials.securityPage(" https://example.invalid:8123/ ").equals("https://example.invalid:8123/profile/security"));
        check(HaCredentials.securityPage("https://[::1]:8123").equals("https://[::1]:8123/profile/security"));
        for(String url:new String[]{"","http://example.invalid","https://user@example.invalid","https://example.invalid/path","https://example.invalid?token=secret","https://example.invalid#secret","javascript:alert(1)","https://example.invalid:0","https://example.invalid:65536"}){
            try{HaCredentials.securityPage(url);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
        String fake="abcdefghijklmnopqrstuvwxyz1234567890";
        check(new HaCredentials("https://example.invalid:8123/",fake).origin.equals("https://example.invalid:8123"));
        for(String url:new String[]{"http://example.invalid","https://user@example.invalid","https://example.invalid/api","https://example.invalid?x=1","https://example.invalid#x"}){
            try{new HaCredentials(url,fake);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
        try{new HaCredentials("https://example.invalid",fake+"\r\n");throw new AssertionError();}catch(IllegalArgumentException expected){}
        check(DoorAction.OPEN_LOCK.path(live).equals("/api/services/lock/open"));
        check(DoorAction.UNLOCK.path(live).equals("/api/services/lock/unlock"));
        check(!DoorAction.OPEN_LOCK.supports("locked",0));
        check(DoorAction.OPEN_LOCK.supports("locked",1));
        check(!DoorAction.OPEN_LOCK.supports("jammed",1));
        check(DoorAction.PRESS.supports("unknown",0));
        check(!DoorAction.PRESS.supports("unavailable",0));
        check(!DoorAction.CLOSE_COVER.supports("open",1));
        try{DoorAction.PRESS.path(live);throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{DoorAction.PRESS.path(a);throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("DoorList and security model tests passed");
    }
}

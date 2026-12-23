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
        System.out.println("DoorList tests passed");
    }
}

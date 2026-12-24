package info.kolsms.hadoorcontrol;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class DoorList {
    private final ArrayList<DoorProfile> profiles = new ArrayList<>();
    List<DoorProfile> all() { return Collections.unmodifiableList(new ArrayList<>(profiles)); }
    void add(DoorProfile p) {
        if (index(p.id) >= 0) throw new IllegalArgumentException("Duplicate ID");
        profiles.add(p);
    }
    void update(DoorProfile p) { int i=index(p.id); if(i<0) throw new IllegalArgumentException("Unknown ID"); profiles.set(i,p); }
    void remove(String id) { int i=index(id); if(i>=0) profiles.remove(i); }
    void move(String id, int delta) {
        int i=index(id), j=i+delta;
        if(i>=0 && j>=0 && j<profiles.size()) Collections.swap(profiles,i,j);
    }
    boolean reorder(String source,String target) {
        int i=index(source),j=index(target);
        if(i<0||j<0||i==j)return false;
        DoorProfile item=profiles.remove(i);profiles.add(j,item);return true;
    }
    private int index(String id) {
        for(int i=0;i<profiles.size();i++) if(profiles.get(i).id.equals(id)) return i;
        return -1;
    }
}

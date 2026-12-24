package info.kolsms.hadoorcontrol;

import java.util.*;

/** One pending UI delivery per live connection; latest state wins for each watched entity. */
final class LiveUpdateQueue {
    static final class Batch{
        final List<HaEntity> snapshot;
        final Map<String,HaEntity> changes;
        final boolean disconnected;
        Batch(List<HaEntity> s,Map<String,HaEntity> c,boolean d){snapshot=s;changes=c;disconnected=d;}
    }
    private List<HaEntity> snapshot;
    private final Map<String,HaEntity> changes=new LinkedHashMap<>();
    private boolean scheduled,disconnected;
    private boolean schedule(){
        if(scheduled)return false;
        scheduled=true;return true;
    }
    synchronized boolean snapshot(List<HaEntity> entities){
        if(disconnected)return false;
        snapshot=new ArrayList<>(entities);changes.clear();return schedule();
    }
    synchronized boolean changed(String id,HaEntity state){
        if(disconnected)return false;
        changes.put(id,state);return schedule();
    }
    synchronized boolean disconnect(){
        if(disconnected)return false;
        disconnected=true;return schedule();
    }
    synchronized Batch drain(){
        Batch result=new Batch(snapshot,new LinkedHashMap<>(changes),disconnected);
        snapshot=null;changes.clear();scheduled=false;
        return result;
    }
}

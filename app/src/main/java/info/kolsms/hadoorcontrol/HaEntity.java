package info.kolsms.hadoorcontrol;
final class HaEntity {
    final String id, name, state;
    final int features;
    HaEntity(String id,String name,String state){
        this(id,name,state,0);
    }
    HaEntity(String id,String name,String state,int features){
        this.id=id;this.name=name==null||name.isEmpty()?id:name;this.state=state;this.features=features;
    }
    static boolean validId(String id,String domain) {
        return id!=null && id.matches("[a-z0-9_]+\\.[a-z0-9_]+") && id.startsWith(domain+".");
    }
    static boolean supported(String id) {
        for(String d:new String[]{"button","lock","switch","script","cover","binary_sensor"})
            if(validId(id,d)) return true;
        return false;
    }
    boolean is(String domain){return validId(id,domain);}
    boolean unavailable(){return "unknown".equals(state)||"unavailable".equals(state)||state.isEmpty();}
}

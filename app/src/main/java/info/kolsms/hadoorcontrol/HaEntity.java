package info.kolsms.hadoorcontrol;
final class HaEntity {
    final String id, name, state, deviceClass, unit;
    final int features;
    HaEntity(String id,String name,String state){
        this(id,name,state,0);
    }
    HaEntity(String id,String name,String state,int features){
        this(id,name,state,features,"","");
    }
    HaEntity(String id,String name,String state,int features,String deviceClass,String unit){
        this.id=id;this.name=name==null||name.isEmpty()?id:name;this.state=state;this.features=features;
        this.deviceClass=deviceClass==null?"":deviceClass;this.unit=unit==null?"":unit;
    }
    static boolean validId(String id,String domain) {
        return id!=null && id.matches("[a-z0-9_]+\\.[a-z0-9_]+") && id.startsWith(domain+".");
    }
    static boolean supported(String id) {
        for(String d:new String[]{"button","input_button","lock","switch","script","cover","binary_sensor","sensor"})
            if(validId(id,d)) return true;
        return false;
    }
    boolean is(String domain){return validId(id,domain);}
    boolean percentageSensor(){return is("sensor")&&"%".equals(unit);}
    Double batteryPercent(){
        if(!percentageSensor()||state==null)return null;
        try{if(!state.matches("[0-9]+(?:\\.[0-9]+)?"))return null;double p=Double.parseDouble(state);return Double.isFinite(p)&&p>=0&&p<=100?p:null;}catch(NumberFormatException e){return null;}
    }
    boolean unavailable(){return "unknown".equals(state)||"unavailable".equals(state)||state.isEmpty();}
}

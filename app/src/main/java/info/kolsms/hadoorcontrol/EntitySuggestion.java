package info.kolsms.hadoorcontrol;

/** Conservative, local hints based on the common object-ID prefix and sensor class.
 * Never selects an entity; users must inspect and confirm every binding.
 */
final class EntitySuggestion {
    enum Role { CONTACT, LOCK, AVAILABILITY, BATTERY }
    static boolean likely(String selected,HaEntity e,Role role){
        if(selected==null||selected.isEmpty()||e==null||selected.equals(e.id)||!selected.contains("."))return false;
        switch(role){
            case CONTACT:
                if(!e.is("binary_sensor")||!java.util.Arrays.asList("door","garage_door","opening","window").contains(e.deviceClass))return false;break;
            case LOCK:if(!e.is("lock"))return false;break;
            case AVAILABILITY:if(!e.is("binary_sensor")||!"connectivity".equals(e.deviceClass))return false;break;
            case BATTERY:if(!e.percentageSensor()||!"battery".equals(e.deviceClass))return false;break;
        }
        String[] a=selected.substring(selected.indexOf('.')+1).split("_"),b=e.id.substring(e.id.indexOf('.')+1).split("_");
        int count=0;while(count<a.length&&count<b.length&&a[count].equals(b[count])&&!a[count].isEmpty())count++;
        return count>=2||(count==1&&a[0].length()>=6);
    }
}

package info.kolsms.hadoorcontrol;

import java.util.ArrayDeque;

/** Only fixed categories and UTC minute numbers can enter or leave this bounded journal. */
final class DiagnosticHistory {
    enum Code { LIVE_LOST, LIVE_RETRY_LIMIT, READ_AUTH, READ_TLS, READ_NETWORK, READ_REDIRECT,
        READ_RESPONSE, READ_TOO_LARGE, COMMAND_ERROR, STORAGE_ERROR, UPDATE_ERROR, APP_CRASH }
    static final int LIMIT=50;
    private static ArrayDeque<String> validated(String stored){
        ArrayDeque<String> result=new ArrayDeque<>();
        if(stored==null||stored.length()>10000)return result;
        for(String row:stored.split("\n")){
            String[] parts=row.split(" ",-1);
            if(parts.length!=2||!parts[0].matches("[0-9]{1,12}"))continue;
            try{Code.valueOf(parts[1]);}catch(IllegalArgumentException ex){continue;}
            if(result.size()==LIMIT)result.removeFirst();
            result.add(row);
        }
        return result;
    }
    static String sanitize(String stored){return String.join("\n",validated(stored));}
    static String append(String stored,Code code,long minute){
        ArrayDeque<String> result=validated(stored);
        if(result.size()==LIMIT)result.removeFirst();
        result.add(Math.max(0,minute)+" "+code.name());
        return sanitize(String.join("\n",result));
    }
}

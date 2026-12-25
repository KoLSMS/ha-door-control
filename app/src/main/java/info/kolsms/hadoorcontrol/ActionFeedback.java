package info.kolsms.hadoorcontrol;

/** UI feedback only: an acknowledged command is not proof of physical movement. */
final class ActionFeedback {
    static final long ACKNOWLEDGEMENT_MS=3000;
    enum Kind { PENDING, ACKNOWLEDGED, WARNING }
    private String message="";
    private Kind kind=Kind.WARNING;
    private long expiresAt;

    void set(String message,Kind kind,long now){
        this.message=message;
        this.kind=kind;
        expiresAt=kind==Kind.ACKNOWLEDGED&&!message.isEmpty()?now+ACKNOWLEDGEMENT_MS:0;
    }
    void clear(){set("",Kind.WARNING,0);}
    String message(){return message;}
    Kind kind(){return kind;}
    boolean expire(long now){
        if(expiresAt==0||now<expiresAt)return false;
        clear();
        return true;
    }
}

package info.kolsms.hadoorcontrol;

/** Finite backoff per foreground session; short successful connections do not reset it. */
final class LiveReconnectPolicy {
    private static final long[] DELAYS={2000,5000,15000,30000,60000};
    private int attempts;
    long nextDelay(){return attempts<DELAYS.length?DELAYS[attempts++]:-1;}
    void reset(){attempts=0;}
}

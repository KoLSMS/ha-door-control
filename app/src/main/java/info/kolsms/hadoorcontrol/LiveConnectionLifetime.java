package info.kolsms.hadoorcontrol;

import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.Executor;

/** Cancels a live transport without performing socket I/O on the Android UI thread. */
final class LiveConnectionLifetime {
    private final Executor closer;
    private volatile boolean closed;
    private Closeable transport;

    LiveConnectionLifetime(Executor closer){this.closer=closer;}
    boolean isClosed(){return closed;}

    // Only the connection worker attaches a transport. A racing close must not leak it.
    synchronized boolean attach(Closeable value){
        if(closed){closeQuietly(value);return false;}
        transport=value;return true;
    }
    void close(){
        final Closeable value;
        synchronized(this){
            if(closed)return;
            closed=true;value=transport;transport=null;
        }
        // Close the underlying TCP socket, not SSLSocket.close() on the UI thread.
        if(value!=null)closer.execute(()->closeQuietly(value));
    }
    static void closeQuietly(Closeable value){
        if(value!=null)try{value.close();}catch(IOException|RuntimeException ignored){}
    }
}

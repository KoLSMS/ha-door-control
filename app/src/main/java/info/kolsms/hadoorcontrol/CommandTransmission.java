package info.kolsms.hadoorcontrol;

import java.io.IOException;
import java.io.OutputStream;
import java.util.function.BooleanSupplier;

/** Last authorization check immediately before writing the body of the single request. */
final class CommandTransmission {
    interface StreamFactory { OutputStream open() throws IOException; }
    static boolean write(StreamFactory factory,byte[] body,BooleanSupplier allowed)throws IOException{
        if(!allowed.getAsBoolean())return false;
        OutputStream stream=factory.open();
        // On cancellation the connection owner disconnects without writing or completing the body.
        if(!allowed.getAsBoolean())return false;
        try(OutputStream out=stream){out.write(body);}
        return true;
    }
}

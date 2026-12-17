package dev.sensei.config;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Refuses to run in unsafe configurations. v1 is a single-user, loopback-only application:
 * exposing it to a network (especially in FULL mode, where Claude can run commands) is blocked.
 *
 * @author ricardogtx
 */
@Component
public class StartupGuards {

    private static final Logger log = LoggerFactory.getLogger(StartupGuards.class);

    private final SenseiProperties properties;
    private final String serverAddress;

    public StartupGuards(SenseiProperties properties, @Value("${server.address:}") String serverAddress) {
        this.properties = properties;
        this.serverAddress = serverAddress;
    }

    @EventListener(ApplicationStartedEvent.class)
    public void check() {
        verify(properties, serverAddress);
        log.info("sensei running in {} mode, listening on loopback only", properties.mode());
    }

    static void verify(SenseiProperties properties, String serverAddress) {
        boolean loopback = isLoopback(serverAddress);
        if (!loopback && properties.mode() == SenseiProperties.Mode.FULL) {
            throw new IllegalStateException("FULL mode only runs on a loopback address (server.address=127.0.0.1).");
        }
        if (!loopback && !properties.allowRemote()) {
            throw new IllegalStateException("server.address must be a loopback address (127.0.0.1 or ::1).");
        }
    }

    static boolean isLoopback(String address) {
        if (address == null || address.isBlank()) {
            return false; // unset = all interfaces
        }
        try {
            return InetAddress.getByName(address).isLoopbackAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}

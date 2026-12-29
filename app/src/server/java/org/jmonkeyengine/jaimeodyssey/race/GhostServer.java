package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.network.ConnectionListener;
import com.jme3.network.HostedConnection;
import com.jme3.network.Message;
import com.jme3.network.Network;
import com.jme3.network.Server;
import com.jme3.network.message.ClientRegistrationMessage;
import com.jme3.network.serializing.Serializer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Relays the newest pose of nearby players. The race simulation stays entirely local.
 */
public final class GhostServer implements ConnectionListener {
    private static final long EXPIRY = TimeUnit.SECONDS.toNanos(2);
    private static final Set<String> ORIGINS = Set.of("https://rblb.it", "https://riccardobl.github.io",
            "https://jmonkeyengine.org", "https://www.jmonkeyengine.org", "https://jmonkeyengine.github.io");
    private final Map<Integer, Rider> riders = new HashMap<>();

    private GhostServer() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Server server = Network.createServer(GhostFrame.GAME, GhostFrame.VERSION, GhostFrame.PORT,
                GhostFrame.PORT);
        Serializer.registerClass(GhostFrame.class);
        GhostServer relay = new GhostServer();
        server.setWebSocketPort(GhostFrame.PORT + 1);
        server.setConnectionLimit(64);
        server.setWebSocketOriginFilter(GhostServer::acceptsOrigin);
        server.setWebSocketMessageFilter(GhostServer::acceptsMessage);
        server.addConnectionListener(relay);
        server.addMessageListener(relay::receive, GhostFrame.class);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::close, "Stop relay"));
        System.out.println("Jaime Odyssey relay ready on WebSocket port " + server.getWebSocketPort());
        while (server.isRunning()) {
            Thread.sleep(200);
            relay.publish(System.nanoTime());
        }
    }

    private static boolean acceptsOrigin(String origin) {
        return ORIGINS.contains(origin) || origin.matches("http://(localhost|127[.]0[.]0[.]1):[0-9]+");
    }

    private static boolean acceptsMessage(ByteBuffer body) {
        short id = body.getShort();
        if (id == ClientRegistrationMessage.SERIALIZER_ID) {
            // Non-null marker, short UTF-8 game name, temporary ID and protocol version.
            return body.remaining() == 15 + GhostFrame.GAME.length() && body.get() == 1 && body.get() == 1
                    && body.get() == GhostFrame.GAME.length();
        }
        // Only accept the fixed-size field serializer payload, with no nested objects.
        return id == GhostFrame.TYPE && body.remaining() == 26 && body.get() == 1;
    }

    @Override
    public synchronized void connectionAdded(Server server, HostedConnection connection) {
        riders.put(connection.getId(), new Rider(connection));
    }

    @Override
    public synchronized void connectionRemoved(Server server, HostedConnection connection) {
        riders.remove(connection.getId());
    }

    private synchronized void receive(HostedConnection connection, Message message) {
        GhostFrame frame = (GhostFrame) message;
        Rider rider = riders.get(connection.getId());
        long now = System.nanoTime();
        if (rider == null || !frame.valid() || (rider.pose != null
                && (frame.sequence <= rider.pose.sequence || now - rider.received < 50_000_000L))) {
            return;
        }
        frame.player = connection.getId();
        frame.setReliable(false);
        rider.pose = frame;
        rider.received = now;
    }

    private synchronized void publish(long now) {
        List<Rider> active = new ArrayList<>();
        for (Rider rider : riders.values()) {
            if (rider.pose != null && now - rider.received < EXPIRY) {
                active.add(rider);
            }
        }
        for (Rider viewer : active) {
            List<Rider> nearby = new ArrayList<>();
            for (Rider other : active) {
                if (viewer != other && viewer.distanceTo(other) < 100) {
                    nearby.add(other);
                }
            }
            nearby.sort(Comparator.comparingDouble(viewer::distanceTo));
            for (int i = 0; i < Math.min(nearby.size(), GhostFrame.MAX_NEIGHBORS); i++) {
                Rider other = nearby.get(i);
                if (other.received > other.published) {
                    viewer.connection.send(other.pose);
                }
            }
        }
        for (Rider rider : active) {
            rider.published = rider.received;
        }
    }

    private static final class Rider {
        private final HostedConnection connection;
        private GhostFrame pose;
        private long received;
        private long published;

        private Rider(HostedConnection connection) {
            this.connection = connection;
        }

        private float distanceTo(Rider other) {
            return Math.abs(GhostFrame.separation(pose.distance, other.pose.distance));
        }
    }
}

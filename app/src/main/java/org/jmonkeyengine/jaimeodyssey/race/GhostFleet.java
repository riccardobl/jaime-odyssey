package org.jmonkeyengine.jaimeodyssey.race;

import com.jme3.asset.AssetManager;
import com.jme3.network.Client;
import com.jme3.network.ClientStateListener;
import com.jme3.network.Message;
import com.jme3.network.Network;
import com.jme3.scene.Node;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jmonkeyengine.jaimeodyssey.terrain.Coast;

/**
 * Owns one optional network session. Only the render thread touches the scene graph.
 */
final class GhostFleet {
    private static final Logger LOGGER = Logger.getLogger(GhostFleet.class.getName());
    private final Map<Integer, GhostPose> poses = new HashMap<>();
    private final Map<Integer, GhostBoat> visible = new HashMap<>();
    private final ArrayDeque<GhostBoat> pool = new ArrayDeque<>();
    private final AssetManager assets;
    private final Coast coast;
    private final Node root;
    private final String host;
    private Session session;
    private float retry;
    private float sendTime;
    private int sequence;

    GhostFleet(AssetManager assets, Coast coast, Node root, String host) {
        this.assets = assets;
        this.coast = coast;
        this.root = root;
        this.host = host;
    }

    boolean available() {
        return host != null && !host.isEmpty();
    }

    void stop() {
        if (session != null) {
            session.close();
            session = null;
        }
        poses.clear();
        for (GhostBoat boat : visible.values()) {
            boat.hide();
            pool.add(boat);
        }
        visible.clear();
        sendTime = 0;
    }

    void update(float dt, float time, float travel, float lane, float speed, float drift, int paint) {
        if (!available()) {
            return;
        }
        if (session != null && session.done) {
            stop();
            retry = 12;
        }
        if (session == null) {
            retry -= dt;
            if (retry > 0) {
                return;
            }
            session = new Session();
            Thread thread = new Thread(session, "Ghost relay");
            thread.setDaemon(true);
            thread.start();
        }

        Client peer = session.connected;
        sendTime -= dt;
        if (peer != null && sendTime <= 0) {
            sendTime = GhostFrame.PERIOD;
            try {
                peer.send(new GhostFrame(++sequence, travel, lane, speed, drift, paint));
            } catch (RuntimeException error) {
                LOGGER.log(Level.FINE, "Ghost relay disconnected", error);
                session.done = true;
            }
        }
        for (Integer id : session.inbox.keySet()) {
            GhostFrame frame = session.inbox.remove(id);
            if (frame != null) {
                poses.computeIfAbsent(id, (Integer key) -> new GhostPose()).accept(frame);
            }
        }
        Iterator<Map.Entry<Integer, GhostPose>> entries = poses.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<Integer, GhostPose> entry = entries.next();
            GhostPose pose = entry.getValue();
            pose.update(dt);
            float alpha = pose.opacity(travel, lane);
            Integer id = entry.getKey();
            GhostBoat boat = visible.get(id);
            if (pose.expired() || alpha < .01f) {
                if (boat != null) {
                    boat.hide();
                    pool.add(boat);
                    visible.remove(id);
                }
                if (pose.expired()) {
                    entries.remove();
                }
            } else {
                if (boat == null) {
                    if (visible.size() >= GhostFrame.MAX_NEIGHBORS) {
                        continue;
                    }
                    boat = pool.isEmpty() ? new GhostBoat(assets, coast) : pool.removeFirst();
                    visible.put(id, boat);
                    System.out.println("SUNWAKE_GHOST paint=" + pose.paint());
                }
                boat.show(root, pose, pose.travel(travel), time, alpha);
            }
        }
    }

    private final class Session implements Runnable, ClientStateListener {
        private final Map<Integer, GhostFrame> inbox = new ConcurrentHashMap<>();
        private volatile boolean done;
        private volatile Client connected;
        private volatile Client client;

        @Override
        public void run() {
            try {
                Client peer = Network.connectToServer(GhostFrame.GAME, GhostFrame.VERSION, host,
                        GhostFrame.PORT);
                peer.addClientStateListener(this);
                peer.addMessageListener((Client source, Message message) -> {
                    GhostFrame frame = (GhostFrame) message;
                    if (frame.valid() && frame.player != source.getId()) {
                        inbox.put(frame.player, frame);
                    }
                }, GhostFrame.class);
                client = peer;
                peer.start();
                if (done) {
                    close();
                }
            } catch (IOException | RuntimeException error) {
                LOGGER.log(Level.FINE, "Ghost relay unavailable", error);
                done = true;
            }
        }

        @Override
        public void clientConnected(Client source) {
            connected = source;
        }

        @Override
        public void clientDisconnected(Client source, DisconnectInfo info) {
            if (info != null && info.error != null) {
                LOGGER.log(Level.FINE, "Ghost session stopped", info.error);
            }
            done = true;
        }

        private void close() {
            done = true;
            Client peer = client;
            if (peer != null && peer.isStarted()) {
                peer.close();
            }
        }
    }
}

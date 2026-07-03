import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class DiscoveryService {
    private static final int DISCOVERY_PORT = 7777;
    private static final String DISCOVER_MSG = "CHATAPP_DISCOVER";
    private static final String HOST_PREFIX = "CHATAPP_HOST|";

    private volatile boolean running = false;
    private Thread announceThread;
    private final Map<String, Long> lastReplyTo = new ConcurrentHashMap<>();
    private static final long RATE_LIMIT_MS = 1000;

    public static class Host {
        public final String name;
        public final String ip;
        public final int port;

        public Host(String name, String ip, int port) {
            this.name = name;
            this.ip = ip;
            this.port = port;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Host that = (Host) o;
            return ip.equals(that.ip) && port == that.port;
        }

        @Override
        public int hashCode() {
            return ip.hashCode() + port;
        }
    }

    public void startAnnouncing(String deviceName, int tcpPort) {
        running = true;
        announceThread = new Thread(() -> {
            try (DatagramSocket socket = new DatagramSocket(DISCOVERY_PORT)) {
                socket.setBroadcast(true);
                byte[] buffer = new byte[1024];

                while (running) {
                    try {
                        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                        socket.receive(packet);
                        String msg = new String(packet.getData(), 0, packet.getLength()).trim();
                        if (msg.equals(DISCOVER_MSG)) {
                            String senderIp = packet.getAddress().getHostAddress();
                            long now = System.currentTimeMillis();
                            Long last = lastReplyTo.get(senderIp);
                            if (last != null && (now - last) < RATE_LIMIT_MS) continue;
                            lastReplyTo.put(senderIp, now);
                            String reply = HOST_PREFIX + deviceName + "|" + tcpPort;
                            byte[] replyData = reply.getBytes();
                            DatagramPacket replyPacket = new DatagramPacket(
                                replyData, replyData.length, packet.getAddress(), packet.getPort());
                            socket.send(replyPacket);
                        }
                    } catch (SocketException e) { if (!running) break; }
                }
            } catch (Exception e) { e.printStackTrace(); }
        }, "Discovery-Announcer");
        announceThread.setDaemon(true);
        announceThread.start();
    }

    public void discoverHosts(Consumer<Host> onFound, int timeoutMs) {
        Set<String> seen = new HashSet<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(timeoutMs);
            byte[] discoverData = DISCOVER_MSG.getBytes();
            socket.send(new DatagramPacket(discoverData, discoverData.length,
                InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT));

            long endTime = System.currentTimeMillis() + timeoutMs;
            byte[] buffer = new byte[1024];
            while (System.currentTimeMillis() < endTime) {
                try {
                    DatagramPacket response = new DatagramPacket(buffer, buffer.length);
                    socket.receive(response);
                    String msg = new String(response.getData(), 0, response.getLength()).trim();
                    if (msg.startsWith(HOST_PREFIX)) {
                        String[] parts = msg.split("\\|");
                        if (parts.length >= 3) {
                            String key = response.getAddress().getHostAddress() + ":" + parts[2];
                            if (!seen.contains(key)) {
                                seen.add(key);
                                onFound.accept(new Host(parts[1], response.getAddress().getHostAddress(), Integer.parseInt(parts[2])));
                            }
                        }
                    }
                } catch (SocketTimeoutException e) { break; }
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    public void stop() {
        running = false;
        if (announceThread != null) announceThread.interrupt();
    }
}
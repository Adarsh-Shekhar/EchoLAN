import javax.net.ssl.SSLSocket;
import java.io.*;
import java.net.Socket;

public class ConnectionSession {
    private static final int MAX_MESSAGE_SIZE = 4096;
    private static final int SOCKET_TIMEOUT_MS = 30000;

    private final Socket socket;
    private final BufferedReader reader;
    private final PrintWriter writer;
    private volatile MessageListener listener;
    private volatile boolean running = false;
    private Thread readThread;
    private String peerFingerprint;

    public interface MessageListener {
        void onMessage(String message);
        void onDisconnect();
    }

    public ConnectionSession(Socket socket, MessageListener listener) throws IOException {
        this.socket = socket;
        this.socket.setSoTimeout(SOCKET_TIMEOUT_MS);
        this.listener = listener;
        this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.writer = new PrintWriter(socket.getOutputStream(), true);

        if (socket instanceof SSLSocket) {
            SSLSocket ssl = (SSLSocket) socket;
            try {
                peerFingerprint = IdentityManager.computePeerFingerprint(ssl.getSession());
            } catch (Exception e) {
                System.err.println("Failed to get peer fingerprint: " + e.getMessage());
            }
        }
    }

    public void start() {
        running = true;
        readThread = new Thread(this::readLoop, "ConnectionSession-Reader");
        readThread.start();
    }

    public void setListener(MessageListener listener) {
        this.listener = listener;
    }

    public String getPeerFingerprint() {
        return peerFingerprint;
    }

    private void readLoop() {
        try {
            char[] buf = new char[MAX_MESSAGE_SIZE];
            int len;
            StringBuilder sb = new StringBuilder();
            while (running && (len = reader.read(buf, 0, buf.length)) != -1) {
                sb.append(buf, 0, len);
                String data = sb.toString();
                int idx;
                while ((idx = data.indexOf("\n")) != -1) {
                    String line = data.substring(0, idx).trim();
                    data = data.substring(idx + 1);
                    if (line.equals("__EXIT__")) {
                        running = false;
                        break;
                    }
                    if (line.equals("__TYPING__")) {
                        continue;
                    }
                    if (line.length() > MAX_MESSAGE_SIZE) {
                        line = line.substring(0, MAX_MESSAGE_SIZE) + "...";
                    }
                    final String msg = line;
                    if (listener != null) {
                        javax.swing.SwingUtilities.invokeLater(() -> listener.onMessage(msg));
                    }
                }
                sb = new StringBuilder(data);
                if (sb.length() > MAX_MESSAGE_SIZE * 2) {
                    sb = new StringBuilder();
                }
                if (!running) break;
            }
        } catch (java.net.SocketTimeoutException e) {
            System.out.println("Socket timed out");
        } catch (IOException e) {
        } finally {
            running = false;
            if (listener != null) {
                javax.swing.SwingUtilities.invokeLater(() -> listener.onDisconnect());
            }
        }
    }

    public void sendMessage(String message) {
        if (writer != null && !writer.checkError()) {
            String toSend = message.length() > MAX_MESSAGE_SIZE
                ? message.substring(0, MAX_MESSAGE_SIZE)
                : message;
            writer.println(toSend);
        }
    }

    public void sendTyping() {
        if (writer != null && !writer.checkError()) {
            writer.println("__TYPING__");
        }
    }

    public void close() {
        running = false;
        try {
            if (writer != null) {
                writer.println("__EXIT__");
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
        }
        if (readThread != null) {
            readThread.interrupt();
        }
    }

    public boolean isConnected() {
        return running && socket != null && !socket.isClosed();
    }

    public String getRemoteAddress() {
        return socket != null ? socket.getInetAddress().getHostAddress() : "unknown";
    }
}
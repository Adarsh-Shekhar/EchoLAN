import javax.swing.*;
import javax.swing.border.*;
import javax.net.ssl.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public class ChatApp {
    private static final int PORT = 7778;
    private JFrame startFrame;
    private JTextField nameField, ipField;
    private final DiscoveryService discovery = new DiscoveryService();
    private IdentityManager identity;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                Class.forName("com.formdev.flatlaf.FlatLightLaf");
                UIManager.setLookAndFeel("com.formdev.flatlaf.FlatLightLaf");
            } catch (Exception e) {
                try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
            }
            try { new ChatApp().run(); }
            catch (Exception ex) { JOptionPane.showMessageDialog(null, "Error: " + ex.getMessage()); ex.printStackTrace(); }
        });
    }

    private void run() throws Exception {
        identity = new IdentityManager();
        System.out.println("Device fingerprint: " + identity.getDeviceFingerprint());
        showStartScreen();
    }

    private void showStartScreen() {
        startFrame = new JFrame("LAN Chat");
        startFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        startFrame.setSize(450, 420);
        startFrame.setLocationRelativeTo(null);
        startFrame.setResizable(false);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(30, 40, 30, 40));
        p.setBackground(Color.WHITE);

        JLabel title = new JLabel("LAN Chat");
        title.setFont(new Font("Segoe UI", Font.BOLD, 32));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        title.setForeground(new Color(0, 120, 215));
        p.add(title);
        p.add(Box.createVerticalStrut(5));

        JLabel sub = new JLabel("Encrypted peer-to-peer messaging");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);
        sub.setForeground(new Color(100, 100, 100));
        p.add(sub);
        p.add(Box.createVerticalStrut(25));

        JPanel np = new JPanel(new BorderLayout(10, 5));
        np.setOpaque(false);
        np.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        np.setAlignmentX(Component.CENTER_ALIGNMENT);
        np.add(new JLabel("Your Name:"), BorderLayout.WEST);
        nameField = new JTextField("User" + (int)(Math.random() * 1000));
        nameField.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        nameField.setPreferredSize(new Dimension(200, 40));
        np.add(nameField, BorderLayout.CENTER);
        p.add(np);
        p.add(Box.createVerticalStrut(25));

        JButton hostBtn = styledBtn("Host Chat", new Color(0, 120, 215), e -> startHosting());
        hostBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        hostBtn.setMaximumSize(new Dimension(300, 50));
        p.add(hostBtn);
        p.add(Box.createVerticalStrut(12));

        JButton findBtn = styledBtn("Find Chat", new Color(0, 100, 180), e -> showFindDialog());
        findBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        findBtn.setMaximumSize(new Dimension(300, 50));
        p.add(findBtn);
        p.add(Box.createVerticalStrut(18));

        JLabel ml = new JLabel("<html><center>Or enter IP manually:</center></html>");
        ml.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        ml.setAlignmentX(Component.CENTER_ALIGNMENT);
        ml.setForeground(new Color(150, 150, 150));
        p.add(ml);
        p.add(Box.createVerticalStrut(8));

        JPanel ipPanel = new JPanel(new BorderLayout(10, 0));
        ipPanel.setOpaque(false);
        ipPanel.setMaximumSize(new Dimension(300, 40));
        ipPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        ipField = new JTextField();
        ipField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        ipPanel.add(ipField, BorderLayout.CENTER);

        JButton connBtn = new JButton("Connect");
        connBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        connBtn.setBackground(new Color(60, 170, 60));
        connBtn.setForeground(Color.WHITE);
        connBtn.setFocusPainted(false);
        connBtn.setBorderPainted(false);
        connBtn.setPreferredSize(new Dimension(100, 40));
        connBtn.addActionListener(e -> connectManual());
        ipPanel.add(connBtn, BorderLayout.EAST);
        p.add(ipPanel);

        startFrame.setContentPane(p);
        startFrame.setVisible(true);
    }

    private JButton styledBtn(String text, Color color, ActionListener listener) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 16));
        btn.setBackground(color);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.addActionListener(listener);
        btn.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { btn.setBackground(color.darker()); }
            public void mouseExited(MouseEvent e) { btn.setBackground(color); }
        });
        return btn;
    }

    // ====== HOSTING ======

    private void startHosting() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) { JOptionPane.showMessageDialog(startFrame, "Enter your name"); return; }
        startFrame.setVisible(false);

        JFrame waitFrame = new JFrame("Hosting Chat");
        waitFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        waitFrame.setSize(420, 250);
        waitFrame.setLocationRelativeTo(null);
        waitFrame.setResizable(false);

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(30, 30, 30, 30));
        panel.setBackground(Color.WHITE);
        JLabel wl = new JLabel("Waiting for someone to join...");
        wl.setFont(new Font("Segoe UI", Font.PLAIN, 18));
        wl.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(wl);
        panel.add(Box.createVerticalStrut(10));
        JLabel ipL = new JLabel("Your IP: " + getLocalIP() + " | Port: " + PORT);
        ipL.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        ipL.setAlignmentX(Component.CENTER_ALIGNMENT);
        ipL.setForeground(new Color(100, 100, 100));
        panel.add(ipL);
        panel.add(Box.createVerticalStrut(30));
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        cancelBtn.addActionListener(e -> { discovery.stop(); waitFrame.dispose(); startFrame.setVisible(true); });
        panel.add(cancelBtn);
        waitFrame.setContentPane(panel);
        waitFrame.setVisible(true);

        discovery.startAnnouncing(name, PORT);

        Executors.newSingleThreadExecutor().submit(() -> {
            try {
                SSLServerSocket serverSocket = (SSLServerSocket) identity.getSSLContext().getServerSocketFactory().createServerSocket(PORT);
                serverSocket.setNeedClientAuth(false);
                SSLSocket clientSocket = (SSLSocket) serverSocket.accept();
                clientSocket.setUseClientMode(false);
                clientSocket.startHandshake();
                serverSocket.close();
                ConnectionSession session = new ConnectionSession(clientSocket, null);
                String peerFp = session.getPeerFingerprint();
                SwingUtilities.invokeLater(() -> {
                    waitFrame.dispose();
                    if (!doPairing("Peer", peerFp, session)) return;
                    new ChatWindow("LAN Chat - Hosting", session, name, "Peer").setVisible(true);
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    waitFrame.dispose();
                    JOptionPane.showMessageDialog(null, "Error: " + ex.getMessage());
                    startFrame.setVisible(true);
                });
                ex.printStackTrace();
            }
        });
    }

    // ====== FINDING ======

    private void showFindDialog() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) { JOptionPane.showMessageDialog(startFrame, "Enter your name"); return; }
        startFrame.setVisible(false);

        JFrame findFrame = new JFrame("Searching...");
        findFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        findFrame.setSize(450, 480);
        findFrame.setLocationRelativeTo(null);
        findFrame.setResizable(false);
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Color.WHITE);

        JLabel titleLabel = new JLabel("Searching for hosts...", SwingConstants.CENTER);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        titleLabel.setBorder(new EmptyBorder(20, 20, 10, 20));
        panel.add(titleLabel, BorderLayout.NORTH);

        DeviceList devicePanel = new DeviceList();
        panel.add(new JScrollPane(devicePanel), BorderLayout.CENTER);

        JButton connectBtn = new JButton("Connect Selected");
        connectBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        connectBtn.setBackground(new Color(0, 120, 215));
        connectBtn.setForeground(Color.WHITE);
        connectBtn.setFocusPainted(false);
        connectBtn.setBorderPainted(false);
        connectBtn.setEnabled(false);
        devicePanel.onSelect = h -> connectBtn.setEnabled(true);
        connectBtn.addActionListener(ev -> {
            DiscoveryService.Host selected = devicePanel.getSelected();
            if (selected != null) { findFrame.dispose(); connectTo(selected.ip, name); }
        });

        JButton manualBtn = new JButton("Enter IP Manually");
        manualBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        manualBtn.addActionListener(ev -> { findFrame.dispose(); startFrame.setVisible(true); connectManual(); });

        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
        bottomPanel.setOpaque(false);
        bottomPanel.setBorder(new EmptyBorder(10, 20, 20, 20));
        bottomPanel.add(connectBtn); bottomPanel.add(manualBtn);
        panel.add(bottomPanel, BorderLayout.SOUTH);

        findFrame.setContentPane(panel);
        findFrame.setVisible(true);

        Executors.newSingleThreadExecutor().submit(() -> {
            discovery.discoverHosts(host -> {
                SwingUtilities.invokeLater(() -> {
                    devicePanel.addHost(host);
                    titleLabel.setText("Found " + devicePanel.getHostCount() + " host(s)");
                });
            }, 3000);
            SwingUtilities.invokeLater(() -> {
                if (devicePanel.getHostCount() == 0) titleLabel.setText("No hosts found. Enter IP manually.");
            });
        });
    }

    private void connectManual() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) { JOptionPane.showMessageDialog(startFrame, "Enter your name"); return; }
        String ip = ipField.getText().trim();
        if (ip.isEmpty()) { JOptionPane.showMessageDialog(startFrame, "Enter an IP address"); return; }
        startFrame.setVisible(false);
        connectTo(ip, name);
    }

    private void connectTo(String host, String localName) {
        JFrame cf = new JFrame("Connecting...");
        cf.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        cf.setSize(350, 180);
        cf.setLocationRelativeTo(null);
        cf.setResizable(false);
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(40, 40, 40, 40));
        panel.setBackground(Color.WHITE);
        JLabel l = new JLabel("Connecting to " + host + "...");
        l.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        l.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(l);
        panel.add(Box.createVerticalStrut(20));
        JProgressBar pb = new JProgressBar();
        pb.setIndeterminate(true);
        pb.setAlignmentX(Component.CENTER_ALIGNMENT);
        pb.setMaximumSize(new Dimension(250, 10));
        panel.add(pb);
        cf.setContentPane(panel);
        cf.setVisible(true);

        Executors.newSingleThreadExecutor().submit(() -> {
            try {
                SSLSocket socket = (SSLSocket) identity.getSSLContext().getSocketFactory().createSocket(host, PORT);
                socket.setUseClientMode(true);
                socket.startHandshake();
                ConnectionSession session = new ConnectionSession(socket, null);
                String peerFp = session.getPeerFingerprint();
                SwingUtilities.invokeLater(() -> {
                    cf.dispose();
                    if (!doPairing("Host", peerFp, session)) return;
                    new ChatWindow("LAN Chat - Connected", session, localName, "Host").setVisible(true);
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    cf.dispose();
                    JOptionPane.showMessageDialog(null, "Connection failed: " + ex.getMessage());
                    startFrame.setVisible(true);
                });
                ex.printStackTrace();
            }
        });
    }

    // ====== PAIRING ======

    private boolean doPairing(String peerName, String peerFp, ConnectionSession session) {
        if (peerFp == null) return true;
        if (identity.isTrusted(peerName, peerFp)) return true;
        if (identity.hasIdentityChanged(peerName, peerFp)) {
            int ret = JOptionPane.showConfirmDialog(null,
                "WARNING: " + peerName + "'s identity changed!\nConnect anyway?",
                "Security Warning", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (ret != JOptionPane.YES_OPTION) { session.close(); startFrame.setVisible(true); return false; }
            return true;
        }
        PairingDialog dlg = new PairingDialog(null, identity.getDeviceFingerprint(), peerFp, peerName);
        dlg.setVisible(true);
        if (!dlg.confirmed) { session.close(); startFrame.setVisible(true); return false; }
        identity.trustDevice(peerName, peerFp);
        return true;
    }

    // ====== INNER: DeviceList ======

    static class DeviceList extends JPanel {
        final java.util.List<DiscoveryService.Host> hosts = new ArrayList<>();
        final java.util.List<DeviceCard> cards = new ArrayList<>();
        DiscoveryService.Host selected;
        Consumer<DiscoveryService.Host> onSelect;

        DeviceList() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(Color.WHITE);
            setBorder(new EmptyBorder(10, 10, 10, 10));
        }

        void addHost(DiscoveryService.Host host) {
            if (hosts.contains(host)) return;
            hosts.add(host);
            DeviceCard card = new DeviceCard(host);
            cards.add(card);
            refresh();
        }

        DiscoveryService.Host getSelected() { return selected; }
        int getHostCount() { return hosts.size(); }

        private void refresh() {
            removeAll();
            for (DeviceCard c : cards) { add(c); add(Box.createVerticalStrut(8)); }
            revalidate(); repaint();
        }

        class DeviceCard extends JPanel {
            final DiscoveryService.Host host;
            DeviceCard(DiscoveryService.Host host) {
                this.host = host;
                setLayout(new BorderLayout(12, 0));
                setBorder(new CompoundBorder(new LineBorder(new Color(220, 220, 220), 1, true), new EmptyBorder(14, 16, 14, 16)));
                setBackground(Color.WHITE);
                setCursor(new Cursor(Cursor.HAND_CURSOR));
                setMaximumSize(new Dimension(Short.MAX_VALUE, 64));
                JLabel nameLabel = new JLabel(host.name);
                nameLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
                add(nameLabel, BorderLayout.WEST);
                JLabel ipLabel = new JLabel(host.ip);
                ipLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
                ipLabel.setForeground(new Color(120, 120, 120));
                add(ipLabel, BorderLayout.CENTER);
                JLabel signal = new JLabel(">");
                signal.setFont(new Font("Segoe UI", Font.PLAIN, 18));
                signal.setForeground(new Color(0, 120, 215));
                add(signal, BorderLayout.EAST);
                addMouseListener(new MouseAdapter() {
                    public void mouseClicked(MouseEvent e) { select(DeviceCard.this); }
                    public void mouseEntered(MouseEvent e) { if (selected != host) setBackground(new Color(245, 245, 250)); }
                    public void mouseExited(MouseEvent e) { if (selected != host) setBackground(Color.WHITE); }
                });
            }
        }

        private void select(DeviceCard card) {
            for (DeviceCard c : cards) c.setBackground(Color.WHITE);
            card.setBackground(new Color(230, 240, 255));
            selected = card.host;
            if (onSelect != null) onSelect.accept(selected);
        }
    }

    // ====== INNER: PairingDialog ======

    static class PairingDialog extends JDialog {
        private boolean confirmed;

        PairingDialog(JFrame parent, String localFp, String peerFp, String peerName) {
            super(parent, "Pairing Confirmation", true);
            setSize(380, 280);
            setLocationRelativeTo(parent);
            setResizable(false);
            JPanel panel = new JPanel();
            panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
            panel.setBorder(new EmptyBorder(25, 30, 25, 30));
            panel.setBackground(Color.WHITE);

            JLabel title = new JLabel("Verify Identity");
            title.setFont(new Font("Segoe UI", Font.BOLD, 18));
            title.setAlignmentX(Component.CENTER_ALIGNMENT);
            panel.add(title);
            panel.add(Box.createVerticalStrut(15));

            JLabel desc = new JLabel("<html><center>Compare the code with <b>" + peerName + "</b>'s screen.</center></html>");
            desc.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            desc.setAlignmentX(Component.CENTER_ALIGNMENT);
            panel.add(desc);
            panel.add(Box.createVerticalStrut(20));

            JLabel codeLabel = new JLabel(peerFp);
            codeLabel.setFont(new Font("Consolas", Font.BOLD, 28));
            codeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            codeLabel.setForeground(new Color(0, 120, 215));
            panel.add(codeLabel);
            panel.add(Box.createVerticalStrut(10));

            JLabel hint = new JLabel("Your code: " + localFp);
            hint.setFont(new Font("Segoe UI", Font.ITALIC, 11));
            hint.setAlignmentX(Component.CENTER_ALIGNMENT);
            hint.setForeground(new Color(140, 140, 140));
            panel.add(hint);
            panel.add(Box.createVerticalStrut(25));

            JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
            btnPanel.setOpaque(false);
            JButton confirmBtn = new JButton("Looks Good");
            confirmBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
            confirmBtn.setBackground(new Color(0, 180, 0));
            confirmBtn.setForeground(Color.WHITE);
            confirmBtn.setFocusPainted(false);
            confirmBtn.setBorderPainted(false);
            confirmBtn.addActionListener(e -> { confirmed = true; dispose(); });
            btnPanel.add(confirmBtn);
            JButton rejectBtn = new JButton("Don't Match");
            rejectBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
            rejectBtn.setBackground(new Color(200, 0, 0));
            rejectBtn.setForeground(Color.WHITE);
            rejectBtn.setFocusPainted(false);
            rejectBtn.setBorderPainted(false);
            rejectBtn.addActionListener(e -> { confirmed = false; dispose(); });
            btnPanel.add(rejectBtn);
            panel.add(btnPanel);
            getContentPane().add(panel);
        }
    }

    private static String getLocalIP() {
        try { return java.net.InetAddress.getLocalHost().getHostAddress(); } catch (Exception e) { return "unknown"; }
    }
}
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ChatWindow extends JFrame {
    private final ConnectionSession session;
    private final String localName;
    private final String remoteName;

    private final DefaultListModel<Message> messageListModel = new DefaultListModel<>();
    private final JList<Message> messageList = new JList<>(messageListModel);
    private final JTextField inputField = new JTextField();
    private final JButton sendButton = new JButton("Send");
    private final StatusBar statusBar = new StatusBar();
    private final JLabel typingLabel = new JLabel(" ");

    public ChatWindow(String title, ConnectionSession session, String localName, String remoteName) {
        super(title);
        this.session = session;
        this.localName = localName;
        this.remoteName = remoteName;

        session.setListener(new ConnectionSession.MessageListener() {
            public void onMessage(String message) {
                SwingUtilities.invokeLater(() -> addMessage(new Message(remoteName, message, LocalTime.now(), false)));
            }
            public void onDisconnect() {
                SwingUtilities.invokeLater(() -> {
                    statusBar.setConnected(false, "Disconnected");
                    inputField.setEnabled(false);
                    sendButton.setEnabled(false);
                    addSystemMessage(remoteName + " disconnected");
                });
            }
        });

        session.start();
        createGUI();
        setupEvents();
    }

    private void createGUI() {
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(600, 700);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setBorder(new EmptyBorder(15, 15, 5, 15));
        topPanel.setBackground(Color.WHITE);
        JLabel titleLabel = new JLabel("Chat with " + remoteName);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 20));
        titleLabel.setHorizontalAlignment(SwingConstants.CENTER);
        topPanel.add(titleLabel, BorderLayout.CENTER);
        topPanel.add(statusBar, BorderLayout.SOUTH);

        messageList.setCellRenderer(new MessageBubbleRenderer());
        messageList.setBackground(Color.WHITE);
        messageList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        messageList.setFixedCellWidth(540);
        JScrollPane scrollPane = new JScrollPane(messageList);
        scrollPane.setBorder(new EmptyBorder(0, 10, 0, 10));
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        typingLabel.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        typingLabel.setForeground(new Color(120, 120, 120));
        typingLabel.setBorder(new EmptyBorder(5, 15, 5, 15));

        JPanel inputPanel = new JPanel(new BorderLayout(10, 0));
        inputPanel.setBorder(new EmptyBorder(10, 15, 15, 15));
        inputPanel.setBackground(Color.WHITE);
        inputField.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        inputField.setBorder(new CompoundBorder(new LineBorder(new Color(200, 200, 200), 1, true), new EmptyBorder(8, 12, 8, 12)));
        inputField.setPreferredSize(new Dimension(400, 40));
        sendButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        sendButton.setPreferredSize(new Dimension(90, 40));
        sendButton.setBackground(new Color(0, 120, 215));
        sendButton.setForeground(Color.WHITE);
        sendButton.setFocusPainted(false);
        sendButton.setBorder(new EmptyBorder(0, 0, 0, 0));
        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBackground(Color.WHITE);
        bottomPanel.add(typingLabel, BorderLayout.NORTH);
        bottomPanel.add(inputPanel, BorderLayout.CENTER);

        add(topPanel, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);

        statusBar.setConnected(true, "Connected to " + remoteName);
    }

    private void setupEvents() {
        Action sendAction = new AbstractAction() {
            public void actionPerformed(ActionEvent e) { sendMessage(); }
        };
        inputField.addActionListener(sendAction);
        sendButton.addActionListener(sendAction);
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) { session.close(); }
        });
    }

    private void sendMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;
        session.sendMessage(text);
        addMessage(new Message(localName, text, LocalTime.now(), true));
        inputField.setText("");
        inputField.requestFocus();
    }

    private void addMessage(Message msg) {
        messageListModel.addElement(msg);
        if (messageListModel.size() > 0) messageList.ensureIndexIsVisible(messageListModel.size() - 1);
    }

    private void addSystemMessage(String text) {
        messageListModel.addElement(new Message("System", text, LocalTime.now(), false));
        if (messageListModel.size() > 0) messageList.ensureIndexIsVisible(messageListModel.size() - 1);
    }

    public static class Message {
        public final String sender;
        public final String text;
        public final LocalTime time;
        public final boolean outgoing;
        public Message(String sender, String text, LocalTime time, boolean outgoing) {
            this.sender = sender; this.text = text; this.time = time; this.outgoing = outgoing;
        }
    }

    static class StatusBar extends JPanel {
        private final JLabel dot = new JLabel("[+]");
        private final JLabel text = new JLabel("Connected");

        StatusBar() {
            setLayout(new FlowLayout(FlowLayout.CENTER, 6, 4));
            setBorder(new EmptyBorder(4, 10, 4, 10));
            setOpaque(true);
            setBackground(Color.WHITE);
            dot.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            text.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            text.setForeground(new Color(100, 100, 100));
            add(dot); add(text);
            setConnected(true);
        }

        void setConnected(boolean connected) {
            dot.setText(connected ? "[+]" : "[-]");
            dot.setForeground(connected ? new Color(0, 180, 0) : new Color(200, 0, 0));
        }

        void setConnected(boolean connected, String statusText) {
            setConnected(connected);
            text.setText(statusText);
        }
    }

    static class MessageBubbleRenderer extends JPanel implements ListCellRenderer<Message> {
        private final JLabel bubbleLabel = new JLabel();
        private final JLabel timeLabel = new JLabel();
        private final JLabel senderLabel = new JLabel();

        MessageBubbleRenderer() {
            setOpaque(false);
            setLayout(new BorderLayout(5, 2));
            bubbleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            bubbleLabel.setOpaque(true);
            bubbleLabel.setBorder(new EmptyBorder(10, 14, 10, 14));
            timeLabel.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            timeLabel.setForeground(new Color(140, 140, 140));
            senderLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        }

        public Component getListCellRendererComponent(JList<? extends Message> list, Message msg, int index,
                boolean selected, boolean hasFocus) {
            removeAll();
            if (msg.sender.equals("System")) {
                JLabel sysLabel = new JLabel(msg.text);
                sysLabel.setFont(new Font("Segoe UI", Font.ITALIC, 12));
                sysLabel.setForeground(new Color(150, 150, 150));
                sysLabel.setHorizontalAlignment(SwingConstants.CENTER);
                sysLabel.setBorder(new EmptyBorder(5, 10, 5, 10));
                add(sysLabel, BorderLayout.CENTER);
                return this;
            }
            JPanel wrapper = new JPanel();
            wrapper.setOpaque(false);
            wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));
            if (!msg.outgoing) {
                senderLabel.setText(msg.sender);
                senderLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
                wrapper.add(senderLabel);
                wrapper.add(Box.createVerticalStrut(3));
            }
            bubbleLabel.setText("<html><body style='width: 300px'>" + msg.text.replace("\n", "<br>") + "</body></html>");
            Color bubbleColor = msg.outgoing ? new Color(0, 120, 215) : new Color(230, 230, 230);
            bubbleLabel.setBackground(bubbleColor);
            bubbleLabel.setForeground(msg.outgoing ? Color.WHITE : Color.BLACK);
            bubbleLabel.setAlignmentX(msg.outgoing ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);
            wrapper.add(bubbleLabel);
            timeLabel.setText(msg.time.format(DateTimeFormatter.ofPattern("HH:mm")));
            timeLabel.setAlignmentX(msg.outgoing ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);
            wrapper.add(Box.createVerticalStrut(2));
            wrapper.add(timeLabel);
            JPanel container = new JPanel(new BorderLayout());
            container.setOpaque(false);
            String pad = msg.outgoing ? "5, 50, 5, 10" : "5, 10, 5, 50";
            container.setBorder(new EmptyBorder(5, msg.outgoing ? 50 : 10, 5, msg.outgoing ? 10 : 50));
            container.add(wrapper, msg.outgoing ? BorderLayout.EAST : BorderLayout.WEST);
            add(container, BorderLayout.CENTER);
            return this;
        }
    }
}
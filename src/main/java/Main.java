import base.Constants;
import base.Statics;
import base.communication.ComClient;
import base.communication.ComServer;
import base.config.Configuration;
import base.config.DokoConfig;
import base.config.OtherConfig;
import base.config.SkatConfig;
import base.game.BaseServer;
import base.game.Card;
import base.game.NPCClient;
import base.helper.Helper;
import base.helper.Loggers;
import base.interfaces.IClientMessageHandler;
import base.messages.*;
import com.google.gson.*;
import org.slf4j.Logger;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.plaf.FontUIResource;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;


public class Main implements IClientMessageHandler {

    private volatile Logger log;


    private String name;
    private List<String> players = new ArrayList<>();
    private final JList<String> playerList = new JList<>();
    private BaseServer server;
    private BaseClient client = null;
    private JButton start;
    private JButton join;
    private JFrame createJoinFrame;
    private final Configuration config;
    private boolean isAdmin = false;


    private ComClient comClient;
    private final AtomicBoolean clientStarted = new AtomicBoolean(false);
    private JComboBox<Statics.game> gameList;
    private JPanel configPanel;
    private JPanel configPanelPassive;
    private String selectionPlayer = Constants.EMPTY_STRING;
    private JPanel inputs;
    private JPanel rightPanel;
    private JPanel leftPanel;

    public static void main(String[] args) {
        Configuration config = Configuration.fromFile();
        if (args.length > 0) {
            if (args[0].equals("-serverOnly")) {
                new BaseServer(config, new ComServer(config));
            }
        } else {
            new Main(config);
        }
    }


    private void modifyUIManager() {
        UIManager.put("Label.font", new FontUIResource(new Font(Constants.DIALOG, Font.BOLD, config.ui.textsize)));
        UIManager.put("Label.background", Color.BLACK);
        UIManager.put("Label.foreground", Color.WHITE);
        UIManager.put("Button.font", new FontUIResource(new Font(Constants.DIALOG, Font.BOLD, config.ui.textsize)));
        UIManager.put("Button.background", Color.BLACK);
        UIManager.put("Button.foreground", Color.WHITE);
        UIManager.put("TextField.font", new FontUIResource(new Font(Constants.DIALOG, Font.BOLD, config.ui.textsize)));
        UIManager.put("TextField.background", new Color(70, 70, 70));
        UIManager.put("TextField.foreground", Color.WHITE);
        UIManager.put("Panel.background", Color.BLACK);
        UIManager.put("TextArea.font", new FontUIResource(new Font(Constants.DIALOG, Font.BOLD, config.ui.textsize)));
        UIManager.put("TextArea.background", Color.BLACK);
        UIManager.put("TextArea.foreground", Color.WHITE);
        UIManager.put("CheckBox.font", new FontUIResource(new Font(Constants.DIALOG, Font.BOLD, config.ui.textsize)));
        UIManager.put("CheckBox.background", Color.BLACK);
        UIManager.put("CheckBox.foreground", Color.WHITE);
        UIManager.put("ComboBox.font", new FontUIResource(new Font(Constants.DIALOG, Font.BOLD, config.ui.textsize)));
        UIManager.put("ComboBox.background", Color.BLACK);
        UIManager.put("ComboBox.foreground", Color.WHITE);
        UIManager.put("OptionPane.messageForeground", Color.WHITE);
        //This shit does not work for some fucking reason
        UIManager.put("List.font", new FontUIResource(new Font(Constants.DIALOG, Font.BOLD, config.ui.textsize)));
        UIManager.put("List.background", Color.BLACK);
        UIManager.put("List.foreground", Color.WHITE);
        UIManager.put("List.selectionBackground", Color.GREEN);
        UIManager.put("List.selectionForeground", Color.BLUE);
        //

        Toolkit.getDefaultToolkit().setDynamicLayout(false);
    }

    public Main(Configuration config) {
        this.config = config;
        log = Loggers.client(config.connection.name);
        new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    log.warn("Background thread interrupted", e);
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }).start();
        log.info("Loading UI");
        createOrJoin();

    }

    public void createOrJoin() {

        modifyUIManager();
        createJoinFrame = new JFrame();
        JPanel panel = new JPanel(new GridLayout(1, 2));
        leftPanel = new JPanel((new GridLayout(2, 1)));
        rightPanel = new JPanel(new GridLayout(3, 1));


        panel.add(leftPanel);
        inputs = new JPanel(new GridLayout(5, 2));
        leftPanel.add(inputs);
        inputs.add(new JLabel("Spielername"));
        JTextField playername = new JTextField();
        inputs.add(playername);
        inputs.add(new JLabel("Hostname"));
        JTextField hostname = new JTextField();
        inputs.add(hostname);
        inputs.add(new JLabel("Port"));
        JTextField port = new JTextField();
        inputs.add(port);
        JButton create = new JButton("server erstellen");
        join = new JButton("beitreten");
        start = new JButton("start");
        start.setEnabled(false);
        gameList = new JComboBox<>();
        gameList.setModel(new DefaultComboBoxModel<>(Statics.game.values()));

        //This part is only here because the UIManager does not want to accept my settings for JList
        playerList.setBackground(Color.BLACK);
        playerList.setForeground(Color.WHITE);
        playerList.setFont(playerList.getFont().deriveFont((float) config.ui.textsize));
        playerList.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (isAdmin) {
                    switch (e.getKeyCode()) {
                        case 33://page up
                        case 38://arrow up
                            if (playerList.getSelectedIndex() > 0) {
                                String playerDown = players.get(playerList.getSelectedIndex() - 1);
                                String playerUp = players.get(playerList.getSelectedIndex());
                                players.set(playerList.getSelectedIndex() - 1, playerUp);
                                players.set(playerList.getSelectedIndex(), playerDown);
                                selectionPlayer = playerUp;
                                comClient.queueOut(MessagePlayerList.playerOrderChanged(players));
                            }
                            break;
                        case 34://page down
                        case 40://arrow down
                            if (playerList.getSelectedIndex() < players.size() - 1 && playerList.getSelectedIndex() > -1) {
                                String playerDown = players.get(playerList.getSelectedIndex() + 1);
                                String playerUp = players.get(playerList.getSelectedIndex());
                                players.set(playerList.getSelectedIndex() + 1, playerUp);
                                players.set(playerList.getSelectedIndex(), playerDown);
                                selectionPlayer = playerUp;
                                comClient.queueOut(MessagePlayerList.playerOrderChanged(players));
                            }
                            break;
                    }
                }
            }
        });




        rightPanel.add(playerList);
        panel.add(rightPanel);
        configPanelPassive = new JPanel(new GridLayout(1, 2));
        rightPanel.add(configPanelPassive);
        inputs.add(create);
        inputs.add(join);


        playername.setText(config.connection.name);
        hostname.setText(config.connection.server);
        port.setText(String.valueOf(config.connection.port));

        create.addActionListener(e -> {
            if (clientStarted.get()) {
                return;
            }
            isAdmin = true;
            name = playername.getText();
            log = Loggers.client(name);
            config.connection.name = name;
            config.connection.server = hostname.getText();
            config.connection.port = Integer.parseInt(port.getText());
            if (!playername.getText().trim().equals(Constants.EMPTY_STRING) && !port.getText().trim().equals(Constants.EMPTY_STRING)) {
                if (!clientStarted.compareAndSet(false, true)) {
                    return;
                }
                create.setEnabled(false);
                join.setEnabled(false);
                server = new BaseServer(config, new ComServer(config));
                int nmbRetries = 15;
                for (int i = 0; !server.comServer.listening && i < nmbRetries; i++) {
                    log.info("not listening");
                    try {
                        i++;
                        Thread.sleep(200);
                    } catch (InterruptedException interruptedException) {
                        log.error("Interrupted while waiting for server", interruptedException);
                    }
                }
                if (server.comServer.listening) {
                    comClient = new ComClient(config, this);
                } else {
                    clientStarted.set(false);
                    create.setEnabled(true);
                    join.setEnabled(true);
                }
            }
        });


        join.addActionListener(e -> {
            if (playername.getText().trim().equals(Constants.EMPTY_STRING)
                    || !clientStarted.compareAndSet(false, true)) {
                return;
            }
            join.setEnabled(false);
            create.setEnabled(false);
            name = playername.getText();
            new Thread(() -> {
                name = playername.getText().trim();
                if (!name.equals(Constants.EMPTY_STRING)) {
                    log = Loggers.client(name);
                    config.connection.name = name;
                    config.connection.server = hostname.getText();
                    config.connection.port = Integer.parseInt(port.getText());
                    comClient = new ComClient(config, this);
                    log.info(Constants.VERBINDE);
                    int dots = 0;
                    long time = System.currentTimeMillis() + 5000;
                    while (comClient.wait.get() && System.currentTimeMillis() < time) {
                        if (dots > 3) {
                            dots = 0;
                        }
                        StringBuilder text = new StringBuilder(Constants.VERBINDE);
                        for (int i = 0; i < dots; i++) {
                            text.append(".");
                        }
                        join.setText(text.toString());
                        try {
                            Thread.sleep(300);
                            dots++;
                        } catch (InterruptedException interruptedException) {
                            log.error("Interrupted while waiting for connection", interruptedException);
                        }
                    }
                    if (comClient.socketNotNull()) {
                        join.setText(Constants.VERBUNDEN);
                        log.info(Constants.VERBUNDEN);
                        create.setEnabled(false);
                    } else {
                        join.setText("verbinde...");
                        log.info("connection retry continues in background");
                    }
                }
            }).start();
        });


        start.addActionListener(e -> startGameServer((Statics.game) Objects.requireNonNull(gameList.getSelectedItem())));
        createJoinFrame.pack();
        createJoinFrame.add(panel);
        createJoinFrame.setVisible(true);
        createJoinFrame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        createJoinFrame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        log.info("Creating Cards");
        createRawCardMaps();
    }

    private void createAdminLobbyMenu(JPanel inputs, JPanel rightPanel) {
        isAdmin = true;

        JPanel npcPanel = new JPanel(new GridLayout(5, 2));
        JPanel npcPanel2 = new JPanel(new GridLayout(1, 2));
        npcPanel2.add(new JLabel("NPC Name:"));
        JTextField npcName = new JTextField();
        npcPanel.add(new JLabel());
        npcPanel2.add(npcName);
        npcPanel.add(npcPanel2);
        JButton addNPC = new JButton("neuer Spieler");
        npcPanel.add(addNPC);
        addNPC.addActionListener(e -> addNPC(npcName.getText()));
        leftPanel.add(npcPanel);

        inputs.add(gameList);
        inputs.add(start);
        createConfigPanel();
        rightPanel.add(configPanel);
        gameList.setSelectedItem(Statics.game.valueOf(config.other.lastGame));
        playerList.addListSelectionListener(p -> comClient.queueOut(new MessageSetStartPlayer(playerList.getSelectedIndex())));
        setConfigMenu();
    }


    private void addNPC(String npcName) {
        if(npcName!=null && !npcName.equals(Constants.EMPTY_STRING)) {
            new NPCClient(config, npcName);
        }
    }

    private void startGameServer(Statics.game game) {
        comClient.queueOut(new MessageStartGame(game.name()));
    }


    public void handleInput(Message message) {
        switch (message.getCommand()) {
            case MessagePlayerList.IN_LOBBY:
            case MessagePlayerList.CHANGE_ORDER:
                handlePlayersInLobby(message);
                break;
            case MessageStartGame.COMMAND:
                handleStart(message);
                break;
            case MessageGetVersion.COMMAND:
                handleGetVersion(message);
                break;
            case MessageConfiguration.COMMAND:
                handleConfiguration(message);
                break;
        }
        log.info("handled message: {}", message.getCommand());
    }

    private void handleConfiguration(Message message) {
        MessageConfiguration messageConfiguration = new MessageConfiguration(message);
        config.skat = messageConfiguration.getSkatConfig();
        config.doko = messageConfiguration.getDokoConfig();
        config.other = messageConfiguration.getOtherConfig();
        configPanelPassive.removeAll();
        configPanelPassive.add(new JTextArea(Helper.removeJsonChars(config.other.toPrettyJson())));
        if (config.other.lastGame.equals(Statics.game.SKAT.name())) {
            configPanelPassive.add(new JTextArea(Helper.removeJsonChars(config.skat.toPrettyJson())));
        } else {
            configPanelPassive.add(new JTextArea(Helper.removeJsonChars(config.doko.toPrettyJson())));
        }
        configPanelPassive.revalidate();
        configPanelPassive.repaint();
    }


    private void handleGetVersion(Message message) {
        try {
            MessageGetVersion messageGetVersion = new MessageGetVersion(message);
            if (!Statics.VERSION.equals(messageGetVersion.getVersion())) {
                JOptionPane.showMessageDialog(createJoinFrame,
                        "Version(Server): " + messageGetVersion.getVersion() + Constants.NEWLINE +
                                "Version(lokal): " + Statics.VERSION);
            }
        } catch (Exception ex) {
            log.error("Failed to handle message", ex);
        }
    }


    private void handlePlayersInLobby(Message message) {
        try {
            log.info("draw playerlist");
            MessagePlayerList messagePlayersInLobby = new MessagePlayerList(message);
            players = messagePlayersInLobby.getPlayerNamesList();
            if (players.size() == 1) {
                createAdminLobbyMenu(inputs, rightPanel);
            }
            playerList.removeAll();
            DefaultListModel<String> model = new DefaultListModel<>();
            model.addAll(players);
            playerList.setModel(model);
            if (!selectionPlayer.equals(Constants.EMPTY_STRING)) {
                playerList.setSelectedValue(selectionPlayer, true);
            }
            if (!players.isEmpty()) {
                start.setEnabled(true);
            }
            join.setEnabled(false);
            join.setText(Constants.VERBUNDEN);
        } catch (Exception ex) {
            log.error("Failed to connect to server", ex);
        }

    }


    private void handleStart(Message message) {
        try {
            MessageStartGame messageStartGame = new MessageStartGame(message);
            if (client == null || client.mainFrame == null) {
                while (!ready) {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        log.warn("Interrupted while waiting for cards to load", e);
                        Thread.currentThread().interrupt();
                        return;
                    }

                }

                config.other.lastGame = messageStartGame.getGame().name();
                config.saveConfig();
                switch (messageStartGame.getGame()) {
                    case DOKO:
                        client = new DokoClient(comClient, players, config);
                        break;
                    case SKAT:
                        client = new SkatClient(comClient, players, config);
                        break;
                }
                client.setRawCards(rawIcons, rawImages);
                comClient.setClient(client);
                client.createUI(
                        createJoinFrame.getExtendedState(),
                        createJoinFrame.getX(),
                        createJoinFrame.getY(),
                        createJoinFrame.getSize());
                new Thread(() -> {
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException e) {
                        log.warn("Interrupted before closing lobby frame", e);
                        Thread.currentThread().interrupt();
                        return;
                    }
                    createJoinFrame.setVisible(false);
                    createJoinFrame.dispose();
                    log.info("disposed of lobby frame");
                }).start();
            }
        } catch (Exception ex) {
            log.error("Failed to create UI", ex);
        }
    }


    final HashMap<String, BufferedImage> rawImages = new HashMap<>();
    final HashMap<String, ImageIcon> rawIcons = new HashMap<>();
    boolean ready;

    public void createRawCardMaps() {
        new Thread(() -> {
            Card.UNIQUE_CARDS.forEach(s -> {
                String path = new File(System.getProperty(Constants.USER_DIRECTORY) + File.separator + Constants.RESOURCES + File.separator + s + ".png").getAbsolutePath();
                try {
                    rawImages.put(s, ImageIO.read(new File(path)));
                    rawIcons.put(s, new ImageIcon(ImageIO.read(new File(path))));
                } catch (Exception ex) {
                    log.error(Constants.FAILED_TO_LOAD_CARD_IMAGE, ex);
                }
            });
            ready = true;
            log.info("Cards created");
        }).start();
    }

    public void createConfigPanel() {
        configPanel = new JPanel(new GridLayout(1, 2));
        gameList.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                setConfigMenu();
            }
        });


    }

    private void setConfigMenu() {
        configPanel.removeAll();
        config.other.lastGame = Objects.requireNonNull(gameList.getSelectedItem()).toString();
        configPanel.add(createOtherConfigPanel(config.other));
        switch ((Statics.game) Objects.requireNonNull(gameList.getSelectedItem())) {
            case DOKO:
                configPanel.add(createDokoConfigPanel(config.doko));
                break;
            case SKAT:
                configPanel.add(createSkatConfigPanel(config.skat));
                break;
        }
        comClient.queueOut(new MessageConfiguration(config));
        configPanel.revalidate();
        configPanel.repaint();
    }

    private Component createSkatConfigPanel(SkatConfig skat) {
        JPanel panel = new JPanel();
        Gson gson = new GsonBuilder().create();
        JsonObject jObject = gson.toJsonTree(skat).getAsJsonObject();
        panel.add(createConfigPanelFromJson(Constants.SKAT, jObject));
        return panel;
    }

    private JPanel createDokoConfigPanel(DokoConfig doko) {
        JPanel panel = new JPanel();
        Gson gson = new GsonBuilder().create();
        JsonObject jObject = gson.toJsonTree(doko).getAsJsonObject();
        panel.add(createConfigPanelFromJson(Constants.DOKO, jObject));
        return panel;
    }

    private JPanel createOtherConfigPanel(OtherConfig other) {
        JPanel panel = new JPanel();
        Gson gson = new GsonBuilder().create();
        JsonObject jObject = gson.toJsonTree(other).getAsJsonObject();
        panel.add(createConfigPanelFromJson(Constants.OTHER, jObject));
        return panel;
    }

    private JComponent createConfigPanelFromJson(String name, JsonElement element) {

        if (element.isJsonPrimitive()) {
            JsonPrimitive p = element.getAsJsonPrimitive();
            if (p.isBoolean()) {
                JCheckBox cb = new JCheckBox(name, p.getAsBoolean());
                cb.addActionListener(e -> {
                    createConfigFromJPanel();
                    comClient.queueOut(new MessageConfiguration(config));
                });
                return cb;
            } else if (p.isNumber()) {
                JPanel pan = new JPanel(new GridLayout(1, 2));
                pan.add(new JLabel(name));
                JTextField textField = new JTextField(p.getAsNumber().toString());
                textField.addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusLost(FocusEvent e) {
                        createConfigFromJPanel();
                    }
                });
                pan.add(textField);
                return pan;
            } else if (p.isString()) {
                JPanel pan = new JPanel(new GridLayout(1, 2));
                pan.add(new JLabel(name));
                JTextField textField = new JTextField(p.getAsString());
                textField.addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusLost(FocusEvent e) {
                        createConfigFromJPanel();
                    }
                });
                pan.add(textField);
                return pan;
            }
        } else if (element.isJsonObject()) {
            JsonObject o = element.getAsJsonObject();
            JPanel panel = new JPanel();
            BoxLayout b = new BoxLayout(panel, BoxLayout.PAGE_AXIS);
            panel.setLayout(b);
            panel.add(new JLabel(name));
            for (String s : o.keySet()) {
                JsonElement e = o.get(s);
                panel.add(createConfigPanelFromJson(s, e));
            }
            return panel;
        } else if (element.isJsonArray()) {
            JsonArray a = element.getAsJsonArray();
            JPanel pan = new JPanel(new GridLayout(1, 2));
            pan.add(new JLabel(name));
            JTextArea textArea = new JTextArea();
            textArea.setBackground(Color.DARK_GRAY);
            textArea.addFocusListener(new FocusAdapter() {
                @Override
                public void focusLost(FocusEvent e) {
                    createConfigFromJPanel();
                }
            });
            a.forEach(v -> textArea.append(String.format("%s\n", v.getAsString())));
            pan.add(textArea);
            return pan;

        }
        return new JPanel();
    }

    private void createConfigFromJPanel() {
        for (Component comp : configPanel.getComponents()) {
            JsonObject jsonObject = getElementFromComponent((JComponent) comp).getAsJsonObject();
            if (jsonObject.has(Constants.DOKO)) {
                config.doko = new GsonBuilder().create().fromJson(jsonObject.getAsJsonObject(Constants.DOKO), DokoConfig.class);
            }
            if (jsonObject.has(Constants.SKAT)) {
                config.skat = new GsonBuilder().create().fromJson(jsonObject.getAsJsonObject(Constants.SKAT), SkatConfig.class);
            }
            if (jsonObject.has(Constants.OTHER)) {
                config.other = new GsonBuilder().create().fromJson(jsonObject.getAsJsonObject((Constants.OTHER)), OtherConfig.class);
            }
            config.saveConfig();
        }
    }

    private JsonElement getElementFromComponent(JComponent component) {
        JsonElement element;
        JsonObject jsonObject = new JsonObject();
        for (Component component1 : component.getComponents()) {
            if (component1 instanceof JCheckBox) {
                JCheckBox checkBox = (JCheckBox) component1;
                jsonObject.add(checkBox.getText(), new JsonPrimitive(checkBox.isSelected()));
            } else if (component1 instanceof JPanel) {
                JPanel panel = (JPanel) component1;
                if (panel.getComponents().length == 2
                        && panel.getComponents()[0] instanceof JLabel
                        && panel.getComponents()[1] instanceof JTextField) {
                    jsonObject.add(((JLabel) panel.getComponents()[0]).getText(),
                            new JsonPrimitive(((JTextField) panel.getComponents()[1]).getText()));
                } else if (panel.getComponents().length == 2
                        && panel.getComponents()[0] instanceof JLabel
                        && panel.getComponents()[1] instanceof JTextArea) {
                    JsonArray array = new JsonArray();
                    String[] splits = ((JTextArea) panel.getComponents()[1]).getText().split(Constants.NEWLINE);
                    for (String s : splits) {
                        array.add(s);
                    }
                    jsonObject.add(((JLabel) panel.getComponent(0)).getText(), array);
                } else {
                    jsonObject.add(
                            ((JLabel) panel.getComponent(0)).getText(),
                            getElementFromComponent(panel));
                }
            }
        }
        element = jsonObject;

        return element;
    }

}

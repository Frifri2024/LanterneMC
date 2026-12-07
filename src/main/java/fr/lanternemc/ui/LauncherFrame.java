package fr.lanternemc.ui;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.LanterneMC;
import fr.lanternemc.auth.Account;
import fr.lanternemc.auth.OfflineAuth;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.config.Settings;
import fr.lanternemc.game.LaunchService;
import fr.lanternemc.game.Version;
import fr.lanternemc.game.VersionManifest;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.instance.InstanceManager;
import fr.lanternemc.skin.SkinManager;
import fr.lanternemc.ui.components.*;
import fr.lanternemc.ui.dialogs.NewInstanceDialog;
import fr.lanternemc.discord.DiscordPresence;
import fr.lanternemc.ui.dialogs.ModsDialog;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Fenêtre principale. */
public class LauncherFrame extends JFrame {

    private final Settings settings = Settings.load();
    private final LogWindow logWindow = new LogWindow();
    private final LaunchService launchService;

    private List<Version> versions = List.of();
    private Instance selected;
    private boolean running;

    private final SkinPreview skinPreview = new SkinPreview();
    private final JTextField pseudoField = new JTextField(settings.pseudo);
    private final JPanel instancesGrid = Components.transparent(new GridLayout(0, 3, 12, 12));
    private final List<InstanceTile> tiles = new ArrayList<>();
    private final JLabel welcomeLabel = Components.label("", 26, Font.BOLD, Color.WHITE);
    private final JLabel selectedLabel = Components.label("Aucune instance", 18, Font.BOLD, Color.WHITE);
    private final JSlider ramSlider;
    private final JLabel ramLabel = Components.label("", 14, Font.BOLD, Color.WHITE);
    private final JButton playButton = Components.primaryButton("JOUER");
    private final JLabel statusLabel = Components.label("Prêt", 13, Font.PLAIN, Theme.TEXT_DIM);
    private final JProgressBar progressBar = new JProgressBar(0, 1000);

    public LauncherFrame() {
        super(LanterneMC.NAME);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 680);
        setMinimumSize(new Dimension(980, 600));
        setLocationRelativeTo(null);
        Image logo = Theme.logo();
        if (logo != null) setIconImage(logo);

        int maxRam = totalRamMb();
        ramSlider = new JSlider(1024, maxRam, Math.min(Math.max(settings.defaultRamMb, 1024), maxRam));
        launchService = new LaunchService((label, done, total) -> SwingUtilities.invokeLater(() ->
                setStatus(label + "  " + done + "/" + total, (int) (1000L * done / total))));

        buildUi();
        skinPreview.setSkin(SkinManager.load());
        refreshInstances();
        loadVersions();
        DiscordPresence.showLauncher();
    }

    // =================================================================== Interface

    private void buildUi() {
        BackgroundPanel root = new BackgroundPanel();
        root.setLayout(new BorderLayout(22, 22));
        root.setBorder(BorderFactory.createEmptyBorder(26, 30, 26, 30));
        setContentPane(root);

        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildSkinCard(), BorderLayout.WEST);
        root.add(buildInstancesPanel(), BorderLayout.CENTER);
        root.add(buildBottomCard(), BorderLayout.SOUTH);
    }

    private JComponent buildHeader() {
        JPanel titles = Components.transparent(null);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(Components.label("LANTERNEMC", 34, Font.BOLD, Color.WHITE));
        JLabel subtitle = Components.label("Minecraft Java Edition  ·  mode hors-ligne", 14, Font.PLAIN, Theme.TEXT_DIM);
        subtitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 24));
        titles.add(subtitle);

        JPanel brand = Components.transparent(new FlowLayout(FlowLayout.LEFT, 14, 0));
        Image logo = Theme.logo();
        if (logo != null) brand.add(new JLabel(new ImageIcon(logo.getScaledInstance(64, 64, Image.SCALE_SMOOTH))));
        brand.add(titles);

        JButton folderButton = Components.ghostButton("Dossier du launcher");
        folderButton.addActionListener(e -> openFolder(LauncherPaths.ROOT));
        JButton logsButton = Components.ghostButton("Logs");
        logsButton.addActionListener(e -> logWindow.setVisible(true));

        JPanel buttons = Components.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.add(folderButton);
        buttons.add(logsButton);

        JPanel header = Components.transparent(new BorderLayout());
        header.add(brand, BorderLayout.WEST);
        header.add(buttons, BorderLayout.EAST);
        return header;
    }

    private JComponent buildSkinCard() {
        Card card = new Card(new BorderLayout(0, 14));
        card.setPreferredSize(new Dimension(270, 0));
        card.add(Components.sectionTitle("TON PERSONNAGE"), BorderLayout.NORTH);
        card.add(skinPreview, BorderLayout.CENTER);

        pseudoField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Pseudo");
        pseudoField.putClientProperty(FlatClientProperties.STYLE, "font: +3; margin: 6,10,6,10");
        Components.onTextChange(pseudoField, this::updateWelcome);

        JButton fileButton = new JButton("Fichier .png");
        fileButton.putClientProperty(FlatClientProperties.STYLE, "margin: 4,4,4,4");
        fileButton.addActionListener(e -> chooseSkinFile());
        JButton playerButton = new JButton("D'un joueur");
        playerButton.putClientProperty(FlatClientProperties.STYLE, "margin: 4,4,4,4");
        playerButton.setToolTipText("Copier le skin d'un joueur premium à partir de son pseudo");
        playerButton.addActionListener(e -> copySkinFromPlayer());
        JButton removeButton = Components.ghostButton("Retirer le skin");
        removeButton.addActionListener(e -> removeSkin());

        JPanel skinButtons = Components.transparent(new GridLayout(1, 2, 8, 0));
        skinButtons.add(fileButton);
        skinButtons.add(playerButton);

        JPanel controls = Components.transparent(new GridLayout(0, 1, 0, 8));
        controls.add(pseudoField);
        controls.add(skinButtons);
        controls.add(removeButton);
        card.add(controls, BorderLayout.SOUTH);
        return card;
    }

    private JComponent buildInstancesPanel() {
        JButton newButton = Components.primaryButton("+  Nouvelle instance");
        newButton.putClientProperty(FlatClientProperties.STYLE, Theme.PRIMARY_BUTTON + "; font: bold +1; margin: 6,14,6,14");
        newButton.addActionListener(e -> createInstance());

        JPanel titleRow = Components.transparent(new BorderLayout());
        titleRow.add(welcomeLabel, BorderLayout.WEST);
        titleRow.add(newButton, BorderLayout.EAST);

        JPanel top = Components.transparent(new BorderLayout(0, 14));
        top.add(titleRow, BorderLayout.NORTH);
        top.add(Components.sectionTitle("MES INSTANCES"), BorderLayout.SOUTH);
        updateWelcome();

        JPanel gridHolder = Components.transparent(new BorderLayout());
        gridHolder.add(instancesGrid, BorderLayout.NORTH);   // les tuiles gardent leur hauteur
        JScrollPane scroll = new JScrollPane(gridHolder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        JPanel panel = Components.transparent(new BorderLayout(0, 12));
        panel.add(top, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JComponent buildBottomCard() {
        Card card = new Card(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;

        c.gridx = 0; c.gridy = 0; c.weightx = 1;
        card.add(Components.sectionTitle("INSTANCE"), c);
        c.gridy = 1;
        card.add(selectedLabel, c);

        ramSlider.setOpaque(false);
        ramSlider.setMinorTickSpacing(512);
        ramSlider.setSnapToTicks(true);
        ramSlider.addChangeListener(e -> onRamChanged());
        updateRamLabel();
        JPanel ramRow = Components.transparent(new BorderLayout(10, 0));
        ramRow.add(ramSlider, BorderLayout.CENTER);
        ramRow.add(ramLabel, BorderLayout.EAST);

        c.gridx = 1; c.gridy = 0; c.weightx = 0.8;
        card.add(Components.sectionTitle("MÉMOIRE"), c);
        c.gridy = 1;
        card.add(ramRow, c);

        progressBar.setForeground(Theme.GREEN);
        progressBar.setPreferredSize(new Dimension(10, 6));
        JPanel progressRow = Components.transparent(new BorderLayout(0, 6));
        progressRow.add(statusLabel, BorderLayout.NORTH);
        progressRow.add(progressBar, BorderLayout.CENTER);

        c.gridx = 0; c.gridy = 2; c.gridwidth = 2; c.insets = new Insets(14, 6, 2, 6);
        card.add(progressRow, c);

        playButton.putClientProperty(FlatClientProperties.STYLE, Theme.PRIMARY_BUTTON + "; arc: 18; font: bold +10");
        playButton.setPreferredSize(new Dimension(230, 90));
        playButton.addActionListener(e -> play(selected));

        c.gridx = 2; c.gridy = 0; c.gridheight = 3; c.gridwidth = 1; c.weightx = 0;
        c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(4, 18, 4, 4);
        card.add(playButton, c);
        return card;
    }

    private void updateWelcome() {
        String pseudo = pseudoField.getText().trim();
        welcomeLabel.setText(pseudo.isEmpty() ? "Bienvenue !" : "Salut, " + pseudo + " !");
    }

    private void updateRamLabel() {
        ramLabel.setText(String.format("%.1f Go", ramSlider.getValue() / 1024.0));
    }

    private void onRamChanged() {
        updateRamLabel();
        if (selected != null && !ramSlider.getValueIsAdjusting()) {
            selected.ramMb = ramSlider.getValue();
            saveInstance(selected);
        }
    }

    private void setStatus(String text, int progress) {
        statusLabel.setText(text);
        progressBar.setValue(progress);
    }

    private void updatePlayButton() {
        playButton.setEnabled(selected != null && !running && !versions.isEmpty());
    }

    // =================================================================== Instances

    private void refreshInstances() {
        List<Instance> instances = InstanceManager.list();
        instancesGrid.removeAll();
        tiles.clear();

        if (instances.isEmpty()) {
            instancesGrid.add(Components.label("Aucune instance : clique sur « + Nouvelle instance ».",
                    14, Font.PLAIN, Theme.TEXT_DIM));
        }
        Instance toSelect = instances.isEmpty() ? null : instances.get(0);
        for (Instance instance : instances) {
            InstanceTile tile = new InstanceTile(instance, this::select, this::play, buildMenu(instance));
            tiles.add(tile);
            instancesGrid.add(tile);
            if (instance.folderName().equals(settings.lastInstance)) toSelect = instance;
        }
        select(toSelect);
        instancesGrid.revalidate();
        instancesGrid.repaint();
    }

    private void select(Instance instance) {
        selected = instance;
        for (InstanceTile tile : tiles) tile.setSelected(tile.instance() == instance);
        if (instance == null) {
            selectedLabel.setText("Aucune instance");
        } else {
            selectedLabel.setText(instance.name + "   ·   " + instance.displayVersion());
            ramSlider.setValue(Math.min(instance.ramMb, ramSlider.getMaximum()));
            settings.lastInstance = instance.folderName();
            settings.save();
        }
        updatePlayButton();
    }

    private JPopupMenu buildMenu(Instance instance) {
        JPopupMenu menu = new JPopupMenu();
        addMenuItem(menu, "Jouer", () -> play(instance));
        if (instance.loader != null && instance.loader.modrinthId != null) {
            addMenuItem(menu, "Mods…", () -> new ModsDialog(this, instance).setVisible(true));
        }
        addMenuItem(menu, "Ouvrir le dossier", () -> openFolder(instance.gameDir()));
        addMenuItem(menu, "Renommer", () -> renameInstance(instance));
        menu.addSeparator();
        addMenuItem(menu, "Supprimer", () -> deleteInstance(instance));
        return menu;
    }

    private static void addMenuItem(JPopupMenu menu, String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> action.run());
        menu.add(item);
    }

    private void createInstance() {
        if (versions.isEmpty()) {
            JOptionPane.showMessageDialog(this, "La liste des versions n'est pas encore chargée");
            return;
        }
        Instance created = new NewInstanceDialog(this, versions, settings).showDialog();
        if (created != null) {
            settings.lastInstance = created.folderName();
            refreshInstances();
        }
    }

    private void renameInstance(Instance instance) {
        Object name = JOptionPane.showInputDialog(this, "Nouveau nom :", "Renommer",
                JOptionPane.PLAIN_MESSAGE, null, null, instance.name);
        if (name == null || name.toString().isBlank()) return;
        instance.name = name.toString().trim();
        saveInstance(instance);
        refreshInstances();
    }

    private void deleteInstance(Instance instance) {
        int answer = JOptionPane.showConfirmDialog(this,
                "Supprimer « " + instance.name + " » ?\nSes mondes, captures et options seront supprimés définitivement.",
                "Supprimer l'instance", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) return;
        try {
            InstanceManager.delete(instance);
        } catch (Exception e) {
            showError("Suppression impossible", e);
        }
        refreshInstances();
    }

    private void saveInstance(Instance instance) {
        try {
            InstanceManager.save(instance);
        } catch (Exception e) {
            System.out.println("Impossible d'enregistrer l'instance : " + e.getMessage());
        }
    }

    // =================================================================== Skin

    private void chooseSkinFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Skin Minecraft (*.png)", "png"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            SkinManager.importFile(chooser.getSelectedFile());
            skinPreview.setSkin(SkinManager.load());
        } catch (Exception e) {
            showError("Skin invalide", e);
        }
    }

    private void copySkinFromPlayer() {
        String input = JOptionPane.showInputDialog(this, "Pseudo du joueur premium dont tu veux le skin :",
                "Copier un skin", JOptionPane.QUESTION_MESSAGE);
        if (input == null || input.isBlank()) return;
        String name = input.trim();
        setStatus("Récupération du skin de " + name + "...", 0);
        runInBackground(() -> SkinManager.importFromPlayer(name), () -> {
            skinPreview.setSkin(SkinManager.load());
            setStatus("Skin de " + name + " récupéré", 0);
        }, "Impossible de récupérer le skin");
    }

    private void removeSkin() {
        try {
            SkinManager.remove();
            skinPreview.setSkin(null);
        } catch (Exception e) {
            showError("Erreur", e);
        }
    }

    // =================================================================== Versions & lancement

    private void loadVersions() {
        setStatus("Chargement des versions...", 0);
        new SwingWorker<List<Version>, Void>() {
            @Override
            protected List<Version> doInBackground() throws Exception {
                return VersionManifest.fetch();
            }

            @Override
            protected void done() {
                try {
                    versions = get();
                    setStatus("Prêt", 0);
                } catch (Exception e) {
                    showError("Impossible de charger les versions", e);
                }
                updatePlayButton();
            }
        }.execute();
    }

    private Version findVersion(String id) {
        return versions.stream().filter(v -> v.id().equals(id)).findFirst().orElse(null);
    }

    private void play(Instance instance) {
        if (instance == null || running) return;
        select(instance);

        String pseudo = pseudoField.getText().trim();
        if (!OfflineAuth.isValidUsername(pseudo)) {
            JOptionPane.showMessageDialog(this, "Pseudo invalide (3 à 16 caractères : lettres, chiffres, _)");
            return;
        }
        Version version = findVersion(instance.versionId);
        if (version == null) {
            JOptionPane.showMessageDialog(this, "Version " + instance.versionId + " introuvable (connexion Internet ?)");
            return;
        }

        settings.pseudo = pseudo;
        settings.save();
        instance.lastPlayed = System.currentTimeMillis();
        saveInstance(instance);
        Account account = OfflineAuth.login(pseudo);

        running = true;
        updatePlayButton();
        playButton.setText("LANCEMENT...");
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                Process game = launchService.launch(instance, version, account);
                DiscordPresence.showPlaying(instance.name, instance.versionId);

                SwingUtilities.invokeLater(() -> {
                    setStatus(instance.name + " est lancée. Bon jeu !", 1000);
                    playButton.setText("EN JEU");
                });
                return game.waitFor();
            }

            @Override
            protected void done() {
                running = false;
                DiscordPresence.showLauncher();
                playButton.setText("JOUER");
                try {
                    System.out.println("Minecraft s'est fermé (code " + get() + ")");
                    setStatus("Prêt", 0);
                } catch (Exception e) {
                    showError("Le lancement a échoué", e);
                }
                refreshInstances();
            }
        }.execute();
    }

    // =================================================================== Outils

    @FunctionalInterface
    private interface Task {
        void run() throws Exception;
    }

    /** Exécute task en arrière-plan, puis onSuccess dans l'interface (ou affiche l'erreur). */
    private void runInBackground(Task task, Runnable onSuccess, String errorTitle) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                task.run();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    onSuccess.run();
                } catch (Exception e) {
                    showError(errorTitle, e);
                }
            }
        }.execute();
    }

    private void openFolder(Path folder) {
        try {
            Files.createDirectories(folder);
            Desktop.getDesktop().open(folder.toFile());
        } catch (Exception e) {
            showError("Impossible d'ouvrir le dossier", e);
        }
    }

    private void showError(String title, Exception e) {
        Throwable cause = e;
        while (cause.getCause() != null) cause = cause.getCause();
        setStatus("Erreur : " + cause.getMessage(), 0);
        System.out.println(title + " : " + cause);
        JOptionPane.showMessageDialog(this, cause.getMessage(), title, JOptionPane.ERROR_MESSAGE);
    }

    private static int totalRamMb() {
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        return (int) (os.getTotalMemorySize() / 1024 / 1024);
    }
}
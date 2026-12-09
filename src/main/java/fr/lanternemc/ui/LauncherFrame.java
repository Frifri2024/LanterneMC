package fr.lanternemc.ui;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.LanterneMC;
import fr.lanternemc.auth.Account;
import fr.lanternemc.auth.OfflineAuth;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.config.Settings;
import fr.lanternemc.discord.DiscordPresence;
import fr.lanternemc.game.LaunchService;
import fr.lanternemc.game.Version;
import fr.lanternemc.game.VersionManifest;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.instance.InstanceManager;
import fr.lanternemc.loader.ModLoader;
import fr.lanternemc.skin.SkinManager;
import fr.lanternemc.ui.components.*;
import fr.lanternemc.ui.dialogs.ModsDialog;
import fr.lanternemc.ui.dialogs.NewInstanceDialog;
import fr.lanternemc.ui.dialogs.ExportDialog;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Fenêtre principale.
 *
 *  ┌──────────────┬──────────────────────────────────────────┐
 *  │  Logo        │  Salut, Pseudo !                         │
 *  │  Profil      │  ┌────────────────────────────────────┐  │
 *  │              │  │  Bannière de l'instance  [ JOUER ] │  │
 *  │  Instances   │  └────────────────────────────────────┘  │
 *  │  ...         │  ┌─ Personnage ──────┐ ┌─ Réglages ───┐  │
 *  │  Dossier Logs│  └───────────────────┘ └──────────────┘  │
 *  └──────────────┴──────────────────────────────────────────┘
 */
public class LauncherFrame extends JFrame {

    private static final SimpleDateFormat DATE = new SimpleDateFormat("dd/MM/yyyy");

    private final Settings settings = Settings.load();
    private final LogWindow logWindow = new LogWindow();
    private final LaunchService launchService;

    private List<Version> versions = List.of();
    private Instance selected;
    private boolean running;

    // Barre latérale
    private final Avatar avatar = new Avatar(44);
    private final JTextField pseudoField = new JTextField(settings.pseudo);
    private final JPanel instanceList = Components.transparent(null);
    private final List<InstanceRow> rows = new ArrayList<>();
    private final JLabel instanceCount = Components.label("", 11, Font.BOLD, Theme.TEXT_MUTED);

    // Bannière
    private final JLabel welcomeLabel = Components.label("", 26, Font.BOLD, Theme.TEXT);
    private final HeroPanel hero = new HeroPanel(new BorderLayout());
    private final JPanel chips = Components.transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
    /** Icône de l'instance sélectionnée, dans la bannière (crayon = cliquer pour la changer). */
    private final JComponent heroIcon = new JComponent() {
        private boolean hover;

        {
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (selected == null) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int size = Math.min(getWidth(), getHeight()) - 8;
            g2.setColor(new Color(0, 0, 0, 80));   // petite ombre
            g2.fillRoundRect(0, 2, size + 4, size + 2, 22, 22);
            InstanceCover.paintIcon(g2, selected, 2, 0, size, 20, 8, getFont().deriveFont(Font.BOLD, 34f));
            if (hover) {   // survol : voile sombre + grand crayon
                g2.setColor(new Color(0, 0, 0, 120));
                g2.fillRoundRect(2, 0, size, size, 20, 20);
                Icons.EDIT.of(28, Color.WHITE).paintIcon(this, g2, 2 + (size - 28) / 2, (size - 28) / 2);
            }
            g2.setColor(new Color(255, 255, 255, 40));
            g2.drawRoundRect(2, 0, size - 1, size - 1, 20, 20);

            // Pastille crayon en bas à droite
            int badge = 26, bx = size + 6 - badge, by = size + 6 - badge;
            g2.setColor(new Color(0x12161D));
            g2.fillOval(bx - 2, by - 2, badge + 4, badge + 4);
            g2.setColor(hover ? Theme.GREEN_LIGHT : Theme.GREEN);
            g2.fillOval(bx, by, badge, badge);
            Icons.EDIT.of(14, Color.WHITE).paintIcon(this, g2, bx + (badge - 14) / 2, by + (badge - 14) / 2);
            g2.dispose();
        }
    };
    private final JLabel heroTitle = Components.label("", 40, Font.BOLD, Color.WHITE);
    private final JLabel heroSubtitle = Components.label("", 14, Font.PLAIN, new Color(255, 255, 255, 190));
    private final JLabel statusLabel = Components.label("Prêt", 13, Font.PLAIN, new Color(255, 255, 255, 170));
    private final JProgressBar progressBar = new JProgressBar(0, 1000);
    private final JButton playButton = Components.primaryButton("JOUER");
    private final JButton modsButton = Components.iconButton(Icons.MODS.of(20, Theme.TEXT), "Mods", 52);
    private final JButton folderButton = Components.iconButton(Icons.FOLDER.of(20, Theme.TEXT), "Ouvrir le dossier", 52);
    private final JButton moreButton = Components.iconButton(Icons.MORE.of(20, Theme.TEXT), "Plus d'options", 52);

    // Cartes du bas
    private final SkinPreview skinPreview = new SkinPreview();
    private final JSlider ramSlider;
    private final JLabel ramLabel = Components.label("", 15, Font.BOLD, Theme.TEXT);
    private final JLabel loaderValue = Components.label("—", 13, Font.BOLD, Theme.TEXT);
    private final JLabel createdValue = Components.label("—", 13, Font.BOLD, Theme.TEXT);
    private final JLabel playedValue = Components.label("—", 13, Font.BOLD, Theme.TEXT);

    public LauncherFrame() {
        super(LanterneMC.NAME);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1240, 780);
        setMinimumSize(new Dimension(1080, 700));
        setLocationRelativeTo(null);
        Image logo = Theme.logo();
        if (logo != null) setIconImage(logo);
        getRootPane().putClientProperty("JRootPane.titleBarBackground", Theme.BG);
        getRootPane().putClientProperty("JRootPane.titleBarForeground", Theme.TEXT);

        int maxRam = totalRamMb();
        ramSlider = new JSlider(1024, maxRam, Math.min(Math.max(settings.defaultRamMb, 1024), maxRam));
        launchService = new LaunchService((label, done, total) -> SwingUtilities.invokeLater(() ->
                setStatus(label + "  " + done + "/" + total, (int) (1000L * done / total))));

        buildUi();
        BufferedImage skin = SkinManager.load();
        skinPreview.setSkin(skin);
        avatar.setSkin(skin);
        refreshInstances();
        loadVersions();
        DiscordPresence.showLauncher();
    }

    // =================================================================== Interface

    private void buildUi() {
        BackgroundPanel root = new BackgroundPanel();
        root.setLayout(new BorderLayout());
        setContentPane(root);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildMain(), BorderLayout.CENTER);
    }

    // ---------------------------------------------------------- Barre latérale

    private JComponent buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 14)) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.SIDEBAR);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.CARD_BORDER);
                g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());
            }
        };
        sidebar.setOpaque(false);
        sidebar.setPreferredSize(new Dimension(276, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(22, 16, 16, 16));

        // Logo
        JPanel brand = Components.transparent(new FlowLayout(FlowLayout.LEFT, 10, 0));
        Image logo = Theme.logo();
        if (logo != null) brand.add(new JLabel(new ImageIcon(logo.getScaledInstance(36, 36, Image.SCALE_SMOOTH))));
        JPanel brandText = Components.transparent(new GridLayout(2, 1));
        brandText.add(Components.label("LanterneMC", 17, Font.BOLD, Theme.TEXT));
        brandText.add(Components.label("Version " + LanterneMC.VERSION + " · par " + LanterneMC.AUTHOR, 11, Font.PLAIN, Theme.TEXT_MUTED));
        brand.add(brandText);

        // Profil : avatar + pseudo
        pseudoField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Ton pseudo");
        pseudoField.putClientProperty(FlatClientProperties.STYLE, "font: bold +1; borderWidth: 0; focusWidth: 0;"
                + "background: #FFFFFF0C; arc: 8; margin: 4,8,4,8");
        Components.onTextChange(pseudoField, this::updateWelcome);

        JPanel profileText = Components.transparent(new BorderLayout(0, 4));
        profileText.add(pseudoField, BorderLayout.CENTER);
        profileText.add(Components.label("Compte hors-ligne", 11, Font.PLAIN, Theme.TEXT_MUTED), BorderLayout.SOUTH);

        Card profile = new Card(new BorderLayout(12, 0), new Color(255, 255, 255, 10), 18);
        profile.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        profile.add(avatar, BorderLayout.WEST);
        profile.add(profileText, BorderLayout.CENTER);

        // En-tête de la liste
        JButton addButton = Components.iconButton(Icons.PLUS.of(16, Theme.TEXT), "Nouvelle instance", 28);
        addButton.addActionListener(e -> createInstance());
        JPanel listHeader = Components.transparent(new BorderLayout());
        JPanel listTitle = Components.transparent(new FlowLayout(FlowLayout.LEFT, 6, 0));
        listTitle.add(Components.sectionTitle("MES INSTANCES"));
        listTitle.add(instanceCount);
        listHeader.add(listTitle, BorderLayout.WEST);
        listHeader.add(addButton, BorderLayout.EAST);
        listHeader.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));

        JPanel top = Components.transparent(null);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[]{brand, profile, listHeader}) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(c);
            top.add(Box.createVerticalStrut(16));
        }

        // Liste des instances (défile si besoin)
        instanceList.setLayout(new BoxLayout(instanceList, BoxLayout.Y_AXIS));
        JPanel listHolder = Components.transparent(new BorderLayout());
        listHolder.add(instanceList, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(listHolder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        // Boutons du bas
        JButton folder = Components.ghostButton("Dossier", Icons.FOLDER.of(16, Theme.TEXT_DIM));
        folder.addActionListener(e -> openFolder(LauncherPaths.ROOT));
        JButton logs = Components.ghostButton("Logs", Icons.TERMINAL.of(16, Theme.TEXT_DIM));
        logs.addActionListener(e -> logWindow.setVisible(true));
        JPanel bottom = Components.transparent(new GridLayout(1, 2, 8, 0));
        bottom.add(folder);
        bottom.add(logs);

        JLabel credit = Components.label("Créé par " + LanterneMC.AUTHOR, 11, Font.PLAIN, Theme.TEXT_MUTED);
        credit.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel footer = Components.transparent(new BorderLayout(0, 10));
        footer.add(bottom, BorderLayout.CENTER);
        footer.add(credit, BorderLayout.SOUTH);

        sidebar.add(top, BorderLayout.NORTH);
        sidebar.add(scroll, BorderLayout.CENTER);
        sidebar.add(footer, BorderLayout.SOUTH);
        return sidebar;
    }

    // ---------------------------------------------------------- Zone principale

    private JComponent buildMain() {
        JPanel main = Components.transparent(new BorderLayout(0, 20));
        main.setBorder(BorderFactory.createEmptyBorder(26, 28, 26, 28));

        JPanel header = Components.transparent(new GridLayout(2, 1, 0, 2));
        header.add(welcomeLabel);
        header.add(Components.label("Prêt pour une nouvelle aventure ?", 14, Font.PLAIN, Theme.TEXT_DIM));
        updateWelcome();

        main.add(header, BorderLayout.NORTH);
        main.add(buildHero(), BorderLayout.CENTER);
        main.add(buildBottomCards(), BorderLayout.SOUTH);
        return main;
    }

    private JComponent buildHero() {
        hero.setMinimumSize(new Dimension(0, 250));

        heroSubtitle.setBorder(BorderFactory.createEmptyBorder(2, 2, 0, 0));
        progressBar.setForeground(Theme.GREEN_LIGHT);
        progressBar.setBackground(new Color(255, 255, 255, 40));
        progressBar.setPreferredSize(new Dimension(340, 6));
        progressBar.setMaximumSize(new Dimension(340, 6));
        progressBar.setVisible(false);

        // Icône de l'instance (comme une photo de profil) à gauche du titre ; clic = la changer
        heroIcon.setPreferredSize(new Dimension(76, 76));
        heroIcon.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        heroIcon.setToolTipText("Changer l'icône");
        heroIcon.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (selected != null) chooseInstanceImage(selected, InstanceCover.Kind.ICON);
            }
        });
        JPanel titles = Components.transparent(null);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[]{heroTitle, heroSubtitle}) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            titles.add(c);
        }
        JPanel identity = Components.transparent(new BorderLayout(18, 0));
        JPanel iconBox = Components.transparent(new GridBagLayout());   // icône centrée verticalement
        iconBox.add(heroIcon);
        identity.add(iconBox, BorderLayout.WEST);
        identity.add(titles, BorderLayout.CENTER);
        identity.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel info = Components.transparent(null);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.add(identity);
        info.add(Box.createVerticalStrut(16));
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        progressBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(statusLabel);
        info.add(Box.createVerticalStrut(8));
        info.add(progressBar);

        playButton.putClientProperty(FlatClientProperties.STYLE, Theme.PRIMARY_BUTTON + "; arc: 16; font: bold +6");
        playButton.setIcon(Icons.PLAY.of(20, Color.WHITE));
        playButton.setIconTextGap(12);
        playButton.setPreferredSize(new Dimension(220, 60));
        playButton.addActionListener(e -> {
            if (selected == null) createInstance();
            else play(selected);
        });
        modsButton.addActionListener(e -> {
            if (selected != null) new ModsDialog(this, selected).setVisible(true);
        });
        folderButton.addActionListener(e -> {
            if (selected != null) openFolder(selected.gameDir());
        });
        moreButton.addActionListener(e -> {
            if (selected != null) buildMenu(selected).show(moreButton, 0, moreButton.getHeight() + 4);
        });
        for (JButton b : new JButton[]{modsButton, folderButton, moreButton}) {
            b.putClientProperty(FlatClientProperties.STYLE, Theme.GHOST_BUTTON
                    + "; arc: 16; background: #0000004D; hoverBackground: #00000080");
        }

        JPanel actions = Components.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.add(modsButton);
        actions.add(folderButton);
        actions.add(moreButton);
        actions.add(playButton);

        JPanel bottom = Components.transparent(new BorderLayout(20, 0));
        bottom.add(info, BorderLayout.CENTER);
        bottom.add(actions, BorderLayout.EAST);

        hero.add(chips, BorderLayout.NORTH);
        hero.add(bottom, BorderLayout.SOUTH);
        return hero;
    }

    private JComponent buildBottomCards() {
        JPanel cards = Components.transparent(new GridLayout(1, 2, 20, 0));
        cards.setPreferredSize(new Dimension(0, 218));
        cards.add(buildSkinCard());
        cards.add(buildSettingsCard());
        return cards;
    }

    private JComponent buildSkinCard() {
        skinPreview.setPreferredSize(new Dimension(120, 0));

        JButton fileButton = Components.ghostButton("Importer un skin (.png)", Icons.UPLOAD.of(16, Theme.TEXT_DIM));
        fileButton.addActionListener(e -> chooseSkinFile());
        JButton playerButton = Components.ghostButton("Copier le skin d'un joueur", Icons.USER.of(16, Theme.TEXT_DIM));
        playerButton.addActionListener(e -> copySkinFromPlayer());
        JButton removeButton = Components.ghostButton("Retirer le skin", Icons.TRASH.of(16, Theme.TEXT_DIM));
        removeButton.addActionListener(e -> removeSkin());

        JPanel buttons = Components.transparent(new GridLayout(0, 1, 0, 8));
        buttons.add(fileButton);
        buttons.add(playerButton);
        buttons.add(removeButton);

        JPanel text = Components.transparent(new BorderLayout(0, 12));
        JPanel titles = Components.transparent(new GridLayout(2, 1, 0, 4));
        titles.add(Components.sectionTitle("PERSONNAGE"));
        titles.add(Components.label("Ton skin, sur toutes tes instances", 13, Font.PLAIN, Theme.TEXT_DIM));
        text.add(titles, BorderLayout.NORTH);
        text.add(buttons, BorderLayout.CENTER);

        Card card = new Card(new BorderLayout(18, 0));
        card.add(skinPreview, BorderLayout.WEST);
        card.add(text, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildSettingsCard() {
        ramSlider.setOpaque(false);
        ramSlider.setMinorTickSpacing(512);
        ramSlider.setSnapToTicks(true);
        ramSlider.addChangeListener(e -> onRamChanged());
        updateRamLabel();

        JLabel ramTitle = Components.label("Mémoire allouée", 13, Font.PLAIN, Theme.TEXT_DIM);
        ramTitle.setIcon(Icons.MEMORY.of(16, Theme.TEXT_DIM));
        ramTitle.setIconTextGap(8);
        JPanel ramHeader = Components.transparent(new BorderLayout());
        ramHeader.add(ramTitle, BorderLayout.WEST);
        ramHeader.add(ramLabel, BorderLayout.EAST);

        JPanel infos = Components.transparent(new GridLayout(1, 3, 12, 0));
        infos.add(infoBlock("Loader", loaderValue));
        infos.add(infoBlock("Créée le", createdValue));
        infos.add(infoBlock("Dernière partie", playedValue));

        JPanel content = Components.transparent(null);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        JLabel title = Components.sectionTitle("RÉGLAGES DE L'INSTANCE");
        for (JComponent c : new JComponent[]{title, ramHeader, ramSlider, infos}) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        content.add(title);
        content.add(Box.createVerticalStrut(18));
        content.add(ramHeader);
        content.add(Box.createVerticalStrut(6));
        content.add(ramSlider);
        content.add(Box.createVerticalStrut(18));
        content.add(infos);

        Card card = new Card(new BorderLayout());
        card.add(content, BorderLayout.NORTH);
        return card;
    }

    /** Petit bloc "titre / valeur" sur fond légèrement plus clair. */
    private static JComponent infoBlock(String title, JLabel value) {
        Card block = new Card(new GridLayout(2, 1, 0, 4), new Color(255, 255, 255, 8), 14);
        block.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        block.add(Components.label(title, 11, Font.PLAIN, Theme.TEXT_MUTED));
        block.add(value);
        return block;
    }

    // ---------------------------------------------------------- Mises à jour de l'affichage

    private void updateWelcome() {
        String pseudo = pseudoField.getText().trim();
        welcomeLabel.setText(pseudo.isEmpty() ? "Bienvenue !" : "Salut, " + pseudo + " !");
        avatar.setName(pseudo);
    }

    private void updateRamLabel() {
        ramLabel.setText(String.format("%.1f Go", ramSlider.getValue() / 1024.0));
    }

    private void onRamChanged() {
        updateRamLabel();
        if (selected != null && !ramSlider.getValueIsAdjusting()) {
            selected.ramMb = ramSlider.getValue();
            saveInstance(selected);
            updateHero();
        }
    }

    private void setStatus(String text, int progress) {
        statusLabel.setText(text);
        progressBar.setValue(progress);
        progressBar.setVisible(running || (progress > 0 && progress < 1000));
    }

    private void updatePlayButton() {
        if (running) return;   // texte géré par play()
        boolean hasInstance = selected != null;
        playButton.setText(hasInstance ? "JOUER" : "CRÉER");
        playButton.setIcon((hasInstance ? Icons.PLAY : Icons.PLUS).of(20, Color.WHITE));
        playButton.setEnabled(!versions.isEmpty());
    }

    /** Remplit la bannière et la carte "Réglages" avec l'instance sélectionnée. */
    private void updateHero() {
        hero.setInstance(selected);
        heroIcon.setVisible(selected != null);
        heroIcon.repaint();
        chips.removeAll();
        boolean has = selected != null;
        modsButton.setVisible(has && selected.loader != null && selected.loader.modrinthId != null);
        folderButton.setVisible(has);
        moreButton.setVisible(has);

        if (!has) {
            heroTitle.setText("Aucune instance");
            heroSubtitle.setText("Crée ta première instance pour commencer à jouer.");
            loaderValue.setText("—");
            createdValue.setText("—");
            playedValue.setText("—");
        } else {
            ModLoader loader = selected.loader == null ? ModLoader.VANILLA : selected.loader;
            chips.add(new Chip(loader.label, new Color(0, 0, 0, 90), Color.WHITE));
            chips.add(new Chip("Minecraft " + selected.versionId, new Color(0, 0, 0, 90), Color.WHITE));

            heroTitle.setText(selected.name);
            String played = selected.lastPlayed == 0 ? "Jamais lancée"
                    : "Jouée le " + DATE.format(new Date(selected.lastPlayed));
            heroSubtitle.setText(played + "   ·   " + String.format("%.1f Go de mémoire", selected.ramMb / 1024.0));

            loaderValue.setText(selected.loaderVersion == null ? loader.label : loader.label + " " + selected.loaderVersion);
            createdValue.setText(selected.createdAt == 0 ? "—" : DATE.format(new Date(selected.createdAt)));
            playedValue.setText(selected.lastPlayed == 0 ? "Jamais" : DATE.format(new Date(selected.lastPlayed)));
        }
        chips.revalidate();
        chips.repaint();
    }

    // =================================================================== Instances

    private void refreshInstances() {
        List<Instance> instances = InstanceManager.list();
        instanceList.removeAll();
        rows.clear();
        instanceCount.setText(String.valueOf(instances.size()));

        if (instances.isEmpty()) {
            JLabel empty = Components.label("<html>Aucune instance pour l'instant.<br>Clique sur + pour en créer une.</html>",
                    12, Font.PLAIN, Theme.TEXT_MUTED);
            empty.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
            instanceList.add(empty);
        }
        Instance toSelect = instances.isEmpty() ? null : instances.get(0);
        for (Instance instance : instances) {
            InstanceRow row = new InstanceRow(instance, this::select, this::play, buildMenu(instance));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            rows.add(row);
            instanceList.add(row);
            if (instance.folderName().equals(settings.lastInstance)) toSelect = instance;
        }
        select(toSelect);
        instanceList.revalidate();
        instanceList.repaint();
    }

    private void select(Instance instance) {
        selected = instance;
        for (InstanceRow row : rows) row.setSelected(row.instance() == instance);
        if (instance != null) {
            ramSlider.setValue(Math.min(instance.ramMb, ramSlider.getMaximum()));
            settings.lastInstance = instance.folderName();
            settings.save();
        }
        updateHero();
        updatePlayButton();
    }

    private JPopupMenu buildMenu(Instance instance) {
        JPopupMenu menu = new JPopupMenu();
        addMenuItem(menu, "Jouer", Icons.PLAY, () -> play(instance));
        if (instance.loader != null && instance.loader.modrinthId != null) {
            addMenuItem(menu, "Mods…", Icons.MODS, () -> new ModsDialog(this, instance).setVisible(true));
        }
        addMenuItem(menu, "Ouvrir le dossier", Icons.FOLDER, () -> openFolder(instance.gameDir()));
        addMenuItem(menu, "Exporter le pack…", Icons.UPLOAD, () -> new ExportDialog(this, instance).showDialog());
        addMenuItem(menu, "Renommer", Icons.EDIT, () -> renameInstance(instance));
        menu.addSeparator();
        addMenuItem(menu, "Supprimer", Icons.TRASH, () -> deleteInstance(instance));
        return menu;
    }

    private static void addMenuItem(JComponent menu, String text, Icons icon, Runnable action) {
        JMenuItem item = new JMenuItem(text, icon.of(15, Theme.TEXT_DIM));
        item.setIconTextGap(10);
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

    /** Sous-menu "Apparence" : icône (comme une photo de profil) et bannière. */
    private JMenu buildAppearanceMenu(Instance instance) {
        JMenu menu = new JMenu("Apparence");
        menu.setIcon(Icons.IMAGE.of(15, Theme.TEXT_DIM));
        menu.setIconTextGap(10);
        addMenuItem(menu, "Changer l'icône…", Icons.USER,
                () -> chooseInstanceImage(instance, InstanceCover.Kind.ICON));
        addMenuItem(menu, "Changer la bannière…", Icons.IMAGE,
                () -> chooseInstanceImage(instance, InstanceCover.Kind.BANNER));
        boolean icon = InstanceCover.hasImage(instance, InstanceCover.Kind.ICON);
        boolean banner = InstanceCover.hasImage(instance, InstanceCover.Kind.BANNER);
        if (icon || banner) menu.addSeparator();
        if (icon) {
            addMenuItem(menu, "Retirer l'icône", Icons.TRASH,
                    () -> removeInstanceImage(instance, InstanceCover.Kind.ICON));
        }
        if (banner) {
            addMenuItem(menu, "Retirer la bannière", Icons.TRASH,
                    () -> removeInstanceImage(instance, InstanceCover.Kind.BANNER));
        }
        return menu;
    }

    private void chooseInstanceImage(Instance instance, InstanceCover.Kind kind) {
        Path file = NativeFiles.open(this, (kind == InstanceCover.Kind.ICON ? "Icône" : "Bannière")
                + " de « " + instance.name + " »", "Images", "png", "jpg", "jpeg", "gif", "bmp");
        if (file == null) return;
        try {
            InstanceCover.setImage(instance, kind, file);
            settings.lastInstance = instance.folderName();
            refreshInstances();
        } catch (Exception e) {
            showError("Image invalide", e);
        }
    }

    private void removeInstanceImage(Instance instance, InstanceCover.Kind kind) {
        try {
            InstanceCover.removeImage(instance, kind);
            settings.lastInstance = instance.folderName();
            refreshInstances();
        } catch (Exception e) {
            showError("Impossible de retirer l'image", e);
        }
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

    private void showSkin() {
        BufferedImage skin = SkinManager.load();
        skinPreview.setSkin(skin);
        avatar.setSkin(skin);
    }

    private void chooseSkinFile() {
        Path file = NativeFiles.open(this, "Choisir un skin Minecraft", "Skin Minecraft (.png)", "png");
        if (file == null) return;
        try {
            SkinManager.importFile(file.toFile());
            showSkin();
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
            showSkin();
            setStatus("Skin de " + name + " récupéré", 0);
        }, "Impossible de récupérer le skin");
    }

    private void removeSkin() {
        try {
            SkinManager.remove();
            showSkin();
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
                    setStatus("Prêt à jouer", 0);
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
            pseudoField.requestFocusInWindow();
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
        playButton.setEnabled(false);
        playButton.setText("LANCEMENT…");
        setStatus("Préparation de " + instance.name + "...", 0);
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                Process game = launchService.launch(instance, version, account);
                DiscordPresence.showPlaying(instance.name, instance.versionId);
                SwingUtilities.invokeLater(() -> {
                    setStatus(instance.name + " est lancée. Bon jeu !", 1000);
                    progressBar.setVisible(false);
                    playButton.setText("EN JEU");
                });
                return game.waitFor();
            }

            @Override
            protected void done() {
                running = false;
                DiscordPresence.showLauncher();
                try {
                    System.out.println("Minecraft s'est fermé (code " + get() + ")");
                    setStatus("Prêt à jouer", 0);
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
package fr.lanternemc.ui.dialogs;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.config.Settings;
import fr.lanternemc.game.Version;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.instance.InstanceManager;
import fr.lanternemc.loader.Loaders;
import fr.lanternemc.loader.ModLoader;
import fr.lanternemc.ui.Icons;
import fr.lanternemc.ui.Theme;
import fr.lanternemc.ui.components.Animator;
import fr.lanternemc.ui.components.Backdrop;
import fr.lanternemc.ui.components.Components;
import fr.lanternemc.ui.components.InstanceCover;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Fenêtre "Nouvelle instance" : bannière d'aperçu en direct, nom, choix du loader en cartes, version.
 * Fenêtre sans bordure système, coins arrondis, déplaçable par la bannière, Échap pour fermer.
 */
public class NewInstanceDialog extends JDialog {

    private static final int ARC = 24;
    /** Distance (en pixels) du glissement à l'ouverture. */
    private static final int SLIDE = 24;

    /** Versions de Minecraft compatibles avec chaque loader, chargées une seule fois. */
    private static final java.util.Map<ModLoader, Set<String>> SUPPORTED = new java.util.EnumMap<>(ModLoader.class);

    private final List<Version> versions;
    private final Settings settings;
    private final JTextField nameField = new JTextField();
    private final JComboBox<Version> versionBox = new JComboBox<>();
    private final JCheckBox snapshotsBox;
    private final JCheckBox oldBox;
    private final JButton createButton = Components.primaryButton("Créer l'instance");
    private final List<LoaderCard> loaderCards = new ArrayList<>();
    private final Banner banner = new Banner();
    private ModLoader loader = ModLoader.VANILLA;
    private Instance created;
    /** Vrai pendant qu'on remplit la liste (on ignore alors les changements de texte). */
    private boolean filtering;

    public NewInstanceDialog(Frame owner, List<Version> versions, Settings settings) {
        super(owner, "Nouvelle instance", ModalityType.MODELESS);
        this.versions = versions;
        this.settings = settings;
        setUndecorated(true);
        snapshotsBox = toggle("Snapshots", settings.showSnapshots);
        oldBox = toggle("Alpha / Bêta", settings.showOldVersions);

        // --- Champs
        nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Ex : Survie entre potes, Créatif, PvP…");
        nameField.putClientProperty(FlatClientProperties.STYLE, "arc: 12; font: +2; margin: 9,12,9,12;"
                + "background: #FFFFFF0D; borderColor: #FFFFFF1A; focusedBorderColor: #58C13A; borderWidth: 1; focusWidth: 0");
        Components.onTextChange(nameField, banner::repaint);

        versionBox.putClientProperty(FlatClientProperties.STYLE, "arc: 12; padding: 6,6,6,6;"
                + "background: #FFFFFF0D; buttonBackground: #FFFFFF00; buttonEditableBackground: #FFFFFF00;"
                + "borderColor: #FFFFFF1A; focusedBorderColor: #58C13A; focusWidth: 0");
        versionBox.setMaximumRowCount(14);
        versionBox.addActionListener(e -> banner.repaint());
        // Liste éditable : on peut taper la version directement, la liste se filtre toute seule
        versionBox.setEditable(true);
        JTextField editor = versionEditor();
        editor.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Tape une version… ex : 1.20.1");
        editor.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                SwingUtilities.invokeLater(editor::selectAll);
            }
        });
        Components.onTextChange(editor, () -> {
            if (!filtering) SwingUtilities.invokeLater(this::filterVersions);
        });
        snapshotsBox.addActionListener(e -> fillVersions());
        oldBox.addActionListener(e -> fillVersions());

        JPanel loaders = Components.transparent(new GridLayout(0, 2, 12, 12));
        for (ModLoader l : ModLoader.values()) {
            LoaderCard card = new LoaderCard(l);
            loaderCards.add(card);
            loaders.add(card);
        }

        JPanel filters = Components.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        filters.add(snapshotsBox);
        filters.add(Box.createHorizontalStrut(18));
        filters.add(oldBox);

        // --- Formulaire
        JPanel form = Components.transparent(null);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(BorderFactory.createEmptyBorder(22, 28, 8, 28));
        addRow(form, Components.sectionTitle("NOM DE L'INSTANCE"), 8);
        addRow(form, nameField, 22);
        addRow(form, Components.sectionTitle("LOADER"), 8);
        addRow(form, loaders, 22);
        addRow(form, Components.sectionTitle("VERSION DE MINECRAFT"), 8);
        addRow(form, versionBox, 12);
        addRow(form, filters, 0);

        // --- Boutons
        JButton cancel = Components.ghostButton("Annuler");
        cancel.setPreferredSize(new Dimension(110, 42));
        cancel.addActionListener(e -> dispose());
        createButton.setIcon(Icons.PLUS.of(16, Color.WHITE));
        createButton.setIconTextGap(8);
        createButton.setPreferredSize(new Dimension(190, 42));
        createButton.addActionListener(e -> create());
        getRootPane().setDefaultButton(createButton);

        JPanel buttons = Components.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setBorder(BorderFactory.createEmptyBorder(18, 18, 22, 18));
        buttons.add(cancel);
        buttons.add(createButton);

        // --- Fenêtre
        JPanel root = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0x12161D));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), ARC, ARC);
                g2.setColor(new Color(255, 255, 255, 28));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
                g2.dispose();
            }
        };
        root.setOpaque(false);
        root.add(banner, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);

        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        selectLoader(ModLoader.VANILLA);
        setSize(560, getPreferredSize().height);
        makeRounded();
        setLocationRelativeTo(owner);
    }

    /**
     * Ouvre la fenêtre et renvoie l'instance créée (null si annulé).
     * Clic sur le fond flouté = fermeture. La méthode attend la fermeture comme une fenêtre modale.
     */
    public Instance showDialog() {
        SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        Backdrop backdrop = Backdrop.show(getOwner(), this::dispose);

        // Animation d'ouverture : fondu (opacité de la fenêtre) + glissement vers le haut.
        // On bouge la fenêtre au lieu de la redessiner : c'est beaucoup plus fluide.
        Point target = getLocation();
        boolean canFade = getGraphicsConfiguration().getDevice()
                .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT);
        if (canFade) setOpacity(0f);
        setLocation(target.x, target.y + SLIDE);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                backdrop.fadeIn(200);
                Animator.animate(240, v -> {
                    if (canFade) setOpacity((float) v);
                    setLocation(target.x, (int) Math.round(target.y + (1 - v) * SLIDE));
                });
            }

            @Override
            public void windowClosed(WindowEvent e) {
                loop.exit();
            }
        });
        try {
            setVisible(true);
            if (isDisplayable()) loop.enter();
        } finally {
            backdrop.hide();
        }
        return created;
    }

    // =================================================================== Logique

    private void selectLoader(ModLoader l) {
        loader = l;
        for (LoaderCard card : loaderCards) card.repaint();
        banner.repaint();
        onLoaderChanged();
    }

    /** Loader choisi : on charge la liste des versions compatibles (une seule fois par loader). */
    private void onLoaderChanged() {
        if (loader == ModLoader.VANILLA || SUPPORTED.containsKey(loader)) {
            fillVersions();
            return;
        }
        ModLoader loading = loader;
        versionBox.removeAllItems();
        versionBox.setEnabled(false);
        createButton.setEnabled(false);
        new SwingWorker<Set<String>, Void>() {
            @Override
            protected Set<String> doInBackground() throws Exception {
                return Loaders.supportedGameVersions(loading);
            }

            @Override
            protected void done() {
                versionBox.setEnabled(true);
                createButton.setEnabled(true);
                try {
                    SUPPORTED.put(loading, get());
                    fillVersions();
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(NewInstanceDialog.this,
                            "Impossible de charger les versions " + loading.label, "Erreur", JOptionPane.ERROR_MESSAGE);
                    selectLoader(ModLoader.VANILLA);
                }
            }
        }.execute();
    }

    private JTextField versionEditor() {
        return (JTextField) versionBox.getEditor().getEditorComponent();
    }

    /** Versions proposées pour le loader choisi (allTypes = ignorer les cases Snapshots / Alpha). */
    private List<Version> available(boolean allTypes) {
        Set<String> supported = loader == ModLoader.VANILLA ? null : SUPPORTED.get(loader);
        List<Version> result = new ArrayList<>();
        for (Version v : versions) {
            boolean typeOk = allTypes || v.isRelease() || (v.isSnapshot() && snapshotsBox.isSelected())
                    || (v.isOld() && oldBox.isSelected());
            if (typeOk && (supported == null || supported.contains(v.id()))) result.add(v);
        }
        return result;
    }

    private boolean versionsLoading() {
        return loader != ModLoader.VANILLA && !SUPPORTED.containsKey(loader);
    }

    /** Remplit la liste complète (sans recherche). */
    private void fillVersions() {
        if (versionsLoading()) return;
        filtering = true;
        versionBox.removeAllItems();
        for (Version v : available(false)) versionBox.addItem(v);
        filtering = false;
        banner.repaint();
    }

    /** Texte tapé → on filtre la liste (toutes les versions, même snapshots) et on l'ouvre. */
    private void filterVersions() {
        if (versionsLoading()) return;
        JTextField editor = versionEditor();
        String text = editor.getText();
        if (selectedVersion() != null && versionBox.getSelectedItem() instanceof Version v && v.toString().equals(text)) {
            banner.repaint();   // version choisie dans la liste : rien à filtrer
            return;
        }
        String query = queryOf(text);
        int caret = editor.getCaretPosition();

        filtering = true;
        versionBox.hidePopup();
        versionBox.removeAllItems();
        List<Version> matches = query.isEmpty() ? available(false)
                : available(true).stream().filter(v -> v.id().toLowerCase().contains(query)).toList();
        for (Version v : matches) versionBox.addItem(v);
        // Surligne la version exacte si elle existe (Entrée la choisit), sinon rien
        Version exact = matches.stream().filter(v -> v.id().equalsIgnoreCase(query)).findFirst().orElse(null);
        if (exact != null) versionBox.setSelectedItem(exact);
        else versionBox.setSelectedIndex(-1);
        editor.setText(text);
        editor.setCaretPosition(Math.min(caret, text.length()));
        filtering = false;

        versionBox.putClientProperty(FlatClientProperties.OUTLINE, matches.isEmpty() ? FlatClientProperties.OUTLINE_ERROR : null);
        if (!matches.isEmpty() && editor.isFocusOwner()) versionBox.showPopup();
        banner.repaint();
    }

    /** "24w14a  (snapshot)" → "24w14a" */
    private static String queryOf(String text) {
        int i = text.indexOf("  (");
        return (i >= 0 ? text.substring(0, i) : text).trim().toLowerCase();
    }

    /** La version correspondant exactement au texte de la liste, ou null. */
    private Version selectedVersion() {
        if (versionsLoading()) return null;
        String query = queryOf(versionEditor().getText());
        for (Version v : available(true)) {
            if (v.id().equalsIgnoreCase(query)) return v;
        }
        return null;
    }

    private void create() {
        String name = nameField.getText().trim();
        Version version = selectedVersion();
        if (name.isEmpty()) {
            nameField.putClientProperty(FlatClientProperties.OUTLINE, FlatClientProperties.OUTLINE_ERROR);
            nameField.requestFocusInWindow();
            return;
        }
        if (version == null) {
            versionBox.putClientProperty(FlatClientProperties.OUTLINE, FlatClientProperties.OUTLINE_ERROR);
            versionEditor().requestFocusInWindow();
            return;
        }
        try {
            created = InstanceManager.create(name, version.id(), loader, settings.defaultRamMb);
            settings.showSnapshots = snapshotsBox.isSelected();
            settings.showOldVersions = oldBox.isSelected();
            settings.save();
            dispose();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    // =================================================================== Outils d'affichage

    private static void addRow(JPanel form, JComponent c, int gapAfter) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (!(c instanceof JLabel)) c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        form.add(c);
        if (gapAfter > 0) form.add(Box.createVerticalStrut(gapAfter));
    }

    private static JCheckBox toggle(String text, boolean selected) {
        JCheckBox box = new JCheckBox(text, selected);
        box.setOpaque(false);
        box.setForeground(Theme.TEXT_DIM);
        box.setFocusable(false);
        box.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return box;
    }

    /** Coins arrondis : transparence si le système le permet, sinon découpe de la fenêtre. */
    private void makeRounded() {
        GraphicsDevice device = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        if (device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)) {
            setBackground(new Color(0, 0, 0, 0));
        } else if (device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT)) {
            setShape(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), ARC, ARC));
        }
    }

    private static String describe(ModLoader l) {
        return switch (l) {
            case VANILLA -> "Le jeu officiel, sans mods";
            case FABRIC -> "Léger et rapide, mods Modrinth";
            case FORGE -> "Le plus de mods (1.7.10 et +)";
            case NEOFORGE -> "Forge moderne (1.20.2 et +)";
        };
    }

    // =================================================================== Composants

    /** Bannière du haut : aperçu en direct de l'instance (jaquette + nom + version). Sert aussi à déplacer la fenêtre. */
    private class Banner extends JComponent {
        private Point dragStart;

        Banner() {
            setPreferredSize(new Dimension(0, 150));
            setLayout(null);
            JButton close = new JButton(new Icon() {
                @Override
                public void paintIcon(Component c, Graphics g, int x, int y) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.drawLine(x + 2, y + 2, x + 12, y + 12);
                    g2.drawLine(x + 12, y + 2, x + 2, y + 12);
                    g2.dispose();
                }
                @Override public int getIconWidth() { return 14; }
                @Override public int getIconHeight() { return 14; }
            });
            close.setFocusable(false);
            close.setToolTipText("Fermer (Échap)");
            close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            close.putClientProperty(FlatClientProperties.STYLE,
                    "arc: 999; borderWidth: 0; focusWidth: 0; background: #00000059; hoverBackground: #00000099");
            close.addActionListener(e -> dispose());
            add(close);
            addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override
                public void componentResized(java.awt.event.ComponentEvent e) {
                    close.setBounds(getWidth() - 48, 14, 34, 34);
                }
            });

            MouseAdapter drag = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    dragStart = e.getPoint();
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    Point p = NewInstanceDialog.this.getLocation();
                    NewInstanceDialog.this.setLocation(p.x + e.getX() - dragStart.x, p.y + e.getY() - dragStart.y);
                }
            };
            addMouseListener(drag);
            addMouseMotionListener(drag);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            String typed = nameField.getText().trim();
            String name = typed.isEmpty() ? "Nouvelle instance" : typed;

            // Jaquette (coins arrondis en haut seulement)
            g2.clip(new RoundRectangle2D.Float(0, 0, w, h + ARC, ARC, ARC));
            InstanceCover.paint(g2, name, 0, 0, w, h + ARC, 0, 22);
            g2.setPaint(new GradientPaint(0, h * 0.2f, new Color(0, 0, 0, 0), 0, h, new Color(0x12161D)));
            g2.fillRect(0, 0, w, h);

            // Miniature
            int size = 58, x = 28, y = h - size - 18;
            g2.setColor(new Color(0, 0, 0, 70));
            g2.fillRoundRect(x - 3, y - 3, size + 6, size + 6, 20, 20);
            InstanceCover.paint(g2, name, x, y, size, size, 16, 8);
            g2.setColor(Color.WHITE);
            g2.setFont(getFont().deriveFont(Font.BOLD, 26f));
            String letter = name.substring(0, 1).toUpperCase();
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(letter, x + (size - fm.stringWidth(letter)) / 2, y + (size + fm.getAscent() - fm.getDescent()) / 2);

            // Textes
            int tx = x + size + 16;
            g2.setFont(getFont().deriveFont(Font.BOLD, 22f));
            g2.setColor(typed.isEmpty() ? new Color(255, 255, 255, 150) : Color.WHITE);
            g2.drawString(shorten(g2, name, w - tx - 28), tx, y + 26);
            Version v = selectedVersion();
            String sub = loader.label + (v == null ? "" : "  ·  Minecraft " + v.id());
            g2.setFont(getFont().deriveFont(13f));
            g2.setColor(new Color(255, 255, 255, 180));
            g2.drawString(sub, tx, y + 48);
            g2.dispose();
        }

        private String shorten(Graphics2D g2, String text, int maxWidth) {
            FontMetrics fm = g2.getFontMetrics();
            if (fm.stringWidth(text) <= maxWidth) return text;
            while (text.length() > 1 && fm.stringWidth(text + "…") > maxWidth) text = text.substring(0, text.length() - 1);
            return text + "…";
        }
    }

    /** Carte cliquable pour choisir un loader. */
    private class LoaderCard extends JComponent {
        private final ModLoader value;
        private boolean hover;

        LoaderCard(ModLoader value) {
            this.value = value;
            setPreferredSize(new Dimension(150, 66));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (loader != value) selectLoader(value);
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            boolean selected = loader == value;

            g2.setColor(selected ? new Color(88, 193, 58, 28) : new Color(255, 255, 255, hover ? 18 : 10));
            g2.fillRoundRect(0, 0, w - 1, h - 1, 16, 16);
            g2.setStroke(new BasicStroke(selected ? 2f : 1f));
            g2.setColor(selected ? Theme.GREEN_LIGHT : new Color(255, 255, 255, 26));
            g2.drawRoundRect(1, 1, w - 3, h - 3, 15, 15);

            // Pastille radio
            int r = 18, rx = w - r - 14, ry = 14;
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(selected ? Theme.GREEN_LIGHT : new Color(255, 255, 255, 60));
            g2.drawOval(rx, ry, r, r);
            if (selected) g2.fillOval(rx + 5, ry + 5, r - 10, r - 10);

            g2.setColor(Theme.TEXT);
            g2.setFont(getFont().deriveFont(Font.BOLD, 15f));
            g2.drawString(value.label, 16, 28);
            g2.setColor(Theme.TEXT_DIM);
            g2.setFont(getFont().deriveFont(12f));
            g2.drawString(describe(value), 16, 48);
            g2.dispose();
        }
    }
}
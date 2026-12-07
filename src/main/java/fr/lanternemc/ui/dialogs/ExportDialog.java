package fr.lanternemc.ui.dialogs;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.pack.PackExporter;
import fr.lanternemc.pack.PackExporter.Format;
import fr.lanternemc.ui.Icons;
import fr.lanternemc.ui.Theme;
import fr.lanternemc.ui.components.Animator;
import fr.lanternemc.ui.components.Backdrop;
import fr.lanternemc.ui.components.Components;

import javax.swing.*;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.tree.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import java.util.stream.Stream;

/** Fenêtre "Exporter" : nom, version, format (.mrpack / .zip) et choix des fichiers à inclure. */
public class ExportDialog extends JDialog {

    /** Cochés par défaut : ce qui fait le modpack. */
    private static final Set<String> DEFAULT_ON = Set.of("mods", "config", "defaultconfigs", "kubejs", "scripts",
            "resourcepacks", "shaderpacks", "datapacks", "global_packs", "options.txt", "optionsof.txt",
            "optionsshaders.txt", "servers.dat");
    /** Jamais proposés : fichiers techniques, logs, cache… */
    private static final Set<String> HIDDEN = Set.of("logs", "crash-reports", "usercache.json", "usernamecache.json",
            "launcher_log.txt", "command_history.txt", "debug", "natives");
    /** Pack du skin LanterneMC (propre à chaque joueur). */
    private static final String SKIN_PACK = "resourcepacks/LanterneMCSkin";

    private static final int ARC = 24;
    /** Distance (px) du glissement de l'animation d'ouverture. */
    private static final int SLIDE = 24;

    private final Instance instance;
    private final Path gameDir;

    private final JTextField nameField = new JTextField();
    private final JTextField versionField = new JTextField("1.0.0");
    private final JToggleButton mrpackButton = formatButton("Modrinth  (.mrpack)");
    private final JToggleButton zipButton = formatButton("Archive  (.zip)");
    private final JLabel formatHint = Components.label(" ", 12, Font.PLAIN, Theme.TEXT_DIM);
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    private final JTree tree = new JTree(root);
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JLabel status = Components.label(" ", 12, Font.PLAIN, Theme.TEXT_DIM);
    private final JButton exportButton = Components.primaryButton("Exporter");
    private final JButton cancelButton = Components.ghostButton("Annuler");
    /** Export en cours : on ne peut pas fermer la fenêtre. */
    private boolean busy;
    private Point dragStart;

    public ExportDialog(Frame owner, Instance instance) {
        super(owner, "Exporter — " + instance.name, ModalityType.MODELESS);
        setUndecorated(true);
        this.instance = instance;
        this.gameDir = instance.gameDir();
        nameField.setText(instance.name);

        JPanel content = new JPanel(new BorderLayout(0, 16)) {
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
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));
        content.add(buildTop(), BorderLayout.NORTH);
        content.add(buildFiles(), BorderLayout.CENTER);
        content.add(buildBottom(), BorderLayout.SOUTH);
        setContentPane(content);

        getRootPane().setDefaultButton(exportButton);
        getRootPane().registerKeyboardAction(e -> close(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        setSize(640, 680);
        makeRounded();
        setLocationRelativeTo(owner);
    }

    /**
     * Ouvre la fenêtre avec le même effet que "Nouvelle instance" : fond flouté, fondu et glissement.
     * Clic sur le fond flouté = fermeture. La méthode attend la fermeture comme une fenêtre modale.
     */
    public void showDialog() {
        SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        Backdrop backdrop = Backdrop.show(getOwner(), this::close);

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
    }

    /** Ferme la fenêtre, sauf pendant un export. */
    private void close() {
        if (!busy) dispose();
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

    // =================================================================== Interface

    private JComponent buildTop() {
        JLabel title = Components.label("Exporter le pack", 20, Font.BOLD, Theme.TEXT);
        JLabel subtitle = Components.label(instance.name + " · " + instance.displayVersion(), 13, Font.PLAIN, Theme.TEXT_DIM);

        nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Nom du pack");
        versionField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "1.0.0");
        for (JTextField f : new JTextField[]{nameField, versionField}) {
            f.putClientProperty(FlatClientProperties.STYLE, "arc: 12; margin: 7,10,7,10;"
                    + "background: #FFFFFF0D; borderColor: #FFFFFF1A; focusedBorderColor: #58C13A; borderWidth: 1; focusWidth: 0");
        }
        JPanel fields = Components.transparent(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        c.gridy = 0;
        c.gridx = 0; c.weightx = 1; c.insets = new Insets(0, 0, 6, 12);
        fields.add(Components.sectionTitle("NOM DU PACK"), c);
        c.gridx = 1; c.weightx = 0; c.insets = new Insets(0, 0, 6, 0);
        fields.add(Components.sectionTitle("VERSION"), c);
        c.gridy = 1;
        c.gridx = 0; c.weightx = 1; c.insets = new Insets(0, 0, 0, 12);
        fields.add(nameField, c);
        c.gridx = 1; c.weightx = 0; c.insets = new Insets(0, 0, 0, 0);
        versionField.setPreferredSize(new Dimension(120, nameField.getPreferredSize().height));
        fields.add(versionField, c);

        ButtonGroup group = new ButtonGroup();
        group.add(mrpackButton);
        group.add(zipButton);
        mrpackButton.addActionListener(e -> updateFormatHint());
        zipButton.addActionListener(e -> updateFormatHint());
        mrpackButton.setSelected(true);
        updateFormatHint();
        JPanel formats = Components.transparent(new GridLayout(1, 2, 10, 0));
        formats.add(mrpackButton);
        formats.add(zipButton);

        JPanel top = Components.transparent(null);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        addRow(top, title, 2);
        addRow(top, subtitle, 18);
        addRow(top, fields, 16);
        addRow(top, Components.sectionTitle("FORMAT"), 6);
        addRow(top, formats, 6);
        addRow(top, formatHint, 0);

        // La fenêtre n'a pas de barre de titre : on la déplace en tirant le haut
        MouseAdapter drag = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                dragStart = e.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                Point p = getLocation();
                setLocation(p.x + e.getX() - dragStart.x, p.y + e.getY() - dragStart.y);
            }
        };
        top.addMouseListener(drag);
        top.addMouseMotionListener(drag);
        return top;
    }

    private static void addRow(JPanel panel, JComponent comp, int gapAfter) {
        comp.setAlignmentX(LEFT_ALIGNMENT);
        comp.setMaximumSize(new Dimension(Integer.MAX_VALUE, comp.getPreferredSize().height));
        panel.add(comp);
        if (gapAfter > 0) panel.add(Box.createVerticalStrut(gapAfter));
    }

    private JComponent buildFiles() {
        loadChildren(root, gameDir, true);
        ((DefaultTreeModel) tree.getModel()).reload();
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setRowHeight(30);
        tree.setCellRenderer(new CheckRenderer());
        tree.setToggleClickCount(0);
        tree.putClientProperty(FlatClientProperties.STYLE, "selectionBackground: #FFFFFF14; selectionInactiveBackground: #FFFFFF0A; wideSelection: true");
        tree.addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(TreeExpansionEvent e) {
                DefaultMutableTreeNode node = (DefaultMutableTreeNode) e.getPath().getLastPathComponent();
                Entry entry = (Entry) node.getUserObject();
                if (!entry.loaded) {
                    node.removeAllChildren();
                    loadChildren(node, entry.path, false);
                    ((DefaultTreeModel) tree.getModel()).nodeStructureChanged(node);
                }
            }

            @Override
            public void treeWillCollapse(TreeExpansionEvent e) {}
        });
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                TreePath path = tree.getPathForLocation(e.getX(), e.getY());
                if (path == null) return;
                Rectangle r = tree.getPathBounds(path);
                // Clic sur la case, ou double-clic sur un fichier : on coche / décoche
                if (e.getX() < r.x + 26 || (e.getClickCount() == 2 && !entry(path).dir)) toggle(path);
                else if (e.getClickCount() == 2) {
                    if (tree.isExpanded(path)) tree.collapsePath(path); else tree.expandPath(path);
                }
            }
        });
        tree.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE && tree.getSelectionPath() != null) toggle(tree.getSelectionPath());
            }
        });

        tree.setBackground(new Color(0x171C24));
        JScrollPane scroll = new JScrollPane(tree);
        scroll.getViewport().setBackground(tree.getBackground());
        scroll.putClientProperty(FlatClientProperties.STYLE, "arc: 14; borderColor: #FFFFFF1A");
        if (root.getChildCount() == 0) {
            scroll.setViewportView(Components.label("  Instance vide : lance-la une fois avant de l'exporter", 13,
                    Font.PLAIN, Theme.TEXT_DIM));
        }

        JButton all = Components.ghostButton("Tout cocher");
        all.addActionListener(e -> setAll(true));
        JButton none = Components.ghostButton("Tout décocher");
        none.addActionListener(e -> setAll(false));
        JPanel header = Components.transparent(new BorderLayout());
        header.add(Components.sectionTitle("FICHIERS À INCLURE"), BorderLayout.WEST);
        JPanel links = Components.transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        links.add(all);
        links.add(none);
        header.add(links, BorderLayout.EAST);

        JPanel panel = Components.transparent(new BorderLayout(0, 8));
        panel.add(header, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JComponent buildBottom() {
        progress.setVisible(false);
        progress.putClientProperty(FlatClientProperties.STYLE, "foreground: #58C13A");
        cancelButton.addActionListener(e -> close());
        exportButton.addActionListener(e -> export());
        exportButton.setIcon(Icons.UPLOAD.of(16, Color.WHITE));
        exportButton.setIconTextGap(8);

        JPanel buttons = Components.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(cancelButton);
        buttons.add(exportButton);

        JPanel left = Components.transparent(new BorderLayout(0, 6));
        left.add(status, BorderLayout.NORTH);
        left.add(progress, BorderLayout.SOUTH);

        JPanel bottom = Components.transparent(new BorderLayout(16, 0));
        bottom.add(left, BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.EAST);
        return bottom;
    }

    private static JToggleButton formatButton(String text) {
        JToggleButton b = new JToggleButton(text);
        b.setFocusable(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty(FlatClientProperties.STYLE, "arc: 12; margin: 10,12,10,12; font: bold;"
                + "background: #FFFFFF0D; hoverBackground: #FFFFFF18; selectedBackground: #3C852755;"
                + "selectedForeground: #FFFFFF; borderWidth: 0; focusWidth: 0");
        return b;
    }

    private void updateFormatHint() {
        formatHint.setText(mrpackButton.isSelected()
                ? "Pour Modrinth App, Prism Launcher… Fichier léger : les mods Modrinth sont téléchargés à l'import."
                : "Simple archive des fichiers choisis, à décompresser dans le dossier du jeu.");
    }

    // =================================================================== Arbre avec cases à cocher

    /** Un fichier ou dossier de l'instance. */
    private static final class Entry {
        final Path path;
        final String name;
        final boolean dir;
        final long size;
        boolean selected;
        boolean loaded;

        Entry(Path path, boolean selected) {
            this.path = path;
            this.name = path.getFileName().toString();
            this.dir = Files.isDirectory(path);
            long s = 0;
            try {
                if (!dir) s = Files.size(path);
            } catch (IOException ignored) {
            }
            this.size = s;
            this.selected = selected;
        }
    }

    private enum State { CHECKED, UNCHECKED, PARTIAL }

    private static Entry entry(Object node) {
        if (node instanceof TreePath p) node = p.getLastPathComponent();
        return (Entry) ((DefaultMutableTreeNode) node).getUserObject();
    }

    /** Ajoute le contenu d'un dossier (dossiers d'abord, puis fichiers, par ordre alphabétique). */
    private void loadChildren(DefaultMutableTreeNode parent, Path folder, boolean top) {
        if (parent.getUserObject() instanceof Entry e) e.loaded = true;
        boolean inherited = parent.getUserObject() instanceof Entry e && e.selected;
        List<Path> paths;
        try (Stream<Path> list = Files.list(folder)) {
            paths = new ArrayList<>(list.filter(p -> {
                String rel = gameDir.relativize(p).toString().replace('\\', '/');
                String name = p.getFileName().toString();
                return !rel.equals(SKIN_PACK) && !name.endsWith(".part") && !(top && (HIDDEN.contains(name) || name.startsWith(".")));
            }).toList());
        } catch (IOException e) {
            return;
        }
        paths.sort(Comparator.comparing((Path p) -> !Files.isDirectory(p))
                .thenComparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
        for (Path p : paths) {
            Entry entry = new Entry(p, top ? DEFAULT_ON.contains(p.getFileName().toString()) : inherited);
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(entry);
            if (entry.dir && hasChildren(p)) node.add(new DefaultMutableTreeNode());   // flèche, contenu chargé à l'ouverture
            parent.add(node);
        }
    }

    private boolean hasChildren(Path dir) {
        try (Stream<Path> list = Files.list(dir)) {
            return list.anyMatch(p -> !gameDir.relativize(p).toString().replace('\\', '/').equals(SKIN_PACK));
        } catch (IOException e) {
            return false;
        }
    }

    private State state(DefaultMutableTreeNode node) {
        Entry e = (Entry) node.getUserObject();
        if (!e.dir || !e.loaded || node.getChildCount() == 0) return e.selected ? State.CHECKED : State.UNCHECKED;
        boolean any = false, all = true;
        for (int i = 0; i < node.getChildCount(); i++) {
            State s = state((DefaultMutableTreeNode) node.getChildAt(i));
            if (s != State.UNCHECKED) any = true;
            if (s != State.CHECKED) all = false;
        }
        return all ? State.CHECKED : any ? State.PARTIAL : State.UNCHECKED;
    }

    private void toggle(TreePath path) {
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
        setRecursive(node, state(node) != State.CHECKED);
        // Les dossiers parents suivent leurs enfants
        for (Object o = node.getParent(); o instanceof DefaultMutableTreeNode p && p.getUserObject() instanceof Entry e;
             o = p.getParent()) {
            e.selected = state(p) != State.UNCHECKED;
        }
        tree.repaint();
    }

    private static void setRecursive(DefaultMutableTreeNode node, boolean selected) {
        if (node.getUserObject() instanceof Entry e) e.selected = selected;
        for (int i = 0; i < node.getChildCount(); i++) setRecursive((DefaultMutableTreeNode) node.getChildAt(i), selected);
    }

    private void setAll(boolean selected) {
        setRecursive(root, selected);
        tree.repaint();
    }

    /** Tous les fichiers cochés (le contenu d'un dossier coché jamais ouvert est pris en entier). */
    private void collect(DefaultMutableTreeNode node, List<Path> out) throws IOException {
        for (int i = 0; i < node.getChildCount(); i++) {
            DefaultMutableTreeNode child = (DefaultMutableTreeNode) node.getChildAt(i);
            if (!(child.getUserObject() instanceof Entry e)) continue;
            if (!e.dir) {
                if (e.selected) out.add(e.path);
            } else if (e.loaded) {
                collect(child, out);
            } else if (e.selected) {
                try (Stream<Path> walk = Files.walk(e.path)) {
                    walk.filter(Files::isRegularFile).forEach(out::add);
                }
            }
        }
    }

    private final class CheckRenderer implements TreeCellRenderer {
        private final JPanel panel = new JPanel(new BorderLayout(8, 0));
        private final JCheckBox box = new JCheckBox();
        private final JLabel label = new JLabel();
        private final JLabel size = Components.label("", 12, Font.PLAIN, Theme.TEXT_MUTED);

        CheckRenderer() {
            panel.setOpaque(false);
            box.setOpaque(false);
            label.setIconTextGap(8);
            JPanel right = Components.transparent(new BorderLayout(10, 0));
            right.add(label, BorderLayout.CENTER);
            right.add(size, BorderLayout.EAST);
            panel.add(box, BorderLayout.WEST);
            panel.add(right, BorderLayout.CENTER);
        }

        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
                                                      boolean leaf, int row, boolean hasFocus) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) value;
            if (!(node.getUserObject() instanceof Entry e)) {
                label.setText("Chargement…");
                label.setIcon(null);
                box.setVisible(false);
                size.setText("");
                return panel;
            }
            box.setVisible(true);
            State s = state(node);
            box.setSelected(s == State.CHECKED);
            box.putClientProperty(FlatClientProperties.SELECTED_STATE,
                    s == State.PARTIAL ? FlatClientProperties.SELECTED_STATE_INDETERMINATE : null);
            label.setText(e.name);
            label.setIcon((e.dir ? Icons.FOLDER : Icons.MODS).of(15, e.dir ? Theme.AMBER : Theme.TEXT_DIM));
            label.setForeground(s == State.UNCHECKED ? Theme.TEXT_DIM : Theme.TEXT);
            size.setText(e.dir ? "" : readable(e.size));
            return panel;
        }
    }

    private static String readable(long bytes) {
        if (bytes < 1024) return bytes + " o";
        if (bytes < 1024 * 1024) return String.format("%.0f Ko", bytes / 1024.0);
        return String.format("%.1f Mo", bytes / (1024.0 * 1024));
    }

    // =================================================================== Export

    private void export() {
        String name = nameField.getText().isBlank() ? instance.name : nameField.getText().trim();
        String version = versionField.getText().isBlank() ? "1.0.0" : versionField.getText().trim();
        Format format = mrpackButton.isSelected() ? Format.MRPACK : Format.ZIP;

        List<Path> files = new ArrayList<>();
        try {
            collect(root, files);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (files.isEmpty() && format == Format.ZIP) {
            JOptionPane.showMessageDialog(this, "Coche au moins un fichier à exporter.", "Exporter",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Choix de l'emplacement
        String extension = format == Format.MRPACK ? "mrpack" : "zip";
        String safeName = (name + "-" + version).replaceAll("[\\\\/:*?\"<>|]", "_");
        JFileChooser chooser = new JFileChooser(defaultFolder());
        chooser.setDialogTitle("Enregistrer le pack");
        chooser.setFileFilter(new FileNameExtensionFilter(format == Format.MRPACK ? "Modpack Modrinth (*.mrpack)"
                : "Archive ZIP (*.zip)", extension));
        chooser.setSelectedFile(new File(defaultFolder(), safeName + "." + extension));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File chosen = chooser.getSelectedFile();
        if (!chosen.getName().toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            chosen = new File(chosen.getParentFile(), chosen.getName() + "." + extension);
        }
        if (chosen.exists() && JOptionPane.showConfirmDialog(this, chosen.getName() + " existe déjà. Le remplacer ?",
                "Exporter", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        Path output = chosen.toPath();

        setBusy(true);
        new SwingWorker<Void, Object[]>() {
            @Override
            protected Void doInBackground() throws Exception {
                PackExporter.export(instance, files, format, name, version, output,
                        (message, percent) -> publish(new Object[]{message, percent}));
                return null;
            }

            @Override
            protected void process(List<Object[]> chunks) {
                Object[] last = chunks.get(chunks.size() - 1);
                status.setText((String) last[0]);
                progress.setValue((Integer) last[1]);
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    get();
                    status.setText(" ");
                    Object[] options = {"Ouvrir le dossier", "Fermer"};
                    int choice = JOptionPane.showOptionDialog(ExportDialog.this,
                            "Pack exporté :\n" + output.getFileName(), "Exporter", JOptionPane.DEFAULT_OPTION,
                            JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
                    if (choice == 0) {
                        try {
                            Desktop.getDesktop().open(output.getParent().toFile());
                        } catch (Exception ignored) {
                        }
                    }
                    dispose();
                } catch (Exception e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    status.setText("Erreur : " + cause.getMessage());
                    System.out.println("Export impossible : " + cause);
                    JOptionPane.showMessageDialog(ExportDialog.this, cause.getMessage(), "Export impossible",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy) {
        this.busy = busy;
        exportButton.setEnabled(!busy);
        cancelButton.setEnabled(!busy);
        tree.setEnabled(!busy);
        progress.setValue(0);
        progress.setVisible(busy);
    }

    /** Bureau s'il existe, sinon le dossier de l'utilisateur. */
    private static File defaultFolder() {
        File desktop = new File(System.getProperty("user.home"), "Desktop");
        return desktop.isDirectory() ? desktop : new File(System.getProperty("user.home"));
    }
}
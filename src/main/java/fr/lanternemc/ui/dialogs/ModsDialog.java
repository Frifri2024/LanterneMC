package fr.lanternemc.ui.dialogs;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.download.Downloader;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.mods.ModFile;
import fr.lanternemc.mods.ModManager;
import fr.lanternemc.mods.ModProject;
import fr.lanternemc.mods.ModrinthApi;
import fr.lanternemc.mods.SearchPage;
import fr.lanternemc.ui.Theme;
import fr.lanternemc.ui.components.Components;
import fr.lanternemc.ui.components.Pagination;
import fr.lanternemc.util.Http;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Fenêtre "Mods" d'une instance : recherche Modrinth, installation en un clic, liste des mods installés. */
public class ModsDialog extends JDialog {

    private static final int ICON = 44;

    private final Instance instance;
    private final ModManager manager;

    private final JTextField searchField = new JTextField();
    private final DefaultListModel<ModProject> results = new DefaultListModel<>();
    private final JList<ModProject> resultList = new JList<>(results);
    private final DefaultListModel<ModFile> installedModel = new DefaultListModel<>();
    private final JList<ModFile> installedList = new JList<>(installedModel);
    private final JButton enableButton = new JButton("Activer");
    private final JButton disableButton = new JButton("Désactiver");
    private final JButton deleteButton = new JButton("Supprimer");
    private final JLabel installedCount = Components.label(" ", 12, Font.PLAIN, Theme.TEXT_DIM);
    private final JButton installButton = Components.primaryButton("Installer");
    private final Pagination pagination = new Pagination(this::loadPage);
    private String currentQuery = "";
    /** Numéro de la dernière requête : les réponses plus anciennes sont ignorées. */
    private int requestId;

    /** Dernières pages consultées, gardées en mémoire (revenir en arrière est instantané). */
    private final Map<String, SearchPage> pageCache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, SearchPage> eldest) {
            return size() > 30;
        }
    };
    private final JLabel status = Components.label(" ", 13, Font.PLAIN, Theme.TEXT_DIM);

    /** Icônes des mods, téléchargées en arrière-plan. */
    private final Map<String, Icon> icons = new ConcurrentHashMap<>();
    private final ExecutorService iconLoader = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "mod-icons");
        t.setDaemon(true);
        return t;
    });

    public ModsDialog(Frame owner, Instance instance) {
        super(owner, "Mods — " + instance.name + " (" + instance.displayVersion() + ")", true);
        this.instance = instance;
        this.manager = new ModManager(instance, new Downloader((label, done, total) -> { }));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Rechercher sur Modrinth", buildSearchTab());
        tabs.addTab("Installés", buildInstalledTab());
        tabs.addChangeListener(e -> refreshInstalled());

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(6, 12, 8, 12));
        bottom.add(status, BorderLayout.CENTER);

        setLayout(new BorderLayout());
        add(tabs, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        setSize(780, 580);
        setLocationRelativeTo(owner);

        refreshInstalled();
        search();
    }

    // ------------------------------------------------------------ Onglets

    private JComponent buildSearchTab() {
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Rechercher un mod (Sodium, JEI, Iris…)");
        searchField.addActionListener(e -> search());
        JButton searchButton = new JButton("Rechercher");
        searchButton.addActionListener(e -> search());

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.add(searchField, BorderLayout.CENTER);
        top.add(searchButton, BorderLayout.EAST);

        resultList.setCellRenderer(new ProjectRenderer());
        resultList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultList.addListSelectionListener(e -> updateInstallButton());
        installButton.addActionListener(e -> installSelected());
        installButton.setEnabled(false);

        JPanel actions = new JPanel(new BorderLayout());
        actions.add(pagination, BorderLayout.CENTER);
        actions.add(installButton, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(resultList), BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JComponent buildInstalledTab() {
        installedList.setCellRenderer(new ModFileRenderer());
        installedList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        installedList.addListSelectionListener(e -> updateInstalledButtons());
        // Clic sur la case = activer / désactiver ce mod
        installedList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                int index = installedList.locationToIndex(e.getPoint());
                if (index < 0 || !installedList.getCellBounds(index, index).contains(e.getPoint())) return;
                if (e.getX() < 40) {
                    ModFile mod = installedModel.get(index);
                    setModsEnabled(List.of(mod), !mod.enabled());
                }
            }
        });
        // Clavier : Espace = activer / désactiver, Suppr = supprimer
        installedList.getInputMap().put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_SPACE, 0), "toggle");
        installedList.getActionMap().put("toggle", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                List<ModFile> selected = installedList.getSelectedValuesList();
                if (!selected.isEmpty()) setModsEnabled(selected, !selected.get(0).enabled());
            }
        });
        installedList.getInputMap().put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE, 0), "delete");
        installedList.getActionMap().put("delete", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                deleteSelected();
            }
        });

        enableButton.addActionListener(e -> setModsEnabled(installedList.getSelectedValuesList(), true));
        disableButton.addActionListener(e -> setModsEnabled(installedList.getSelectedValuesList(), false));
        deleteButton.addActionListener(e -> deleteSelected());
        deleteButton.putClientProperty(FlatClientProperties.STYLE, "foreground: #F87171");
        JButton folderButton = new JButton("Ouvrir le dossier mods");
        folderButton.addActionListener(e -> {
            try {
                java.nio.file.Files.createDirectories(manager.modsDir());
                Desktop.getDesktop().open(manager.modsDir().toFile());
            } catch (Exception ex) {
                status.setText("Impossible d'ouvrir le dossier : " + ex.getMessage());
            }
        });

        JLabel hint = Components.label("Clique sur la case pour activer / désactiver · Ctrl ou Maj pour en choisir plusieurs",
                12, Font.PLAIN, Theme.TEXT_MUTED);
        JPanel top = new JPanel(new BorderLayout());
        top.add(installedCount, BorderLayout.WEST);
        top.add(hint, BorderLayout.EAST);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.add(folderButton);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.add(enableButton);
        right.add(disableButton);
        right.add(deleteButton);
        JPanel actions = new JPanel(new BorderLayout());
        actions.add(left, BorderLayout.WEST);
        actions.add(right, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(installedList), BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        updateInstalledButtons();
        return panel;
    }

    // ------------------------------------------------------------ Actions

    /** Nouvelle recherche : on repart de la première page. */
    private void search() {
        currentQuery = searchField.getText().trim();
        loadPage(0);
    }

    /** Affiche une page de résultats (depuis le cache si on l'a déjà vue). */
    private void loadPage(int page) {
        String query = currentQuery;
        String key = query + "#" + page;
        int id = ++requestId;

        SearchPage cached = pageCache.get(key);
        if (cached != null) {
            showPage(page, cached);
            return;
        }

        pagination.setEnabled(false);
        status.setText(query.isEmpty() ? "Chargement des mods populaires..." : "Recherche de « " + query + " »...");
        new SwingWorker<SearchPage, Void>() {
            @Override
            protected SearchPage doInBackground() throws Exception {
                return ModrinthApi.search(query, instance.loader.modrinthId, instance.versionId, page);
            }

            @Override
            protected void done() {
                if (id != requestId) return;   // une autre page a été demandée entre-temps
                try {
                    SearchPage result = get();
                    pageCache.put(key, result);
                    showPage(page, result);
                } catch (Exception e) {
                    status.setText("Erreur : " + rootMessage(e));
                    pagination.setEnabled(true);
                }
            }
        }.execute();
    }

    private void showPage(int page, SearchPage result) {
        results.clear();
        results.addAll(result.hits());
        resultList.ensureIndexIsVisible(0);
        pagination.update(page, result.total(), ModrinthApi.PAGE_SIZE);
        status.setText(result.total() == 0 ? "Aucun mod trouvé pour " + instance.displayVersion()
                : String.format("%,d mods", result.total()).replace(',', ' '));
    }

    private void installSelected() {
        ModProject project = resultList.getSelectedValue();
        if (project == null) return;
        installButton.setEnabled(false);
        status.setText("Installation de " + project.title() + "...");
        new SwingWorker<List<String>, Void>() {
            @Override
            protected List<String> doInBackground() throws Exception {
                return manager.install(project.id(), project.title());
            }

            @Override
            protected void done() {
                try {
                    List<String> added = get();
                    status.setText(added.isEmpty() ? project.title() + " est déjà installé"
                            : "Installé : " + String.join(", ", added));
                } catch (Exception e) {
                    status.setText("Erreur : " + rootMessage(e));
                }
                resultList.repaint();
                refreshInstalled();
                updateInstallButton();
            }
        }.execute();
    }

    /** Active ou désactive les mods donnés (renommage en .disabled). */
    private void setModsEnabled(List<ModFile> selection, boolean enabled) {
        if (selection.isEmpty()) return;
        int done = 0;
        for (ModFile mod : selection) {
            try {
                manager.setEnabled(mod, enabled);
                done++;
            } catch (Exception e) {
                status.setText("Impossible de modifier " + mod.title() + " (le jeu est-il ouvert ?) : " + rootMessage(e));
            }
        }
        if (done > 0) {
            status.setText((done == 1 ? selection.get(0).title() : done + " mods") + (enabled ? " activé" : " désactivé")
                    + (done > 1 ? "s" : ""));
        }
        refreshInstalled(selection);
    }

    /** Supprime les mods sélectionnés, après confirmation. */
    private void deleteSelected() {
        List<ModFile> selection = installedList.getSelectedValuesList();
        if (selection.isEmpty()) return;
        String what = selection.size() == 1 ? "« " + selection.get(0).title() + " »" : selection.size() + " mods";
        int answer = JOptionPane.showConfirmDialog(this, "Supprimer " + what + " de cette instance ?\nLe fichier sera effacé.",
                "Supprimer", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) return;
        int done = 0;
        for (ModFile mod : selection) {
            try {
                manager.delete(mod);
                done++;
            } catch (Exception e) {
                status.setText("Impossible de supprimer " + mod.title() + " (le jeu est-il ouvert ?) : " + rootMessage(e));
            }
        }
        if (done > 0) status.setText((done == 1 ? selection.get(0).title() + " supprimé" : done + " mods supprimés"));
        refreshInstalled();
        resultList.repaint();
    }

    private void refreshInstalled() {
        refreshInstalled(List.of());
    }

    /** Recharge la liste en gardant sélectionnés les mods donnés. */
    private void refreshInstalled(List<ModFile> keepSelected) {
        java.util.Set<String> names = new java.util.HashSet<>();
        keepSelected.forEach(m -> names.add(m.fileName()));
        installedModel.clear();
        List<ModFile> files = manager.files();
        files.forEach(installedModel::addElement);
        List<Integer> indices = new java.util.ArrayList<>();
        for (int i = 0; i < files.size(); i++) if (names.contains(files.get(i).fileName())) indices.add(i);
        installedList.setSelectedIndices(indices.stream().mapToInt(Integer::intValue).toArray());

        long disabled = files.stream().filter(m -> !m.enabled()).count();
        installedCount.setText(files.isEmpty() ? "Aucun mod installé"
                : files.size() + " mod" + (files.size() > 1 ? "s" : "")
                + (disabled > 0 ? " · " + disabled + " désactivé" + (disabled > 1 ? "s" : "") : ""));
        updateInstalledButtons();
    }

    private void updateInstalledButtons() {
        List<ModFile> selection = installedList.getSelectedValuesList();
        enableButton.setEnabled(selection.stream().anyMatch(m -> !m.enabled()));
        disableButton.setEnabled(selection.stream().anyMatch(ModFile::enabled));
        deleteButton.setEnabled(!selection.isEmpty());
    }

    private void updateInstallButton() {
        ModProject p = resultList.getSelectedValue();
        installButton.setEnabled(p != null && !manager.isInstalled(p.id()));
        installButton.setText(p != null && manager.isInstalled(p.id()) ? "Déjà installé" : "Installer");
    }

    // ------------------------------------------------------------ Affichage d'un résultat

    private class ProjectRenderer extends JPanel implements ListCellRenderer<ModProject> {

        private final JLabel icon = new JLabel();
        private final JLabel title = new JLabel();
        private final JLabel description = new JLabel();

        ProjectRenderer() {
            super(new BorderLayout(12, 0));
            setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
            icon.setPreferredSize(new Dimension(ICON, ICON));
            description.setForeground(Theme.TEXT_DIM);
            JPanel texts = new JPanel(new GridLayout(2, 1, 0, 2));
            texts.setOpaque(false);
            texts.add(title);
            texts.add(description);
            add(icon, BorderLayout.WEST);
            add(texts, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends ModProject> list, ModProject p, int index,
                                                      boolean selected, boolean focus) {
            boolean installed = manager.isInstalled(p.id());
            title.setText("<html><b>" + escape(p.title()) + "</b>&nbsp;&nbsp;<font color='#A8B0BC'>par "
                    + escape(p.author()) + " · " + formatDownloads(p.downloads()) + "</font>"
                    + (installed ? "&nbsp;&nbsp;<font color='#4CA334'>✓ Installé</font>" : "") + "</html>");
            description.setText(p.description());
            icon.setIcon(iconFor(p));
            setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            return this;
        }
    }

    /** Ligne d'un mod installé : case à cocher (activé), nom, version / fichier, étiquette "Désactivé". */
    private static class ModFileRenderer extends JPanel implements ListCellRenderer<ModFile> {

        private final JCheckBox box = new JCheckBox();
        private final JLabel text = new JLabel();

        ModFileRenderer() {
            super(new BorderLayout(10, 0));
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            box.setOpaque(false);
            add(box, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends ModFile> list, ModFile mod, int index,
                                                      boolean selected, boolean focus) {
            box.setSelected(mod.enabled());
            String details = (mod.version().isEmpty() ? "" : escape(mod.version()) + " · ") + escape(mod.fileName());
            text.setText("<html><font color='" + (mod.enabled() ? "#F3F5F8" : "#667085") + "'><b>" + escape(mod.title())
                    + "</b></font>&nbsp;&nbsp;<font color='" + (mod.enabled() ? "#A8B0BC" : "#667085") + "'>" + details + "</font>"
                    + (mod.enabled() ? "" : "&nbsp;&nbsp;<font color='#F5A524'>Désactivé</font>")
                    + (mod.projectId() == null ? "&nbsp;&nbsp;<font color='#667085'>(ajouté à la main)</font>" : "")
                    + "</html>");
            setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            return this;
        }
    }

    private Icon iconFor(ModProject p) {
        Icon cached = icons.get(p.id());
        if (cached != null) return cached;
        Icon placeholder = new ImageIcon(new BufferedImage(ICON, ICON, BufferedImage.TYPE_INT_ARGB));
        icons.put(p.id(), placeholder);
        if (!p.iconUrl().isEmpty()) {
            iconLoader.execute(() -> {
                try {
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(Http.getBytes(p.iconUrl())));
                    if (img == null) return;   // format non lu par Java (webp…) : on garde le carré vide
                    icons.put(p.id(), new ImageIcon(img.getScaledInstance(ICON, ICON, Image.SCALE_SMOOTH)));
                    SwingUtilities.invokeLater(resultList::repaint);
                } catch (Exception ignored) {
                }
            });
        }
        return placeholder;
    }

    // ------------------------------------------------------------ Outils

    private static String formatDownloads(long n) {
        if (n >= 1_000_000) return String.format("%.1f M téléchargements", n / 1_000_000.0);
        if (n >= 1_000) return String.format("%.0f k téléchargements", n / 1_000.0);
        return n + " téléchargements";
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String rootMessage(Exception e) {
        Throwable t = e;
        while (t.getCause() != null) t = t.getCause();
        return t.getMessage();
    }

    @Override
    public void dispose() {
        iconLoader.shutdownNow();
        super.dispose();
    }
}
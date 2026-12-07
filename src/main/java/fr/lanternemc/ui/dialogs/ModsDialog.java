package fr.lanternemc.ui.dialogs;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.download.Downloader;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.mods.InstalledMod;
import fr.lanternemc.mods.ModManager;
import fr.lanternemc.mods.ModProject;
import fr.lanternemc.mods.ModrinthApi;
import fr.lanternemc.mods.SearchPage;
import fr.lanternemc.ui.Theme;
import fr.lanternemc.ui.components.Animator;
import fr.lanternemc.ui.components.Backdrop;
import fr.lanternemc.ui.components.Components;
import fr.lanternemc.ui.components.Pagination;
import fr.lanternemc.util.Http;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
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
    private final DefaultListModel<InstalledMod> installedModel = new DefaultListModel<>();
    private final JList<InstalledMod> installedList = new JList<>(installedModel);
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
        installedList.setCellRenderer((list, mod, index, selected, focus) -> {
            JLabel l = new JLabel("<html><b>" + escape(mod.title()) + "</b>&nbsp;&nbsp;<font color='#A8B0BC'>"
                    + escape(mod.versionNumber()) + " · " + escape(mod.fileName()) + "</font></html>");
            l.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
            l.setOpaque(true);
            l.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            return l;
        });

        JButton removeButton = new JButton("Supprimer");
        removeButton.addActionListener(e -> removeSelected());
        JButton folderButton = new JButton("Ouvrir le dossier mods");
        folderButton.addActionListener(e -> {
            try {
                java.nio.file.Files.createDirectories(manager.modsDir());
                Desktop.getDesktop().open(manager.modsDir().toFile());
            } catch (Exception ex) {
                status.setText("Impossible d'ouvrir le dossier : " + ex.getMessage());
            }
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(folderButton);
        actions.add(removeButton);

        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        panel.add(new JScrollPane(installedList), BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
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

    private void removeSelected() {
        InstalledMod mod = installedList.getSelectedValue();
        if (mod == null) return;
        try {
            manager.remove(mod.projectId());
            status.setText(mod.title() + " supprimé");
        } catch (Exception e) {
            status.setText("Erreur : " + rootMessage(e));
        }
        refreshInstalled();
        resultList.repaint();
    }

    private void refreshInstalled() {
        installedModel.clear();
        manager.installed().forEach(installedModel::addElement);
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
package fr.lanternemc.ui.dialogs;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.config.Settings;
import fr.lanternemc.game.Version;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.instance.InstanceManager;
import fr.lanternemc.loader.FabricInstaller;
import fr.lanternemc.loader.ModLoader;
import fr.lanternemc.ui.components.Components;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Set;

/** Fenêtre "Nouvelle instance" : un nom, un loader et une version. */
public class NewInstanceDialog extends JDialog {

    /** Versions compatibles Fabric, chargées une seule fois. */
    private static Set<String> fabricVersions;

    private final List<Version> versions;
    private final Settings settings;
    private final JTextField nameField = new JTextField(22);
    private final JComboBox<ModLoader> loaderBox = new JComboBox<>(ModLoader.values());
    private final JComboBox<Version> versionBox = new JComboBox<>();
    private final JCheckBox snapshotsBox;
    private final JCheckBox oldBox;
    private final JButton createButton = Components.primaryButton("Créer");
    private Instance created;

    public NewInstanceDialog(Frame owner, List<Version> versions, Settings settings) {
        super(owner, "Nouvelle instance", true);
        this.versions = versions;
        this.settings = settings;
        snapshotsBox = new JCheckBox("Snapshots", settings.showSnapshots);
        oldBox = new JCheckBox("Alpha/Bêta", settings.showOldVersions);

        nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Ex : Survie, Créatif, PvP…");
        loaderBox.addActionListener(e -> onLoaderChanged());
        snapshotsBox.addActionListener(e -> fillVersions());
        oldBox.addActionListener(e -> fillVersions());
        fillVersions();

        JButton cancel = new JButton("Annuler");
        cancel.addActionListener(e -> dispose());
        createButton.addActionListener(e -> create());
        getRootPane().setDefaultButton(createButton);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;

        c.gridx = 0; c.gridy = 0; form.add(new JLabel("Nom :"), c);
        c.gridx = 1; c.weightx = 1; form.add(nameField, c);
        c.gridx = 0; c.gridy = 1; c.weightx = 0; form.add(new JLabel("Loader :"), c);
        c.gridx = 1; form.add(loaderBox, c);
        c.gridx = 0; c.gridy = 2; form.add(new JLabel("Version :"), c);
        c.gridx = 1; form.add(versionBox, c);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        filters.add(snapshotsBox);
        filters.add(Box.createHorizontalStrut(12));
        filters.add(oldBox);
        c.gridy = 3; form.add(filters, c);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 12));
        buttons.add(cancel);
        buttons.add(createButton);

        setLayout(new BorderLayout());
        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }

    /** Ouvre la fenêtre et renvoie l'instance créée (null si annulé). */
    public Instance showDialog() {
        setVisible(true);
        return created;
    }

    private ModLoader selectedLoader() {
        return (ModLoader) loaderBox.getSelectedItem();
    }

    /** Fabric choisi : on charge la liste des versions compatibles (une seule fois). */
    private void onLoaderChanged() {
        if (selectedLoader() != ModLoader.FABRIC || fabricVersions != null) {
            fillVersions();
            return;
        }
        versionBox.removeAllItems();
        versionBox.setEnabled(false);
        createButton.setEnabled(false);
        new SwingWorker<Set<String>, Void>() {
            @Override
            protected Set<String> doInBackground() throws Exception {
                return FabricInstaller.supportedGameVersions();
            }

            @Override
            protected void done() {
                try {
                    fabricVersions = get();
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(NewInstanceDialog.this,
                            "Impossible de charger les versions Fabric", "Erreur", JOptionPane.ERROR_MESSAGE);
                    loaderBox.setSelectedItem(ModLoader.VANILLA);
                }
                versionBox.setEnabled(true);
                createButton.setEnabled(true);
                fillVersions();
            }
        }.execute();
    }

    private void fillVersions() {
        boolean fabric = selectedLoader() == ModLoader.FABRIC;
        if (fabric && fabricVersions == null) return;   // encore en chargement
        versionBox.removeAllItems();
        for (Version v : versions) {
            boolean shown = v.isRelease() || (v.isSnapshot() && snapshotsBox.isSelected())
                    || (v.isOld() && oldBox.isSelected());
            if (shown && (!fabric || fabricVersions.contains(v.id()))) versionBox.addItem(v);
        }
    }

    private void create() {
        String name = nameField.getText().trim();
        Version version = (Version) versionBox.getSelectedItem();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Donne un nom à ton instance");
            return;
        }
        if (version == null) return;
        try {
            created = InstanceManager.create(name, version.id(), selectedLoader(), settings.defaultRamMb);
            settings.showSnapshots = snapshotsBox.isSelected();
            settings.showOldVersions = oldBox.isSelected();
            settings.save();
            dispose();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }
}
package fr.lanternemc.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.fonts.inter.FlatInterFont;

import javax.swing.*;
import java.awt.*;
import java.net.URL;

/** Couleurs, police et style global de l'interface. */
public final class Theme {

    // Fond et surfaces
    public static final Color BG = new Color(0x0B0E13);
    public static final Color SIDEBAR = new Color(15, 18, 24, 240);
    public static final Color CARD = new Color(22, 26, 34, 225);
    public static final Color CARD_BORDER = new Color(255, 255, 255, 20);
    public static final Color TILE = new Color(255, 255, 255, 0);
    public static final Color TILE_HOVER = new Color(255, 255, 255, 14);
    public static final Color TILE_SELECTED = new Color(255, 255, 255, 24);

    // Textes
    public static final Color TEXT = new Color(0xF3F5F8);
    public static final Color TEXT_DIM = new Color(0x98A2B3);
    public static final Color TEXT_MUTED = new Color(0x667085);

    // Accents
    public static final Color GREEN = new Color(0x3C8527);
    public static final Color GREEN_LIGHT = new Color(0x58C13A);
    public static final Color AMBER = new Color(0xF5A524);

    /** Style FlatLaf des boutons principaux (verts). */
    public static final String PRIMARY_BUTTON = "arc: 14; background: #3C8527; foreground: #FFFFFF;"
            + "hoverBackground: #4A9F31; pressedBackground: #2E6A1E; disabledBackground: #26331F;"
            + "disabledText: #7C8A76; borderWidth: 0; focusWidth: 0; font: bold";

    /** Style FlatLaf des boutons discrets (semi-transparents). */
    public static final String GHOST_BUTTON = "arc: 12; background: #FFFFFF12; hoverBackground: #FFFFFF22;"
            + "pressedBackground: #FFFFFF30; foreground: #F3F5F8; borderWidth: 0; focusWidth: 0";

    private Theme() {}

    public static void setup() {
        FlatInterFont.install();
        FlatLaf.setPreferredFontFamily(FlatInterFont.FAMILY);
        FlatLaf.setPreferredLightFontFamily(FlatInterFont.FAMILY_LIGHT);
        FlatLaf.setPreferredSemiboldFontFamily(FlatInterFont.FAMILY_SEMIBOLD);
        FlatDarkLaf.setup();

        UIManager.put("defaultFont", UIManager.getFont("defaultFont").deriveFont(13f));
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("ProgressBar.arc", 999);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("Component.accentColor", GREEN_LIGHT);
        UIManager.put("Component.focusColor", GREEN);
        UIManager.put("Slider.thumbColor", GREEN_LIGHT);
        UIManager.put("Slider.trackValueColor", GREEN_LIGHT);
        UIManager.put("Slider.trackColor", new Color(255, 255, 255, 30));
        UIManager.put("CheckBox.icon.selectedBackground", GREEN);
        UIManager.put("PopupMenu.borderCornerRadius", 12);
        UIManager.put("Popup.borderCornerRadius", 12);
        UIManager.put("ToolTip.background", new Color(0x1B2029));
        // Barre de titre de la fenêtre aux couleurs du launcher (Windows 10/11)
        UIManager.put("TitlePane.unifiedBackground", true);
        UIManager.put("RootPane.background", BG);
        UIManager.put("TitlePane.background", BG);
    }

    /** Le logo (src/main/resources/logo.png), ou null. */
    public static Image logo() {
        URL url = Theme.class.getResource("/logo.png");
        return url != null ? new ImageIcon(url).getImage() : null;
    }
}
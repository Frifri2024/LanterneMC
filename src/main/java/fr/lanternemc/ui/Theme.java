package fr.lanternemc.ui;

import com.formdev.flatlaf.FlatDarkLaf;

import javax.swing.*;
import java.awt.*;
import java.net.URL;

/** Couleurs et style global de l'interface. */
public final class Theme {

    public static final Color GREEN = new Color(0x3C8527);
    public static final Color TEXT_DIM = new Color(0xA8B0BC);
    public static final Color CARD = new Color(18, 20, 26, 210);
    public static final Color CARD_BORDER = new Color(255, 255, 255, 28);
    public static final Color TILE = new Color(22, 24, 30, 215);
    public static final Color TILE_HOVER = new Color(38, 42, 52, 235);

    /** Style FlatLaf des boutons principaux (verts). */
    public static final String PRIMARY_BUTTON = "arc: 12; background: #3C8527; foreground: #FFFFFF;"
            + "hoverBackground: #4CA334; pressedBackground: #2E6A1E; disabledBackground: #2A3A2A;"
            + "borderWidth: 0; focusWidth: 0";

    /** Style FlatLaf des boutons discrets (semi-transparents). */
    public static final String GHOST_BUTTON = "arc: 12; background: #FFFFFF18; hoverBackground: #FFFFFF30;"
            + "foreground: #FFFFFF; borderWidth: 0; focusWidth: 0";

    private Theme() {}

    public static void setup() {
        FlatDarkLaf.setup();
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("ProgressBar.arc", 999);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("Component.accentColor", GREEN);
        UIManager.put("Component.focusColor", GREEN);
        UIManager.put("Slider.thumbColor", new Color(0x4CA334));
        UIManager.put("Slider.trackValueColor", GREEN);
        UIManager.put("CheckBox.icon.selectedBackground", GREEN);
    }

    /** Le logo (src/main/resources/logo.png), ou null. */
    public static Image logo() {
        URL url = Theme.class.getResource("/logo.png");
        return url != null ? new ImageIcon(url).getImage() : null;
    }
}
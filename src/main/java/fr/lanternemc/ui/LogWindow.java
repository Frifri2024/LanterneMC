package fr.lanternemc.ui;

import javax.swing.*;
import java.awt.*;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/** Fenêtre "Logs" : affiche tout ce qui passe par System.out / System.err. */
public class LogWindow extends JFrame {

    private static final int MAX_CHARS = 300_000;

    private final JTextArea area = new JTextArea();

    public LogWindow() {
        super("LanterneMC — Logs");
        setSize(950, 550);
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        Image logo = Theme.logo();
        if (logo != null) setIconImage(logo);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        add(new JScrollPane(area));
        redirectConsole();
    }

    private void redirectConsole() {
        PrintStream original = System.out;
        OutputStream toWindow = new OutputStream() {
            private final ByteArrayOutputStream line = new ByteArrayOutputStream();

            @Override
            public synchronized void write(int b) {
                if (b == '\n') {
                    String text = line.toString(StandardCharsets.UTF_8);
                    line.reset();
                    original.println(text);
                    SwingUtilities.invokeLater(() -> append(text));
                } else if (b != '\r') {
                    line.write(b);
                }
            }
        };
        PrintStream stream = new PrintStream(toWindow, true, StandardCharsets.UTF_8);
        System.setOut(stream);
        System.setErr(stream);
    }

    private void append(String text) {
        area.append(text + "\n");
        if (area.getDocument().getLength() > MAX_CHARS) area.replaceRange("", 0, MAX_CHARS / 3);
        area.setCaretPosition(area.getDocument().getLength());
    }
}
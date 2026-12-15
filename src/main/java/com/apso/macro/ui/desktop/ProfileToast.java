package com.apso.macro.ui.desktop;

import javax.swing.JComponent;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * Aviso rápido no canto da tela com a cor e o nome do perfil. Não pega o foco (não atrapalha jogo
 * nem digitação), fica por cima das janelas e some sozinho.
 */
public final class ProfileToast {

    private static final int DURATION_MS = 2000;
    private JWindow window;
    private Timer hideTimer;

    /** Pode ser chamado de qualquer thread. */
    public void show(String title, String name, String hex) {
        SwingUtilities.invokeLater(() -> showNow(title, name, hex));
    }

    private void showNow(String title, String name, String hex) {
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        if (window == null) {
            window = new JWindow();
            window.setAlwaysOnTop(true);
            window.setFocusableWindowState(false);
            window.setFocusable(false);
            window.setType(java.awt.Window.Type.POPUP);
        }
        Color color = TrayIcons.parse(hex);
        Panel panel = new Panel(title, name, color);
        window.setContentPane(panel);
        window.pack();
        Dimension d = window.getSize();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        window.setLocation(screen.x + screen.width - d.width - 24, screen.y + screen.height - d.height - 24);
        try {
            window.setShape(new RoundRectangle2D.Double(0, 0, d.width, d.height, 18, 18));
        } catch (UnsupportedOperationException ignored) {
            // sem cantos arredondados
        }
        window.setVisible(true);
        if (hideTimer != null) {
            hideTimer.stop();
        }
        hideTimer = new Timer(DURATION_MS, e -> window.setVisible(false));
        hideTimer.setRepeats(false);
        hideTimer.start();
    }

    public void dispose() {
        SwingUtilities.invokeLater(() -> {
            if (hideTimer != null) {
                hideTimer.stop();
            }
            if (window != null) {
                window.dispose();
            }
        });
    }

    private static final class Panel extends JComponent {
        private final String title;
        private final String name;
        private final Color color;
        private final Font small = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        private final Font big = new Font(Font.SANS_SERIF, Font.BOLD, 18);

        Panel(String title, String name, Color color) {
            this.title = title;
            this.name = name;
            this.color = color;
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fb = getFontMetrics(big);
            FontMetrics fs = getFontMetrics(small);
            int text = Math.max(fb.stringWidth(name), fs.stringWidth(title));
            return new Dimension(Math.min(520, Math.max(220, text + 84)), 70);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g.setColor(new Color(0x1B, 0x1F, 0x23));
            g.fillRect(0, 0, w, h);
            g.setColor(color);
            g.fillRect(0, 0, 8, h);
            g.fillOval(22, h / 2 - 13, 26, 26);
            g.setColor(new Color(0xA8, 0xB0, 0xB8));
            g.setFont(small);
            g.drawString(title, 62, 28);
            g.setColor(Color.WHITE);
            g.setFont(big);
            String shown = name;
            FontMetrics fm = g.getFontMetrics();
            while (fm.stringWidth(shown) > w - 76 && shown.length() > 2) {
                shown = shown.substring(0, shown.length() - 2) + "…";
            }
            g.drawString(shown, 62, 52);
            g.dispose();
        }
    }
}

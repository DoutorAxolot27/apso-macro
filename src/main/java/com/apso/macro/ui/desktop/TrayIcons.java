package com.apso.macro.ui.desktop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Desenha o ícone do relógio: círculo na cor do perfil com a inicial do nome. */
public final class TrayIcons {

    private TrayIcons() {
    }

    public static Color parse(String hex) {
        try {
            return Color.decode(hex);
        } catch (RuntimeException e) {
            return new Color(0x2E, 0xCC, 0x71);
        }
    }

    /** Texto escuro em cores claras, branco nas escuras. */
    public static Color contrast(Color c) {
        double l = (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) / 255.0;
        return l > 0.62 ? new Color(0x16, 0x1A, 0x1D) : Color.WHITE;
    }

    public static BufferedImage icon(int size, String hex, String name, boolean paused) {
        Color c = parse(hex);
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(paused ? new Color(0x80, 0x80, 0x80) : c);
        g.fillOval(0, 0, size - 1, size - 1);
        g.setColor(new Color(0, 0, 0, 90));
        g.setStroke(new BasicStroke(Math.max(1f, size / 16f)));
        g.drawOval(0, 0, size - 1, size - 1);
        String letter = name == null || name.isBlank() ? "A" : name.strip().substring(0, 1).toUpperCase();
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.round(size * 0.62f)));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(contrast(paused ? Color.GRAY : c));
        int x = (size - fm.stringWidth(letter)) / 2;
        int y = (size - fm.getHeight()) / 2 + fm.getAscent();
        g.drawString(letter, x, y);
        g.dispose();
        return img;
    }
}

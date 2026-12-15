package com.apso.macro.ui;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.Map;

/**
 * "APSO MACRO" em letras de pixel (desenho próprio, 5x7, com sombra deslocada de 1 pixel),
 * bem apagado no fundo da janela. Não recebe cliques.
 */
final class PixelWatermark extends Canvas {

    private static final Map<Character, String[]> GLYPHS = Map.of(
            'A', new String[]{".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"},
            'P', new String[]{"####.", "#...#", "#...#", "####.", "#....", "#....", "#...."},
            'S', new String[]{".####", "#....", "#....", ".###.", "....#", "....#", "####."},
            'O', new String[]{".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."},
            'M', new String[]{"#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"},
            'C', new String[]{".####", "#....", "#....", "#....", "#....", "#....", ".####"},
            'R', new String[]{"####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"});

    static final String TEXT = "APSO MACRO";

    PixelWatermark(double pixel, boolean dark) {
        int cols = 0;
        for (char ch : TEXT.toCharArray()) {
            cols += (ch == ' ' ? 3 : 5) + 1;
        }
        setWidth((cols + 1) * pixel);
        setHeight(8 * pixel);
        setMouseTransparent(true);
        setFocusTraversable(false);
        draw(pixel, dark);
    }

    private void draw(double px, boolean dark) {
        GraphicsContext g = getGraphicsContext2D();
        Color face = dark ? Color.web("#2fbf71") : Color.web("#1f8a52");
        Color shade = dark ? Color.web("#000000") : Color.web("#0b2f1c");
        // Sombra primeiro (1 pixel para baixo e para a direita), depois a face.
        paint(g, px, px, px, shade);
        paint(g, px, 0, 0, face);
    }

    private static void paint(GraphicsContext g, double px, double dx, double dy, Color color) {
        g.setFill(color);
        double x = 0;
        for (char ch : TEXT.toCharArray()) {
            if (ch == ' ') {
                x += 4 * px;
                continue;
            }
            String[] rows = GLYPHS.get(ch);
            for (int r = 0; r < rows.length; r++) {
                for (int c = 0; c < rows[r].length(); c++) {
                    if (rows[r].charAt(c) == '#') {
                        g.fillRect(x + c * px + dx, r * px + dy, px, px);
                    }
                }
            }
            x += 6 * px;
        }
    }
}

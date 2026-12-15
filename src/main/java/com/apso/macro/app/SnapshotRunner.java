package com.apso.macro.app;

import com.apso.macro.ui.MainView;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Ferramenta de desenvolvimento: abre cada tela, salva um PNG e fecha o app.
 * Não aperta teclas do simulador (o knob mexeria no volume real).
 */
final class SnapshotRunner {

    private final MainView view;
    private final Path dir;
    private final Deque<Runnable> steps = new ArrayDeque<>();

    SnapshotRunner(MainView view, Path dir) {
        this.view = view;
        this.dir = dir;
    }

    void start() {
        for (MainView.ViewId id : MainView.ViewId.values()) {
            steps.add(() -> view.show(id));
            steps.add(() -> save(id.name().toLowerCase()));
        }
        steps.add(() -> {
            view.ctx().settings.theme = "light";
            view.applyTheme();
            view.show(MainView.ViewId.ACTIONS);
        });
        steps.add(() -> save("actions-light"));
        steps.add(Platform::exit);
        next();
    }

    private void next() {
        Runnable step = steps.poll();
        if (step == null) {
            return;
        }
        PauseTransition p = new PauseTransition(Duration.millis(350));
        p.setOnFinished(e -> {
            step.run();
            next();
        });
        p.play();
    }

    private void save(String name) {
        try {
            Files.createDirectories(dir);
            WritableImage img = view.root().getScene().snapshot(null);
            int w = (int) img.getWidth();
            int h = (int) img.getHeight();
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            PixelReader r = img.getPixelReader();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    out.setRGB(x, y, r.getArgb(x, y));
                }
            }
            ImageIO.write(out, "png", dir.resolve(name + ".png").toFile());
        } catch (IOException e) {
            System.err.println("snapshot falhou: " + e);
        }
    }
}

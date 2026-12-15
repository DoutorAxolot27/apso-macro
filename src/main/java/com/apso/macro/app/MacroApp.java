package com.apso.macro.app;

import com.apso.macro.ui.MainView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Aplicação JavaFX: cria o contexto, a janela e lembra tamanho/estado ao fechar. */
public final class MacroApp extends Application {

    private static final Logger LOG = Logger.getLogger(MacroApp.class.getName());

    private AppContext ctx;
    private MainView view;
    private Stage stage;
    private SingleInstance instance;
    private com.apso.macro.ui.desktop.TrayController tray;
    private final com.apso.macro.ui.desktop.ProfileToast toast = new com.apso.macro.ui.desktop.ProfileToast();
    private boolean exiting;

    @Override
    public void start(Stage stage) {
        List<String> raw = getParameters().getRaw();
        Path home = argValue(raw, "--home").map(Path::of).orElse(null);
        Path snapshotDir = argValue(raw, "--snapshot").map(Path::of).orElse(null);
        boolean startHidden = raw.contains("--tray");
        this.stage = stage;

        if (snapshotDir == null) {
            // Um só APSO Macro no PC, mesmo com --home diferente: dois leriam o MacroPad em dobro.
            try {
                instance = SingleInstance.acquire(com.apso.macro.platform.PlatformAdapter.detect().defaultDataDir(),
                        () -> Platform.runLater(this::showWindow));
                if (instance == null) {
                    Platform.exit();
                    System.exit(0);
                    return;
                }
            } catch (IOException e) {
                LOG.warning("Trava de instância única indisponível: " + e.getMessage());
            }
        }

        try {
            ctx = AppContext.create(home);
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.SEVERE, "Falha ao iniciar", e);
            Alert a = new Alert(Alert.AlertType.ERROR,
                    "Não foi possível abrir a pasta de dados / Could not open the data folder:\n" + e.getMessage());
            a.setHeaderText("APSO Macro");
            a.showAndWait();
            Platform.exit();
            return;
        }

        view = new MainView(ctx);
        Scene scene = new Scene(view.root(), ctx.settings.windowWidth, ctx.settings.windowHeight);
        view.attach(scene);

        stage.setTitle("APSO Macro");
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        try (InputStream in = getClass().getResourceAsStream("/icons/apso-macro.png")) {
            if (in != null) {
                stage.getIcons().add(new Image(in));
            }
        } catch (IOException ignored) {
            // sem ícone
        }
        stage.setScene(scene);
        stage.setMaximized(ctx.settings.maximized);
        if (snapshotDir == null) {
            com.apso.macro.platform.Autostart.refreshIfEnabled();
        }
        boolean useTray = snapshotDir == null && com.apso.macro.ui.desktop.TrayController.isSupported();
        if (useTray) {
            Platform.setImplicitExit(false);
            tray = new com.apso.macro.ui.desktop.TrayController(new com.apso.macro.ui.desktop.TrayController.Callbacks() {
                @Override
                public void open() {
                    Platform.runLater(MacroApp.this::showWindow);
                }

                @Override
                public void switchProfile(String id) {
                    Platform.runLater(() -> ctx.profiles.activate(id));
                }

                @Override
                public void setPaused(boolean paused) {
                    Platform.runLater(() -> {
                        ctx.router.setPaused(paused);
                        view.refreshHeader();
                        updateTray();
                    });
                }

                @Override
                public void exit() {
                    Platform.runLater(MacroApp.this::exitApp);
                }
            });
            updateTray();
        }
        ctx.profiles.addListener(new com.apso.macro.profile.ProfileManager.Listener() {
            @Override
            public void profilesChanged() {
                Platform.runLater(MacroApp.this::updateTray);
            }

            @Override
            public void activeChanged(com.apso.macro.profile.Profile active) {
                Platform.runLater(() -> {
                    updateTray();
                    if (ctx.settings.profileToast && snapshotDir == null) {
                        toast.show(view.i18n().t("toast.profile"), active.name(), active.displayColor());
                    }
                });
            }
        });

        stage.setOnCloseRequest(e -> {
            if (!view.confirmClose()) {
                e.consume();
                return;
            }
            rememberWindow(stage);
            if (tray != null && ctx.settings.closeToTray && !exiting) {
                // Continua rodando perto do relógio: as macros seguem funcionando.
                e.consume();
                stage.hide();
                ctx.saveSettings();
                if (!ctx.settings.trayHintShown) {
                    ctx.settings.trayHintShown = true;
                    ctx.saveSettings();
                    tray.notify("APSO Macro", view.i18n().t("tray.stillRunning"));
                }
            } else {
                exitApp();
            }
        });
        if (!startHidden || tray == null) {
            stage.show();
        }

        if (snapshotDir != null) {
            new SnapshotRunner(view, snapshotDir).start();
        }
    }

    private void showWindow() {
        if (stage == null || view == null) {
            return;
        }
        stage.show();
        stage.setIconified(false);
        stage.toFront();
        stage.requestFocus();
    }

    private void updateTray() {
        if (tray == null || ctx == null || view == null) {
            return;
        }
        var i18n = view.i18n();
        var active = ctx.profiles.active();
        java.util.List<com.apso.macro.ui.desktop.TrayController.Item> items = new java.util.ArrayList<>();
        for (var p : ctx.profiles.profiles()) {
            items.add(new com.apso.macro.ui.desktop.TrayController.Item(p.id(), p.name(), p.displayColor(),
                    active != null && active.id().equals(p.id())));
        }
        tray.update(items, ctx.router.isPaused(), new com.apso.macro.ui.desktop.TrayController.Texts(
                i18n.t("tray.open"), i18n.t("tray.profiles"), i18n.t("tray.pause"), i18n.t("tray.exit"),
                i18n.t("tray.tooltip")));
    }

    /** Fecha de verdade (menu "Sair" ou quando o ícone do relógio não existe). */
    private void exitApp() {
        if (exiting) {
            return;
        }
        if (stage.isShowing() && !view.confirmClose()) {
            return;
        }
        exiting = true;
        if (stage.isShowing()) {
            rememberWindow(stage);
        }
        Platform.exit();
    }

    private void rememberWindow(Stage stage) {
        ctx.settings.maximized = stage.isMaximized();
        if (!stage.isMaximized()) {
            ctx.settings.windowWidth = stage.getWidth();
            ctx.settings.windowHeight = stage.getHeight();
        }
    }

    @Override
    public void stop() {
        if (tray != null) {
            tray.remove();
        }
        toast.dispose();
        if (ctx != null) {
            ctx.close();
        }
        if (instance != null) {
            instance.close();
        }
        // O AWT (ícone do relógio) mantém a JVM viva; aqui tudo já foi salvo.
        System.exit(0);
    }

    static Optional<String> argValue(List<String> args, String name) {
        for (int i = 0; i < args.size(); i++) {
            String a = args.get(i);
            if (a.equals(name) && i + 1 < args.size()) {
                return Optional.of(args.get(i + 1));
            }
            if (a.startsWith(name + "=")) {
                return Optional.of(a.substring(name.length() + 1));
            }
        }
        return Optional.empty();
    }
}

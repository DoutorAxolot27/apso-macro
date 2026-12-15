package com.apso.macro.ui;

import com.apso.macro.app.AppContext;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.io.IOException;

/** Idioma, tema e pasta de dados. As escolhas são salvas na hora. */
public final class SettingsView {

    private final MainView main;
    private final AppContext ctx;
    private final I18n i18n;
    private final VBox root = new VBox(16);

    SettingsView(MainView main) {
        this.main = main;
        this.ctx = main.ctx();
        this.i18n = main.i18n();
        build();
    }

    public Node root() {
        return root;
    }

    private void build() {
        root.getStyleClass().add("view");

        ComboBox<String> language = new ComboBox<>();
        language.getItems().setAll(I18n.LANGUAGES);
        language.setConverter(converter("settings.language."));
        language.setValue(ctx.settings.language);
        language.valueProperty().addListener((o, a, b) -> {
            if (b == null || b.equals(ctx.settings.language)) {
                return;
            }
            ctx.settings.language = b;
            ctx.saveSettings();
            Platform.runLater(main::rebuild);
        });

        ComboBox<String> theme = new ComboBox<>();
        theme.getItems().setAll("dark", "light");
        theme.setConverter(converter("settings.theme."));
        theme.setValue(ctx.settings.theme);
        theme.valueProperty().addListener((o, a, b) -> {
            if (b == null) {
                return;
            }
            ctx.settings.theme = b;
            ctx.saveSettings();
            main.applyTheme();
            Platform.runLater(main::rebuild);
        });

        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(10);
        g.addRow(0, Ui.muted(i18n.t("settings.language")), language);
        g.addRow(1, Ui.muted(i18n.t("settings.theme")), theme);
        VBox appearance = new VBox(10, Ui.section(i18n.t("settings.appearance")), g);
        appearance.getStyleClass().add("card");

        javafx.scene.control.CheckBox toTray = new javafx.scene.control.CheckBox(i18n.t("settings.closeToTray"));
        toTray.setSelected(ctx.settings.closeToTray);
        toTray.selectedProperty().addListener((o, a, b) -> {
            ctx.settings.closeToTray = b;
            ctx.saveSettings();
        });
        javafx.scene.control.CheckBox toastBox = new javafx.scene.control.CheckBox(i18n.t("settings.profileToast"));
        toastBox.setSelected(ctx.settings.profileToast);
        toastBox.selectedProperty().addListener((o, a, b) -> {
            ctx.settings.profileToast = b;
            ctx.saveSettings();
        });
        javafx.scene.control.CheckBox autostart = new javafx.scene.control.CheckBox(i18n.t("settings.autostart"));
        Label autostartHint = Ui.muted("");
        autostartHint.setWrapText(true);
        var command = com.apso.macro.platform.Autostart.command();
        autostart.setSelected(com.apso.macro.platform.Autostart.isEnabled());
        if (command.isEmpty()) {
            autostart.setDisable(!autostart.isSelected());
            autostartHint.setText(i18n.t("settings.autostartNotInstalled"));
        } else {
            autostartHint.setText(i18n.t("settings.autostartHint"));
        }
        autostart.selectedProperty().addListener((o, a, b) -> {
            try {
                if (b) {
                    com.apso.macro.platform.Autostart.enable(command.orElseThrow(() -> new IOException("not installed")));
                    main.setStatus(i18n.t("settings.autostartOn"), "status-ok");
                } else {
                    com.apso.macro.platform.Autostart.disable();
                    main.setStatus(i18n.t("settings.autostartOff"), "status-ok");
                }
            } catch (IOException | RuntimeException ex) {
                main.setStatus(i18n.t("settings.autostartFailed", String.valueOf(ex.getMessage())), "status-error");
            }
        });
        VBox background = new VBox(10, Ui.section(i18n.t("settings.background")),
                toTray, toastBox, autostart, autostartHint);
        background.getStyleClass().add("card");

        Button exportCfg = new Button(i18n.t("backup.export"));
        exportCfg.setOnAction(e -> exportBackup());
        Button importCfg = new Button(i18n.t("backup.import"));
        importCfg.setOnAction(e -> importBackup());
        Label backupHint = Ui.muted(i18n.t("backup.hint"));
        backupHint.setWrapText(true);
        VBox backup = new VBox(10, Ui.section(i18n.t("backup.title")), backupHint,
                new javafx.scene.layout.HBox(8, exportCfg, importCfg));
        backup.getStyleClass().add("card");

        Label path = new Label(ctx.paths.root().toString());
        path.getStyleClass().add("mono");
        path.setWrapText(true);
        Button open = new Button(i18n.t("settings.openFolder"));
        open.setOnAction(e -> Ui.background("open-data-dir", () -> {
            try {
                ctx.platform.openPath(ctx.paths.root());
            } catch (IOException | RuntimeException ex) {
                Platform.runLater(() -> main.setStatus(i18n.t("result.path.failed", ctx.paths.root().toString()),
                        "status-error"));
            }
        }));
        VBox data = new VBox(10, Ui.section(i18n.t("settings.data")), path,
                Ui.muted(i18n.t("settings.dataHint")), open);
        data.getStyleClass().add("card");

        VBox about = new VBox(8, Ui.section(i18n.t("settings.about")),
                new Label("APSO Macro " + AppContext.VERSION + " · APSO Studio"),
                Ui.muted(i18n.t("settings.aboutText")));
        about.getStyleClass().add("card");

        VBox content = new VBox(16, appearance, background, backup, data, about);
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("props-scroll");
        VBox.setVgrow(scroll, javafx.scene.layout.Priority.ALWAYS);
        root.getChildren().setAll(Ui.title(i18n.t("nav.SETTINGS")), scroll);
    }

    private void exportBackup() {
        javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
        fc.setTitle(i18n.t("backup.export"));
        fc.setInitialFileName("apso-macro-config-" + java.time.LocalDate.now() + ".zip");
        fc.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("ZIP", "*.zip"));
        java.io.File f = fc.showSaveDialog(main.scene().getWindow());
        if (f == null) {
            return;
        }
        try {
            com.apso.macro.persistence.ConfigBackup.write(f.toPath(), ctx.profiles.profiles(), ctx.mapping(),
                    ctx.profiles.active().id(), AppContext.VERSION);
            main.setStatus(i18n.t("backup.exported", f.getName()), "status-ok");
        } catch (IOException | RuntimeException ex) {
            main.setStatus(i18n.t("backup.failed", String.valueOf(ex.getMessage())), "status-error");
        }
    }

    private void importBackup() {
        javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
        fc.setTitle(i18n.t("backup.import"));
        fc.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("ZIP", "*.zip"));
        java.io.File f = fc.showOpenDialog(main.scene().getWindow());
        if (f == null) {
            return;
        }
        com.apso.macro.persistence.ConfigBackup.Contents c;
        try {
            c = com.apso.macro.persistence.ConfigBackup.read(f.toPath());
        } catch (com.apso.macro.profile.ProfileFormatException ex) {
            Ui.error(main.scene(), i18n.t("backup.import"), i18n.t(ex.messageKey()));
            return;
        } catch (IOException | RuntimeException ex) {
            Ui.error(main.scene(), i18n.t("backup.import"), i18n.t("backup.invalid"));
            return;
        }
        // Revisão: mostra tudo o que vai entrar antes de gravar.
        StringBuilder text = new StringBuilder();
        for (com.apso.macro.profile.Profile p : c.profiles()) {
            boolean replaces = ctx.profiles.find(p.id()).isPresent();
            text.append("• ").append(p.name()).append(replaces ? " " + i18n.t("backup.replaces") : "").append('\n');
            for (com.apso.macro.device.ControlId control : com.apso.macro.device.ControlId.values()) {
                com.apso.macro.action.Binding b = p.binding(control);
                if (b.type() != com.apso.macro.action.ActionType.NONE) {
                    text.append("     ").append(i18n.t("control." + control.name())).append(": ")
                            .append(Ui.summary(i18n, b, ctx.profiles)).append('\n');
                }
            }
        }
        if (c.mapping() != null) {
            text.append('\n').append(i18n.t("backup.mappingIncluded")).append('\n');
        }
        if (!c.problems().isEmpty()) {
            text.append('\n').append(i18n.t("backup.skipped", String.valueOf(c.problems().size()))).append('\n');
        }
        text.append('\n').append(i18n.t("backup.review"));
        if (!Ui.confirm(main.scene(), i18n, i18n.t("backup.confirmTitle"), text.toString(), i18n.t("backup.apply"))) {
            return;
        }
        int saved = 0;
        try {
            for (com.apso.macro.profile.Profile p : c.profiles()) {
                ctx.profiles.save(p);
                saved++;
            }
            if (c.mapping() != null) {
                ctx.useMapping(c.mapping());
            }
            if (c.activeProfileId() != null) {
                ctx.profiles.activate(c.activeProfileId());
            }
            main.refreshDevices();
            main.setStatus(i18n.t("backup.imported", String.valueOf(saved)), "status-ok");
        } catch (IOException | RuntimeException | com.apso.macro.profile.ProfileFormatException ex) {
            main.setStatus(i18n.t("backup.failed", String.valueOf(ex.getMessage())), "status-error");
        }
    }

    private StringConverter<String> converter(String prefix) {
        return new StringConverter<>() {
            @Override
            public String toString(String v) {
                return v == null ? "" : i18n.t(prefix + v);
            }

            @Override
            public String fromString(String s) {
                return s;
            }
        };
    }
}

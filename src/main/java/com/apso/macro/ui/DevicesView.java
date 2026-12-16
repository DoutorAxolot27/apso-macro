package com.apso.macro.ui;

import com.apso.macro.app.AppContext;
import com.apso.macro.device.ControlId;
import com.apso.macro.device.DeviceCapabilities;
import com.apso.macro.device.DeviceDescriptor;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.util.stream.Collectors;

/** Lista de dispositivos e capacidades confirmadas. */
public final class DevicesView {

    private final MainView main;
    private final AppContext ctx;
    private final I18n i18n;
    private final VBox root = new VBox(16);

    DevicesView(MainView main) {
        this.main = main;
        this.ctx = main.ctx();
        this.i18n = main.i18n();
        root.getStyleClass().add("view");
        refresh();
    }

    public Node root() {
        return root;
    }

    void refresh() {
        root.getChildren().setAll(Ui.title(i18n.t("nav.DEVICES")));
        for (DeviceDescriptor d : ctx.virtualPad.devices()) {
            root.getChildren().add(deviceCard(d, ctx.virtualPad.isConnected(d.id())));
        }
        root.getChildren().add(physicalCard());
    }

    private Node deviceCard(DeviceDescriptor d, boolean connected) {
        Circle dot = new Circle(5);
        dot.getStyleClass().setAll("connection-dot", connected ? "dot-on" : "dot-off");
        Label name = Ui.section(d.name());
        Label state = Ui.muted(connected ? i18n.t("devices.connected") : i18n.t("devices.disconnected"));
        HBox head = new HBox(10, dot, name, state);
        head.setAlignment(Pos.CENTER_LEFT);

        DeviceCapabilities c = d.capabilities();
        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(6);
        int r = 0;
        g.addRow(r++, Ui.muted(i18n.t("devices.kind")), new Label(i18n.t("devices.kind." + d.kind().name())));
        String usb = d.usbIdText();
        g.addRow(r++, Ui.muted("VID / PID"), new Label(usb == null ? i18n.t("devices.unknown") : usb));
        g.addRow(r++, Ui.muted(i18n.t("devices.controls")), new Label(c.controls().stream()
                .sorted().map(ControlId::name).collect(Collectors.joining(", "))));
        g.addRow(r++, Ui.muted(i18n.t("devices.readsInput")), yesNo(c.readsInput()));
        g.addRow(r++, Ui.muted(i18n.t("devices.writesMapping")), yesNo(c.writesMapping()));
        g.addRow(r++, Ui.muted(i18n.t("devices.rgb")), yesNo(c.rgb()));
        g.addRow(r, Ui.muted(i18n.t("devices.internalProfiles")), yesNo(c.internalProfiles()));

        VBox card = new VBox(12, head, g, Ui.muted(i18n.t("devices.virtualHint")));
        card.getStyleClass().add("card");
        return card;
    }

    private Node physicalCard() {
        var found = ctx.macroPadInterfaces();
        Circle dot = new Circle(5);
        dot.getStyleClass().setAll("connection-dot", found.isEmpty() ? "dot-off" : "dot-on");
        String state = found.isEmpty()
                ? i18n.t("devices.physicalState")
                : i18n.t("devices.physicalDetected", found.get(0).path().usbId(), found.size());
        HBox head = new HBox(10, dot, Ui.section(i18n.t("devices.physicalName")), Ui.muted(state));
        head.setAlignment(Pos.CENTER_LEFT);
        int active = ctx.realPad.activeControls();
        Label mapped = new Label(active > 0
                ? i18n.t("devices.realMapped", active)
                : i18n.t("devices.realNotMapped"));
        mapped.setWrapText(true);
        mapped.getStyleClass().add(active > 0 ? "text-ok" : "muted");
        VBox card = new VBox(10, head, mapped, Ui.muted(i18n.t("devices.realText")));
        var natives = ctx.mapping() == null ? java.util.List.<com.apso.macro.device.ControlId>of()
                : ctx.mapping().nativeControls();
        if (!natives.isEmpty()) {
            card.getChildren().add(Ui.muted(i18n.t("devices.realNative", natives.stream()
                    .map(main::controlName).collect(java.util.stream.Collectors.joining(", ")))));
        }
        if (!found.isEmpty() && com.apso.macro.platform.OsInfo.isWindows()) {
            card.getChildren().add(programSection());
        }
        card.getStyleClass().add("card");
        return card;
    }

    /** Gravar no MacroPad as teclas que o APSO Macro usa, sem o MINI KeyBoard. */
    private Node programSection() {
        javafx.scene.control.ComboBox<com.apso.macro.device.hid.MiniKeyboardProtocol.Preset> preset =
                new javafx.scene.control.ComboBox<>();
        preset.getItems().setAll(com.apso.macro.device.hid.MiniKeyboardProtocol.Preset.values());
        preset.setValue(com.apso.macro.device.hid.MiniKeyboardProtocol.Preset.F13_F21);
        preset.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(com.apso.macro.device.hid.MiniKeyboardProtocol.Preset v) {
                return v == null ? "" : i18n.t("program.preset." + v.name());
            }

            @Override
            public com.apso.macro.device.hid.MiniKeyboardProtocol.Preset fromString(String s) {
                return null;
            }
        });
        javafx.scene.control.Button testK6 = new javafx.scene.control.Button(i18n.t("program.testK6"));
        javafx.scene.control.Button all = new javafx.scene.control.Button(i18n.t("program.all"));
        all.getStyleClass().add("accent");
        testK6.setOnAction(e -> program(preset.getValue(), true, testK6, all));
        all.setOnAction(e -> program(preset.getValue(), false, testK6, all));
        Label hint = Ui.muted(i18n.t("program.hint"));
        hint.setWrapText(true);
        hint.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox buttons = new HBox(8, preset, testK6, all);
        buttons.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(8, Ui.section(i18n.t("program.title")), hint, buttons, customSection());
        box.setPadding(new javafx.geometry.Insets(8, 0, 0, 0));
        return box;
    }

    /** Atalhos próprios: o MacroPad passa a mandar o atalho direto, sem passar pelo APSO. */
    private Node customSection() {
        java.util.List<com.apso.macro.device.ControlId> order = java.util.List.of(
                com.apso.macro.device.ControlId.K1, com.apso.macro.device.ControlId.K2, com.apso.macro.device.ControlId.K3,
                com.apso.macro.device.ControlId.K4, com.apso.macro.device.ControlId.K5, com.apso.macro.device.ControlId.K6,
                com.apso.macro.device.ControlId.KNOB_CCW, com.apso.macro.device.ControlId.KNOB_PRESS,
                com.apso.macro.device.ControlId.KNOB_CW);
        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        java.util.Map<com.apso.macro.device.ControlId, javafx.scene.control.TextField> fields = new java.util.LinkedHashMap<>();
        int row = 0;
        for (var c : order) {
            javafx.scene.control.TextField f = new javafx.scene.control.TextField();
            f.setEditable(false);
            f.setPromptText(i18n.t("custom.prompt"));
            f.getStyleClass().add("mono");
            f.setPrefWidth(260);
            f.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
                e.consume();
                String captured = ShortcutCapture.fromEvent(e);
                if (captured != null) {
                    f.setText(captured);
                }
            });
            javafx.scene.control.Button clear = new javafx.scene.control.Button(i18n.t("editor.keysClear"));
            clear.setOnAction(e -> f.clear());
            grid.addRow(row++, new Label(main.controlName(c)), f, clear);
            fields.put(c, f);
        }
        javafx.scene.control.Button write = new javafx.scene.control.Button(i18n.t("custom.write"));
        write.getStyleClass().add("accent");
        write.setOnAction(e -> {
            var combos = new java.util.LinkedHashMap<com.apso.macro.device.ControlId, com.apso.macro.device.hid.MiniKeyboardProtocol.KeyCombo>();
            for (var en : fields.entrySet()) {
                String t = en.getValue().getText();
                if (t == null || t.isBlank()) continue;
                var combo = com.apso.macro.platform.Shortcut.parse(t)
                        .flatMap(com.apso.macro.device.hid.MiniKeyboardProtocol::fromShortcut);
                if (combo.isEmpty()) {
                    main.setStatus(i18n.t("custom.invalid", main.controlName(en.getKey())), "status-error");
                    return;
                }
                combos.put(en.getKey(), combo.get());
            }
            if (combos.isEmpty()) {
                main.setStatus(i18n.t("custom.empty"), "status-error");
                return;
            }
            program(combos, write);
        });
        Label hint = Ui.muted(i18n.t("custom.hint"));
        hint.setWrapText(true);
        hint.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        VBox box = new VBox(8, Ui.section(i18n.t("custom.title")), hint, grid, write);
        box.setPadding(new javafx.geometry.Insets(12, 0, 0, 0));
        return box;
    }

    private void program(com.apso.macro.device.hid.MiniKeyboardProtocol.Preset preset, boolean onlyK6,
                         javafx.scene.control.Button... disable) {
        var combos = new java.util.LinkedHashMap<>(preset.combos());
        if (onlyK6) {
            combos.keySet().retainAll(java.util.Set.of(com.apso.macro.device.ControlId.K6));
        }
        program(combos, disable);
    }

    private void program(java.util.Map<com.apso.macro.device.ControlId, com.apso.macro.device.hid.MiniKeyboardProtocol.KeyCombo> combos,
                         javafx.scene.control.Button... disable) {
        StringBuilder text = new StringBuilder();
        combos.forEach((c, k) -> text.append("• ").append(main.controlName(c)).append(" → ").append(k.label()).append('\n'));
        text.append('\n').append(i18n.t("program.confirmText"));
        if (!Ui.confirm(main.scene(), i18n, i18n.t("program.confirmTitle"), text.toString(), i18n.t("program.write"))) {
            return;
        }
        var reports = com.apso.macro.device.hid.MiniKeyboardProtocol.program(combos);
        for (var b : disable) {
            b.setDisable(true);
        }
        main.setStatus(i18n.t("program.sending"), "status-ok");
        Ui.background("program-macropad", () -> {
            String msg;
            String cls;
            try {
                com.apso.macro.device.windows.MacroPadWriter.send(reports);
                msg = i18n.t("program.done");
                cls = "status-ok";
            } catch (java.io.IOException | RuntimeException | Error ex) {
                msg = i18n.t("program.failed", String.valueOf(ex.getMessage()));
                cls = "status-error";
            }
            String m = msg;
            String c = cls;
            javafx.application.Platform.runLater(() -> {
                for (var b : disable) {
                    b.setDisable(false);
                }
                main.setStatus(m, c);
                if ("status-ok".equals(c)) {
                    Ui.info(main.scene(), i18n.t("program.title"), i18n.t("program.next"));
                }
            });
        });
    }

    private Label yesNo(boolean v) {
        Label l = new Label(v ? i18n.t("common.yes") : i18n.t("common.no"));
        l.getStyleClass().add(v ? "text-ok" : "muted");
        return l;
    }
}

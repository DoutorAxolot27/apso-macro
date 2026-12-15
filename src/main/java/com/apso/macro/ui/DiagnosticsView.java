package com.apso.macro.ui;

import com.apso.macro.app.AppContext;
import com.apso.macro.device.ControlId;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import com.apso.macro.device.hid.GuidedTest;
import com.apso.macro.device.hid.HidNames;
import com.apso.macro.device.windows.RawInputMonitor;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Diagnóstico: simulador do MacroPad (A3) e registro de eventos. Os botões passam pelo mesmo
 * caminho de um dispositivo real (fonte → roteador → fila de ações).
 */
public final class DiagnosticsView {

    private final MainView main;
    private final AppContext ctx;
    private final I18n i18n;
    private final VBox root = new VBox(16);
    private final Map<ControlId, Button> simButtons = new EnumMap<>(ControlId.class);
    private final GuidedTest guided = new GuidedTest();
    private final PauseTransition guidedQuiet = new PauseTransition(Duration.millis(1300));
    private Runnable guidedUpdate = () -> { };

    DiagnosticsView(MainView main) {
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

        GridPane keys = new GridPane();
        keys.setHgap(8);
        keys.setVgap(8);
        ControlId[] k = {ControlId.K1, ControlId.K2, ControlId.K3, ControlId.K4, ControlId.K5, ControlId.K6};
        for (int i = 0; i < k.length; i++) {
            keys.add(simButton(k[i], k[i].name()), i % 3, i / 3);
        }
        HBox knob = new HBox(8,
                simButton(ControlId.KNOB_CCW, i18n.t("diag.ccw")),
                simButton(ControlId.KNOB_PRESS, i18n.t("diag.knobClick")),
                simButton(ControlId.KNOB_CW, i18n.t("diag.cw")));
        knob.setAlignment(Pos.CENTER_LEFT);

        CheckBox connected = new CheckBox(i18n.t("diag.connected"));
        connected.setSelected(ctx.virtualPad.isConnected());
        connected.selectedProperty().addListener((o, a, b) -> ctx.virtualPad.setConnected(b));

        CheckBox paused = new CheckBox(i18n.t("diag.pause"));
        paused.setSelected(ctx.router.isPaused());
        paused.selectedProperty().addListener((o, a, b) -> {
            ctx.router.setPaused(b);
            main.refreshHeader();
        });

        VBox sim = new VBox(10,
                Ui.section(i18n.t("diag.simulator")),
                Ui.muted(i18n.t("diag.simulatorHint")),
                keys, knob, connected, paused);
        sim.getStyleClass().add("card");

        VBox hw = buildHardwareCard();
        VBox guide = buildGuidedCard();

        VBox leftContent = new VBox(16, guide, hw, sim);
        leftContent.setPadding(new javafx.geometry.Insets(0, 6, 0, 0));
        javafx.scene.control.ScrollPane left = new javafx.scene.control.ScrollPane(leftContent);
        left.setFitToWidth(true);
        left.setPrefWidth(470);
        left.setMinWidth(440);
        left.getStyleClass().add("props-scroll");

        ListView<String> log = new ListView<>(main.eventLog());
        log.getStyleClass().add("event-log");
        log.setPlaceholder(Ui.muted(i18n.t("diag.logEmpty")));
        VBox.setVgrow(log, Priority.ALWAYS);
        Button clear = new Button(i18n.t("diag.clear"));
        clear.setOnAction(e -> main.eventLog().clear());
        HBox logHeader = new HBox(10, Ui.section(i18n.t("diag.log")), Ui.spacer(), clear);
        logHeader.setAlignment(Pos.CENTER_LEFT);
        VBox right = new VBox(10, logHeader, Ui.muted(i18n.t("diag.logHint")), log);
        right.getStyleClass().add("card");
        HBox.setHgrow(right, Priority.ALWAYS);

        HBox body = new HBox(16, left, right);
        VBox.setVgrow(body, Priority.ALWAYS);
        root.getChildren().setAll(Ui.title(i18n.t("nav.DIAGNOSTICS")), body);
    }

    /** Leitura do MacroPad real: somente leitura, ligada só quando o usuário pede. */
    private VBox buildHardwareCard() {
        Label status = new Label();
        status.setWrapText(true);
        Label interfaces = new Label();
        interfaces.getStyleClass().add("mono");
        interfaces.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Button toggle = new Button();
        toggle.getStyleClass().add("accent");
        Button copy = new Button(i18n.t("diag.hw.copy"));
        Button refresh = new Button(i18n.t("diag.hw.refresh"));

        Runnable update = () -> {
            List<RawInputMonitor.InterfaceInfo> list = ctx.macroPadInterfaces();
            if (ctx.rawMonitor == null) {
                status.setText(i18n.t("diag.hw.unsupported"));
                toggle.setDisable(true);
            } else if (list.isEmpty()) {
                status.setText(i18n.t("diag.hw.notFound"));
            } else if (ctx.rawMonitor.isRunning()) {
                status.setText(i18n.t("diag.hw.reading", list.get(0).path().usbId()));
            } else {
                status.setText(i18n.t("diag.hw.found", list.get(0).path().usbId(), list.size()));
            }
            status.getStyleClass().setAll("label", ctx.rawMonitor != null && ctx.rawMonitor.isRunning()
                    ? "text-ok" : "muted");
            interfaces.setText(list.stream()
                    .map(i -> String.format(Locale.ROOT, "%-12s 0x%04X/0x%04X  %s", i.path().interfaceLabel(),
                            i.usagePage(), i.usage(), HidNames.usage(i.usagePage(), i.usage())))
                    .collect(Collectors.joining("\n")));
            boolean running = ctx.rawMonitor != null && ctx.rawMonitor.isRunning();
            toggle.setText(running ? i18n.t("diag.hw.stop") : i18n.t("diag.hw.start"));
            toggle.getStyleClass().remove("accent");
            if (!running) {
                toggle.getStyleClass().add("accent");
            }
        };

        toggle.setOnAction(e -> {
            if (ctx.rawMonitor == null) {
                return;
            }
            if (ctx.rawMonitor.isRunning()) {
                ctx.rawMonitor.stop();
            } else {
                try {
                    ctx.rawMonitor.start();
                } catch (IOException ex) {
                    main.setStatus(i18n.t("diag.hw.failed", ex.getMessage()), "status-error");
                }
            }
            update.run();
        });
        refresh.setOnAction(e -> update.run());
        copy.setOnAction(e -> {
            StringBuilder sb = new StringBuilder("APSO Macro " + AppContext.VERSION + " - diagnóstico USB\n");
            sb.append(interfaces.getText()).append("\n\n");
            main.hardwareLog().forEach(l -> sb.append(l).append('\n'));
            ClipboardContent c = new ClipboardContent();
            c.putString(sb.toString());
            Clipboard.getSystemClipboard().setContent(c);
            main.setStatus(i18n.t("diag.hw.copied", main.hardwareLog().size()), "status-ok");
        });
        update.run();

        HBox buttons = new HBox(8, toggle, copy, refresh);
        VBox card = new VBox(10,
                Ui.section(i18n.t("diag.hardware")),
                status, interfaces, buttons,
                Ui.muted(i18n.t("diag.hw.hint")));
        card.getStyleClass().add("card");
        return card;
    }

    /** B2: pede um controle por vez e anota o que o MacroPad mandou. */
    private VBox buildGuidedCard() {
        Label prompt = new Label();
        prompt.getStyleClass().add("guide-prompt");
        prompt.setWrapText(true);
        Label progress = new Label();
        progress.getStyleClass().add("muted");
        Label table = new Label();
        table.getStyleClass().add("mono");
        table.setWrapText(true);
        table.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Button start = new Button();
        start.getStyleClass().add("accent");
        Button skip = new Button(i18n.t("diag.guide.nothing"));
        Button back = new Button(i18n.t("diag.guide.back"));
        Button copy = new Button(i18n.t("diag.guide.copy"));
        Button use = new Button(i18n.t("diag.guide.use"));
        use.getStyleClass().add("accent");
        Label mappingState = new Label();
        mappingState.setWrapText(true);

        guidedUpdate = () -> {
            ControlId c = guided.current();
            if (c != null) {
                prompt.setText(promptFor(c));
                List<String> now = guided.signals(c);
                progress.setText(i18n.t("diag.guide.progress", guided.position(), GuidedTest.STEPS.size())
                        + (now.isEmpty() ? "  ·  " + i18n.t("diag.guide.waiting") : "  ·  " + String.join(" + ", now)));
            } else if (guided.isDone()) {
                prompt.setText(i18n.t("diag.guide.done"));
                progress.setText("");
            } else {
                prompt.setText(i18n.t("diag.guide.intro"));
                progress.setText("");
            }
            prompt.getStyleClass().setAll("label", c != null || guided.isDone() ? "guide-prompt" : "muted");
            progress.setVisible(c != null);
            progress.setManaged(c != null);
            StringBuilder sb = new StringBuilder();
            for (ControlId k : GuidedTest.STEPS) {
                if (!guided.tested(k)) {
                    continue;
                }
                List<String> sig = guided.signals(k);
                sb.append(String.format(Locale.ROOT, "%-20s %s%n", main.controlName(k),
                        sig.isEmpty() ? i18n.t("diag.guide.none") : String.join(" + ", sig)));
            }
            table.setText(sb.toString().stripTrailing());
            table.setVisible(sb.length() > 0);
            table.setManaged(sb.length() > 0);
            start.setText(guided.isRunning() || guided.isDone() ? i18n.t("diag.guide.restart") : i18n.t("diag.guide.start"));
            skip.setDisable(!guided.isRunning());
            back.setDisable(guided.position() <= 1);
            copy.setDisable(sb.length() == 0);
            use.setDisable(!guided.isDone());
            use.setVisible(guided.isDone());
            use.setManaged(guided.isDone());
            mappingState.setText(mappingText());
            mappingState.getStyleClass().setAll("label", ctx.realPad.activeControls() > 0 ? "text-ok" : "muted");
        };

        guidedQuiet.setOnFinished(e -> {
            guided.next();
            guidedUpdate.run();
        });
        start.setOnAction(e -> {
            if (ctx.rawMonitor == null) {
                main.setStatus(i18n.t("diag.hw.unsupported"), "status-error");
                return;
            }
            if (!ctx.rawMonitor.isRunning()) {
                try {
                    ctx.rawMonitor.start();
                } catch (IOException ex) {
                    main.setStatus(i18n.t("diag.hw.failed", ex.getMessage()), "status-error");
                    return;
                }
            }
            guidedQuiet.stop();
            guided.start();
            guidedUpdate.run();
        });
        skip.setOnAction(e -> {
            guidedQuiet.stop();
            guided.next();
            guidedUpdate.run();
        });
        back.setOnAction(e -> {
            guidedQuiet.stop();
            guided.back();
            guidedUpdate.run();
        });
        copy.setOnAction(e -> {
            Map<ControlId, String> names = new EnumMap<>(ControlId.class);
            GuidedTest.STEPS.forEach(k -> names.put(k, main.controlName(k)));
            ClipboardContent cc = new ClipboardContent();
            cc.putString(guided.markdown(names, i18n.t("diag.guide.none")));
            Clipboard.getSystemClipboard().setContent(cc);
            main.setStatus(i18n.t("diag.guide.copied"), "status-ok");
        });
        use.setOnAction(e -> {
            var m = com.apso.macro.device.hid.LearnedMapping.fromGuided(guided, java.time.LocalDateTime.now()
                    .withNano(0).toString());
            var dups = m.duplicates();
            if (!dups.isEmpty()) {
                String list = dups.stream()
                        .map(g -> g.stream().map(main::controlName).collect(Collectors.joining(", ")))
                        .collect(Collectors.joining("; "));
                if (!Ui.confirm(main.scene(), i18n, i18n.t("diag.guide.dupTitle"), i18n.t("diag.guide.dupText", list),
                        i18n.t("diag.guide.use"))) {
                    return;
                }
            }
            try {
                ctx.useMapping(m);
                main.setStatus(i18n.t("diag.guide.saved", ctx.realPad.activeControls()), "status-ok");
                main.refreshDevices();
            } catch (IOException ex) {
                main.setStatus(i18n.t("diag.guide.saveFailed", ex.getMessage()), "status-error");
            }
            guidedUpdate.run();
        });
        guidedUpdate.run();

        VBox card = new VBox(10,
                Ui.section(i18n.t("diag.guide.title")),
                mappingState,
                prompt, progress,
                buttonRow(start, skip, back, copy),
                use,
                table,
                Ui.muted(i18n.t("diag.guide.hint")));
        card.getStyleClass().add("card");
        return card;
    }

    private static javafx.scene.layout.FlowPane buttonRow(Button... buttons) {
        javafx.scene.layout.FlowPane row = new javafx.scene.layout.FlowPane(8, 8, buttons);
        for (Button b : buttons) {
            b.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        }
        return row;
    }

    private String mappingText() {
        var m = ctx.mapping();
        if (m == null || ctx.realPad.activeControls() == 0) {
            return i18n.t("diag.guide.noMapping");
        }
        return i18n.t("diag.guide.mapping", ctx.realPad.activeControls());
    }

    private String promptFor(ControlId c) {
        return switch (c) {
            case KNOB_CW -> i18n.t("diag.guide.cw");
            case KNOB_CCW -> i18n.t("diag.guide.ccw");
            case KNOB_PRESS -> i18n.t("diag.guide.press");
            default -> i18n.t("diag.guide.key", c.name());
        };
    }

    /** Recebe cada evento do MacroPad (já filtrado) na thread da interface. */
    void onRaw(RawInputMonitor.RawEvent e) {
        if (!guided.isRunning()) {
            return;
        }
        if (guided.record(com.apso.macro.device.windows.RawSignals.pressed(e)) || guided.signals(guided.current()).size() > 0) {
            // Avança sozinho depois de um tempo sem sinais novos deste controle.
            guidedQuiet.playFromStart();
        }
        guidedUpdate.run();
    }

    private Button simButton(ControlId control, String text) {
        Button b = new Button(text);
        b.getStyleClass().add("sim-button");
        b.setOnAction(e -> ctx.virtualPad.tap(control));
        b.setMinWidth(64);
        simButtons.put(control, b);
        return b;
    }

    /** Destaca rapidamente o botão do controle que executou uma ação. */
    void flash(ControlId control) {
        Button b = control == null ? null : simButtons.get(control);
        if (b == null) {
            return;
        }
        b.getStyleClass().add("sim-flash");
        PauseTransition p = new PauseTransition(Duration.millis(250));
        p.setOnFinished(e -> b.getStyleClass().remove("sim-flash"));
        p.play();
    }
}

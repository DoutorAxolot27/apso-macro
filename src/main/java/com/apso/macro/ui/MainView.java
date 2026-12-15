package com.apso.macro.ui;

import com.apso.macro.action.ActionDispatcher;
import com.apso.macro.action.ActionResult;
import com.apso.macro.app.AppContext;
import com.apso.macro.device.ControlId;
import com.apso.macro.device.DeviceDescriptor;
import com.apso.macro.device.DeviceProvider;
import com.apso.macro.device.hid.HidNames;
import com.apso.macro.device.windows.RawInputMonitor;
import com.apso.macro.input.InputRouter;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileManager;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Map;

/**
 * Janela principal: cabeçalho (conexão e perfil ativo), barra lateral, tela central e barra de status.
 * Ao trocar o idioma a interface é reconstruída; o rascunho do editor é mantido.
 */
public final class MainView {

    public enum ViewId { DEVICES, PROFILES, ACTIONS, SETTINGS, DIAGNOSTICS }

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int LOG_LIMIT = 300;

    private final AppContext ctx;
    private final StackPane root = new StackPane();
    private final ObservableList<String> eventLog = FXCollections.observableArrayList();
    /** Só eventos do MacroPad real, em ordem de chegada, para "Copiar resultados". */
    private final ObservableList<String> hardwareLog = FXCollections.observableArrayList();
    private Scene scene;

    private I18n i18n;
    private final Map<ViewId, ToggleButton> navButtons = new EnumMap<>(ViewId.class);
    private BorderPane layout;
    private ViewId current = ViewId.ACTIONS;

    private ActionsView actionsView;
    private ProfilesView profilesView;
    private DevicesView devicesView;
    private SettingsView settingsView;
    private DiagnosticsView diagnosticsView;

    private ComboBox<Profile> activeBox;
    private boolean updatingActiveBox;
    private Circle connectionDot;
    private Label connectionLabel;
    private Label pausedBadge;
    private Label statusLabel;
    private String lastStatusText = "";
    private String lastStatusClass = "status-info";

    public MainView(AppContext ctx) {
        this.ctx = ctx;
        try {
            current = ViewId.valueOf(ctx.settings.lastView);
        } catch (IllegalArgumentException e) {
            current = ViewId.ACTIONS;
        }
        build(null);
        registerListeners();
    }

    public StackPane root() {
        return root;
    }

    public I18n i18n() {
        return i18n;
    }

    public AppContext ctx() {
        return ctx;
    }

    public Scene scene() {
        return scene;
    }

    public ObservableList<String> eventLog() {
        return eventLog;
    }

    public ObservableList<String> hardwareLog() {
        return hardwareLog;
    }

    public ViewId currentView() {
        return current;
    }

    /** Chamar depois de criar a Scene. */
    public void attach(Scene scene) {
        this.scene = scene;
        applyTheme();
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN),
                () -> actionsView.save());
    }

    /** Texto "APSO MACRO" em pixel, apagado, no canto de baixo da área de conteúdo. */
    private Node watermark() {
        PixelWatermark w = new PixelWatermark(6, !"light".equals(ctx.settings.theme));
        w.setOpacity(0.07);
        StackPane.setAlignment(w, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(w, new javafx.geometry.Insets(0, 34, 40, 0));
        return w;
    }

    public void applyTheme() {
        if (scene == null) {
            return;
        }
        String theme = "light".equals(ctx.settings.theme) ? "light.css" : "dark.css";
        scene.getStylesheets().setAll(
                getClass().getResource("/styles/" + theme).toExternalForm(),
                getClass().getResource("/styles/base.css").toExternalForm());
    }

    /** Reconstrói tudo (troca de idioma). */
    public void rebuild() {
        ActionsView.EditorState state = actionsView == null ? null : actionsView.state();
        build(state);
    }

    private void build(ActionsView.EditorState editorState) {
        i18n = new I18n(ctx.settings.language);
        navButtons.clear();

        actionsView = new ActionsView(this, editorState);
        profilesView = new ProfilesView(this);
        devicesView = new DevicesView(this);
        settingsView = new SettingsView(this);
        diagnosticsView = new DiagnosticsView(this);

        layout = new BorderPane();
        layout.getStyleClass().add("app-root");
        layout.setTop(buildHeader());
        layout.setLeft(buildSidebar());
        layout.setBottom(buildStatusBar());
        root.getChildren().setAll(layout, watermark());
        show(current);
        refreshHeader();
    }

    private Node buildHeader() {
        Label brand = new Label("APSO");
        brand.getStyleClass().add("brand");
        Label product = new Label("Macro");
        product.getStyleClass().add("brand-product");
        HBox brandBox = new HBox(6, brand, product);
        brandBox.setAlignment(Pos.BASELINE_LEFT);

        connectionDot = new Circle(5);
        connectionDot.getStyleClass().add("connection-dot");
        connectionLabel = new Label();
        connectionLabel.getStyleClass().add("muted");
        HBox conn = new HBox(8, connectionDot, connectionLabel);
        conn.setAlignment(Pos.CENTER_LEFT);

        pausedBadge = new Label(i18n.t("header.paused"));
        pausedBadge.getStyleClass().add("badge-warn");

        Label activeLabel = new Label(i18n.t("header.activeProfile"));
        activeLabel.getStyleClass().add("muted");
        activeBox = new ComboBox<>();
        activeBox.setPrefWidth(220);
        activeBox.setFocusTraversable(true);
        activeBox.valueProperty().addListener((obs, old, val) -> {
            if (updatingActiveBox || val == null) {
                return;
            }
            Profile active = ctx.profiles.active();
            if (active == null || !active.id().equals(val.id())) {
                ctx.profiles.activate(val.id());
            }
        });

        HBox header = new HBox(18, brandBox, Ui.spacer(), pausedBadge, conn, activeLabel, activeBox);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header");
        return header;
    }

    private Node buildSidebar() {
        VBox side = new VBox(4);
        side.getStyleClass().add("sidebar");
        ToggleGroup group = new ToggleGroup();
        for (ViewId id : ViewId.values()) {
            ToggleButton b = new ToggleButton(i18n.t("nav." + id.name()));
            b.getStyleClass().add("nav-button");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setToggleGroup(group);
            b.setOnAction(e -> show(id));
            navButtons.put(id, b);
            side.getChildren().add(b);
        }
        group.selectedToggleProperty().addListener((obs, old, val) -> {
            if (val == null && old != null) {
                old.setSelected(true);
            }
        });
        Region grow = new Region();
        VBox.setVgrow(grow, Priority.ALWAYS);
        Label version = new Label("v" + AppContext.VERSION);
        version.getStyleClass().add("muted-small");
        side.getChildren().addAll(grow, version);
        return side;
    }

    private Node buildStatusBar() {
        statusLabel = new Label(lastStatusText);
        statusLabel.getStyleClass().setAll("label", "status-text", lastStatusClass);
        Label data = new Label(ctx.paths.root().toString());
        data.getStyleClass().add("muted-small");
        HBox bar = new HBox(12, statusLabel, Ui.spacer(), data);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("status-bar");
        return bar;
    }

    public void show(ViewId id) {
        current = id;
        Node content = switch (id) {
            case DEVICES -> devicesView.root();
            case PROFILES -> profilesView.root();
            case ACTIONS -> actionsView.root();
            case SETTINGS -> settingsView.root();
            case DIAGNOSTICS -> diagnosticsView.root();
        };
        layout.setCenter(content);
        ToggleButton b = navButtons.get(id);
        if (b != null) {
            b.setSelected(true);
        }
        ctx.settings.lastView = id.name();
    }

    public ActionsView actionsView() {
        return actionsView;
    }

    /** Ao fechar: pergunta sobre alterações não salvas. */
    public boolean confirmClose() {
        return actionsView.confirmLeave();
    }

    void setStatus(String text, String styleClass) {
        lastStatusText = text;
        lastStatusClass = styleClass;
        statusLabel.setText(text);
        statusLabel.getStyleClass().setAll("label", "status-text", styleClass);
    }

    void refreshDevices() {
        devicesView.refresh();
        refreshHeader();
    }

    public void refreshHeader() {
        updatingActiveBox = true;
        try {
            activeBox.getItems().setAll(ctx.profiles.profiles());
            Profile active = ctx.profiles.active();
            if (active != null) {
                activeBox.getItems().stream().filter(p -> p.id().equals(active.id())).findFirst()
                        .ifPresent(activeBox::setValue);
            }
        } finally {
            updatingActiveBox = false;
        }
        boolean connected = ctx.virtualPad.isConnected();
        connectionDot.getStyleClass().setAll("connection-dot", connected ? "dot-on" : "dot-off");
        connectionLabel.setText(connected ? i18n.t("header.virtualConnected") : i18n.t("header.noDevice"));
        pausedBadge.setVisible(ctx.router.isPaused());
        pausedBadge.setManaged(ctx.router.isPaused());
    }

    void log(String line) {
        eventLog.add(0, LocalTime.now().format(TIME) + "  " + line);
        if (eventLog.size() > LOG_LIMIT) {
            eventLog.remove(LOG_LIMIT, eventLog.size());
        }
    }

    String controlName(ControlId c) {
        if (c == null) {
            return i18n.t("control.none");
        }
        if (c.isChord()) {
            return c.chordKeys().stream().map(this::controlName).collect(java.util.stream.Collectors.joining(" + "));
        }
        return i18n.t("control." + c.name());
    }

    private void registerListeners() {
        ctx.profiles.addListener(new ProfileManager.Listener() {
            @Override
            public void profilesChanged() {
                Platform.runLater(() -> {
                    refreshHeader();
                    actionsView.onProfilesChanged();
                    profilesView.refresh();
                });
            }

            @Override
            public void activeChanged(Profile active) {
                Platform.runLater(() -> {
                    refreshHeader();
                    actionsView.onActiveChanged();
                    profilesView.refresh();
                    log(i18n.t("log.activeProfile", active.name()));
                });
            }
        });
        ctx.dispatcher.addListener(exec -> Platform.runLater(() -> onExecution(exec)));
        ctx.addRawListener(e -> Platform.runLater(() -> onRawEvent(e)));
        ctx.router.addListener(r -> Platform.runLater(() -> onRouted(r)));
        ctx.virtualPad.addDeviceListener(new DeviceProvider.DeviceListener() {
            @Override
            public void connected(DeviceDescriptor device) {
                Platform.runLater(() -> {
                    refreshHeader();
                    devicesView.refresh();
                    log(i18n.t("log.connected", device.name()));
                });
            }

            @Override
            public void disconnected(DeviceDescriptor device) {
                Platform.runLater(() -> {
                    refreshHeader();
                    devicesView.refresh();
                    log(i18n.t("log.disconnected", device.name()));
                });
            }
        });
    }

    private void onRawEvent(RawInputMonitor.RawEvent e) {
        String line = formatRaw(e);
        if (hardwareLog.size() >= 2000) {
            hardwareLog.remove(0);
        }
        hardwareLog.add(LocalTime.now().format(TIME) + "  " + line);
        log("[USB] " + line);
        if (diagnosticsView != null) {
            diagnosticsView.onRaw(e);
        }
    }

    public static String formatRawPublic(RawInputMonitor.RawEvent e) {
        return formatRaw(e);
    }

    /** Texto técnico (igual nos dois idiomas, para colar e comparar). */
    static String formatRaw(RawInputMonitor.RawEvent e) {
        String where = e.device().interfaceLabel();
        if (e.kind() == RawInputMonitor.RawEvent.Kind.KEYBOARD) {
            return String.format(java.util.Locale.ROOT, "%s  keyboard  %s  %s  scan 0x%02X", where,
                    HidNames.virtualKey(e.virtualKey()), e.pressed() ? "DOWN" : "UP", e.makeCode());
        }
        if (e.kind() == RawInputMonitor.RawEvent.Kind.MOUSE) {
            var b = java.nio.ByteBuffer.wrap(e.hidReport());
            int dx = e.hidReport().length == 8 ? b.getInt() : 0;
            int dy = e.hidReport().length == 8 ? b.getInt() : 0;
            return String.format(java.util.Locale.ROOT, "%s  mouse  %s  data %d  move %d,%d", where,
                    HidNames.mouseButtons(e.virtualKey()), e.makeCode(), dx, dy);
        }
        String guess = HidNames.guessConsumer(e.hidReport());
        return where + "  hid  [" + HidNames.hex(e.hidReport()) + "]" + (guess == null ? "" : "  ~" + guess);
    }

    private void onRouted(InputRouter.Routed r) {
        String control = controlName(r.event().control());
        String outcome = switch (r.outcome()) {
            case DISPATCHED -> i18n.t("log.dispatched", i18n.action(r.binding().type()));
            case NO_ACTION -> i18n.t("log.noAction");
            case REPEAT_IGNORED -> i18n.t("log.repeat");
            case RELEASED -> null;
            case PAUSED -> i18n.t("log.paused");
            case THROTTLED -> i18n.t("log.throttled");
            case QUEUE_FULL -> i18n.t("result.queueFull");
        };
        if (outcome != null) {
            log(control + "  ·  " + outcome);
        }
    }

    private void onExecution(ActionDispatcher.Execution exec) {
        String text = i18n.result(exec.result());
        String who = exec.control() == null ? "" : controlName(exec.control()) + "  ·  ";
        String prefix = "test".equals(exec.source()) ? i18n.t("log.testPrefix") + "  " : "";
        log(prefix + who + text);
        String cls = switch (exec.result().status()) {
            case OK -> "status-ok";
            case SKIPPED -> "status-info";
            case FAILED, UNSUPPORTED -> "status-error";
        };
        setStatus(prefix + who + text, cls);
        if (exec.result().status() == ActionResult.Status.OK) {
            diagnosticsView.flash(exec.control());
        }
    }
}

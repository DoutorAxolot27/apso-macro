package com.apso.macro.ui;

import com.apso.macro.action.ActionExecutor;
import com.apso.macro.action.ActionType;
import com.apso.macro.action.Binding;
import com.apso.macro.action.ValidationIssue;
import com.apso.macro.app.AppContext;
import com.apso.macro.device.ControlId;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileFormatException;
import com.apso.macro.profile.ProfileValidator;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Editor de ações: grade 3×2, knob e painel de propriedades. As mudanças ficam num rascunho do
 * perfil (sinalizado como não salvo) até o usuário salvar. O rascunho sobrevive à troca de tela.
 */
public final class ActionsView {

    /** Rascunho preservado ao reconstruir a interface. */
    public record EditorState(Profile saved, Profile working, ControlId selected) {
    }

    private final MainView main;
    private final AppContext ctx;
    private final I18n i18n;
    private final BorderPane root = new BorderPane();

    private Profile saved;
    private Profile working;
    private ControlId selected;
    private boolean loading;
    private boolean updatingProfileBox;

    private final ComboBox<Profile> profileBox = new ComboBox<>();
    private final Label dirtyLabel = new Label();
    private final Button saveBtn = new Button();
    private final Button discardBtn = new Button();
    private final Button activateBtn = new Button();

    private final Map<ControlId, ToggleButton> tiles = new EnumMap<>(ControlId.class);
    private final ToggleGroup tileGroup = new ToggleGroup();

    private final Label propTitle = new Label();
    private final Label propNote = new Label();
    private final TextField labelField = new TextField();
    private final ComboBox<ActionType> typeBox = new ComboBox<>();
    private final Label availabilityLabel = new Label();
    private final VBox paramsBox = new VBox(8);
    private final TextField pathField = new TextField();
    private final TextArea argsArea = new TextArea();
    private final TextField urlField = new TextField();
    private final TextField keysField = new TextField();
    private VBox keysParams;
    private final ComboBox<Profile> targetBox = new ComboBox<>();
    private final Label issuesLabel = new Label();
    private final Label warningLabel = new Label();
    private final Button testBtn = new Button();

    private final Button browseApp = new Button();
    private final Button browseFile = new Button();
    private final Button browseFolder = new Button();
    private final Button pickApp = new Button();
    private HBox pathRow;
    private VBox pathBox;
    private Label executableLabel;
    private Label pathLabel;
    private Label argsLabel;
    private Label argsHint;
    private Node urlParams;
    private Node targetParams;
    private Label typeDescription;

    // DISPLAY_RESOLUTION
    private final ComboBox<String> displayBox = new ComboBox<>();
    private final Label displayNow = new Label();
    private Node displayParams;
    // TYPE_TEXT
    private final TextArea textArea = new TextArea();
    private Node textParams;
    // SEQUENCE
    private final javafx.collections.ObservableList<Binding> draftSteps = javafx.collections.FXCollections.observableArrayList();
    private final javafx.scene.control.ListView<Binding> stepsList = new javafx.scene.control.ListView<>(draftSteps);
    private final ComboBox<ActionType> stepType = new ComboBox<>();
    private final TextField stepValue = new TextField();
    private final Button stepBrowse = new Button("…");
    private final Button stepFolder = new Button();
    private final Button stepApps = new Button();
    private final javafx.scene.control.Spinner<Double> gapSpinner = new javafx.scene.control.Spinner<>(
            new javafx.scene.control.SpinnerValueFactory.DoubleSpinnerValueFactory(0, 10, 0, 0.5));
    private final Label stepError = new Label();
    private Node stepsParams;

    ActionsView(MainView main, EditorState state) {
        this.main = main;
        this.ctx = main.ctx();
        this.i18n = main.i18n();
        build();
        if (state != null && ctx.profiles.find(state.saved().id()).isPresent()) {
            saved = ctx.profiles.find(state.saved().id()).get();
            working = state.working();
            selected = state.selected();
        } else {
            saved = ctx.profiles.active();
            working = saved.copy();
            selected = ControlId.parse(ctx.settings.lastControl).orElse(ControlId.K1);
        }
        refreshProfileBox();
        refreshAllTiles();
        select(selected);
        updateDirty();
        updateActivateButton();
    }

    public Node root() {
        return root;
    }

    public EditorState state() {
        return new EditorState(saved, working, selected);
    }

    public boolean isDirty() {
        return !working.equals(saved);
    }

    // ------------------------------------------------------------------ construção

    private void build() {
        root.getStyleClass().add("view");

        Label editing = new Label(i18n.t("editor.profile"));
        editing.getStyleClass().add("muted");
        profileBox.setPrefWidth(220);
        profileBox.valueProperty().addListener((o, old, val) -> onProfileBoxChanged(old, val));
        dirtyLabel.setText(i18n.t("editor.unsaved"));
        dirtyLabel.getStyleClass().add("badge-warn");
        discardBtn.setText(i18n.t("editor.discard"));
        discardBtn.setOnAction(e -> discard());
        saveBtn.setText(i18n.t("editor.save"));
        saveBtn.getStyleClass().add("accent");
        saveBtn.setTooltip(new Tooltip("Ctrl+S"));
        saveBtn.setOnAction(e -> save());
        activateBtn.setOnAction(e -> ctx.profiles.activate(saved.id()));

        HBox top = new HBox(10, Ui.title(i18n.t("nav.ACTIONS")), Ui.spacer(), editing, profileBox,
                activateBtn, dirtyLabel, discardBtn, saveBtn);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("view-header");
        root.setTop(top);

        ScrollPane pad = new ScrollPane(buildPad());
        pad.setFitToWidth(true);
        pad.getStyleClass().add("props-scroll");
        ScrollPane props = new ScrollPane(buildProperties());
        props.setFitToWidth(true);
        props.setPrefWidth(400);
        props.setMinWidth(340);
        props.getStyleClass().add("props-scroll");

        HBox body = new HBox(20, pad, props);
        HBox.setHgrow(pad, Priority.ALWAYS);
        body.setPadding(new Insets(4, 0, 0, 0));
        root.setCenter(body);
    }

    private VBox buildPad() {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setAlignment(Pos.CENTER);
        ControlId[] keys = {ControlId.K1, ControlId.K2, ControlId.K3, ControlId.K4, ControlId.K5, ControlId.K6};
        for (int i = 0; i < keys.length; i++) {
            ToggleButton t = makeTile(keys[i], "key-tile");
            grid.add(t, i % 3, i / 3);
        }
        for (int c = 0; c < 3; c++) {
            ColumnConstraints cc = new ColumnConstraints(120, 140, 170);
            grid.getColumnConstraints().add(cc);
        }

        ToggleButton ccw = makeTile(ControlId.KNOB_CCW, "knob-turn");
        ToggleButton press = makeTile(ControlId.KNOB_PRESS, "knob");
        ToggleButton cw = makeTile(ControlId.KNOB_CW, "knob-turn");
        HBox knobRow = new HBox(14, ccw, press, cw);
        knobRow.setAlignment(Pos.CENTER);

        tileGroup.selectedToggleProperty().addListener((o, old, val) -> {
            if (val == null && old != null) {
                old.setSelected(true);
            }
        });

        Label padTitle = Ui.section(i18n.t("editor.padTitle"));
        Label padHint = Ui.muted(i18n.t("editor.padHint"));
        chordRow.setHgap(10);
        chordRow.setVgap(10);
        chordRow.setAlignment(Pos.CENTER);
        chordAdd.setPromptText(i18n.t("editor.chordAdd"));
        chordAdd.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(ControlId c) {
                return c == null ? "" : main.controlName(c);
            }

            @Override
            public ControlId fromString(String s) {
                return null;
            }
        });
        chordAdd.valueProperty().addListener((o, a, b) -> {
            if (b == null || rebuildingChords) {
                return;
            }
            selected = b;
            rebuildChords();
            select(b);
            javafx.application.Platform.runLater(() -> chordAdd.setValue(null));
        });
        Label chordHint = Ui.muted(i18n.t("editor.chordHint"));
        chordHint.setWrapText(true);
        VBox chords = new VBox(10, Ui.withClass(new Label(i18n.t("editor.chords")), "muted"), chordHint, chordRow, chordAdd);
        chords.setAlignment(Pos.TOP_CENTER);
        VBox surface = new VBox(18, grid, Ui.withClass(new Label(i18n.t("editor.knob")), "muted"), knobRow, chords);
        surface.setAlignment(Pos.TOP_CENTER);
        surface.getStyleClass().add("pad-surface");
        padWarning.getStyleClass().add("text-warn");
        padWarning.setWrapText(true);
        VBox box = new VBox(10, padTitle, padHint, padWarning, surface);
        refreshPadWarning();
        return box;
    }

    private final Label padWarning = new Label();
    private final javafx.scene.layout.FlowPane chordRow = new javafx.scene.layout.FlowPane();
    private final ComboBox<ControlId> chordAdd = new ComboBox<>();
    private boolean rebuildingChords;

    /** Mostra as combinações com ação (e a selecionada); o resto fica no "Adicionar". */
    private void rebuildChords() {
        rebuildingChords = true;
        try {
            for (ControlId c : ControlId.values()) {
                if (c.isChord()) {
                    ToggleButton old = tiles.remove(c);
                    if (old != null) {
                        old.setToggleGroup(null);
                    }
                }
            }
            chordRow.getChildren().clear();
            List<ControlId> free = new java.util.ArrayList<>();
            for (ControlId c : ControlId.values()) {
                if (!c.isChord()) {
                    continue;
                }
                if (!working.binding(c).isNone() || c == selected) {
                    ToggleButton t = makeTile(c, "chord-tile");
                    chordRow.getChildren().add(t);
                    if (c == selected) {
                        t.setSelected(true);
                    }
                } else {
                    free.add(c);
                }
            }
            chordAdd.getItems().setAll(free);
            chordAdd.setValue(null);
            chordRow.setVisible(!chordRow.getChildren().isEmpty());
            chordRow.setManaged(chordRow.isVisible());
        } finally {
            rebuildingChords = false;
        }
    }

    private ToggleButton makeTile(ControlId control, String styleClass) {
        Label id = new Label(main.controlName(control));
        id.getStyleClass().add("tile-id");
        Label summary = new Label();
        summary.getStyleClass().add("tile-summary");
        Label type = new Label();
        type.getStyleClass().add("tile-type");
        VBox g = new VBox(4, id, summary, type);
        g.setAlignment(Pos.CENTER);
        ToggleButton t = new ToggleButton();
        t.setGraphic(g);
        t.getStyleClass().add(styleClass);
        t.setToggleGroup(tileGroup);
        t.setUserData(new Label[]{summary, type});
        t.setMaxWidth(Double.MAX_VALUE);
        t.setOnAction(e -> select(control));
        tiles.put(control, t);
        return t;
    }

    private Node buildProperties() {
        propTitle.getStyleClass().add("section-title");
        propNote.getStyleClass().add("muted");
        propNote.setWrapText(true);

        labelField.setPromptText(i18n.t("editor.labelPrompt"));
        labelField.textProperty().addListener((o, a, b) -> commitDraft());

        typeBox.getItems().setAll(Arrays.stream(ActionType.values()).filter(ActionType::selectable)
                .collect(Collectors.toList()));
        typeBox.setMaxWidth(Double.MAX_VALUE);
        typeBox.setCellFactory(lv -> new TypeCell());
        typeBox.setButtonCell(new TypeCell());
        typeBox.valueProperty().addListener((o, a, b) -> {
            updateParams();
            commitDraft();
        });
        availabilityLabel.getStyleClass().add("text-warn");
        availabilityLabel.setWrapText(true);

        // OPEN_APP e OPEN_PATH usam a mesma linha de caminho; os botões mudam conforme o tipo
        pathField.textProperty().addListener((o, a, b) -> commitDraft());
        browseApp.setText(i18n.t("editor.browse"));
        browseApp.setOnAction(e -> chooseFile(true));
        browseFile.setText(i18n.t("editor.file"));
        browseFile.setOnAction(e -> chooseFile(false));
        browseFolder.setText(i18n.t("editor.folder"));
        browseFolder.setOnAction(e -> chooseFolder());
        pickApp.setText(i18n.t("apps.button"));
        pickApp.setOnAction(e -> AppPicker.show(main.scene(), i18n).ifPresent(this::useApp));
        pathRow = new HBox(6, pathField, browseApp, browseFile, browseFolder);
        HBox.setHgrow(pathField, Priority.ALWAYS);
        pathBox = new VBox(6, pathRow, pickApp);
        argsArea.setPrefRowCount(3);
        argsArea.setWrapText(false);
        argsArea.setPromptText(i18n.t("editor.argsPrompt"));
        argsArea.textProperty().addListener((o, a, b) -> commitDraft());
        executableLabel = fieldLabel("editor.executable");
        pathLabel = fieldLabel("editor.pathLabel");
        argsLabel = fieldLabel("editor.args");
        argsHint = Ui.muted(i18n.t("editor.argsHint"));

        // OPEN_URL
        urlField.setPromptText("https://");
        urlField.textProperty().addListener((o, a, b) -> commitDraft());
        urlParams = new VBox(6, fieldLabel("editor.url"), urlField, Ui.muted(i18n.t("editor.urlHint")));

        // SEND_SHORTCUT: clique no campo e aperte o atalho
        keysField.setEditable(false);
        keysField.setPromptText(i18n.t("editor.keysPrompt"));
        keysField.getStyleClass().add("mono");
        keysField.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            e.consume();
            String captured = ShortcutCapture.fromEvent(e);
            if (captured != null) {
                keysField.setText(captured);
                commitDraft();
            }
        });
        Button clearKeys = new Button(i18n.t("editor.keysClear"));
        clearKeys.setOnAction(e -> {
            keysField.clear();
            commitDraft();
        });
        HBox.setHgrow(keysField, javafx.scene.layout.Priority.ALWAYS);
        keysParams = new VBox(6, fieldLabel("editor.keys"), new HBox(8, keysField, clearKeys),
                Ui.muted(i18n.t("editor.keysHint")));

        // SWITCH_PROFILE
        targetBox.setMaxWidth(Double.MAX_VALUE);
        targetBox.valueProperty().addListener((o, a, b) -> commitDraft());
        targetParams = new VBox(6, fieldLabel("editor.target"), targetBox, Ui.muted(i18n.t("editor.targetHint")));

        typeDescription = Ui.muted("");

        // TYPE_TEXT
        textArea.setPrefRowCount(4);
        textArea.setWrapText(true);
        textArea.setPromptText(i18n.t("editor.textPrompt"));
        textArea.textProperty().addListener((o, a, b) -> commitDraft());
        Label textHint = Ui.muted(i18n.t("editor.textHint"));
        textHint.setWrapText(true);
        textParams = new VBox(6, fieldLabel("editor.text"), textArea, textHint);

        stepsParams = buildStepsEditor();

        // DISPLAY_RESOLUTION
        displayBox.setMaxWidth(Double.MAX_VALUE);
        displayBox.valueProperty().addListener((o, a, b) -> commitDraft());
        displayNow.getStyleClass().add("muted");
        displayNow.setWrapText(true);
        Label displayHint = Ui.muted(i18n.t("editor.displayHint"));
        displayHint.setWrapText(true);
        displayParams = new VBox(6, fieldLabel("editor.display"), displayBox, displayNow, displayHint);

        issuesLabel.getStyleClass().add("text-error");
        issuesLabel.setWrapText(true);
        warningLabel.getStyleClass().add("text-warn");
        warningLabel.setWrapText(true);

        testBtn.setText(i18n.t("editor.test"));
        testBtn.setOnAction(e -> testCurrent());
        Label testHint = Ui.muted(i18n.t("editor.testHint"));

        VBox props = new VBox(10,
                propTitle, propNote,
                fieldLabel("editor.label"), labelField,
                fieldLabel("editor.type"), typeBox, availabilityLabel,
                paramsBox,
                issuesLabel, warningLabel,
                new HBox(8, testBtn), testHint);
        props.getStyleClass().add("props-panel");
        return props;
    }

    /** Lista de passos + linha para adicionar um passo. */
    private Node buildStepsEditor() {
        stepsList.setPrefHeight(170);
        stepsList.setPlaceholder(Ui.muted(i18n.t("editor.stepsEmpty")));
        stepsList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Binding item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : (getIndex() + 1) + ". " + Ui.stepText(i18n, item));
            }
        });
        Button up = new Button(i18n.t("editor.stepUp"));
        Button down = new Button(i18n.t("editor.stepDown"));
        Button remove = new Button(i18n.t("editor.stepRemove"));
        up.setOnAction(e -> moveStep(-1));
        down.setOnAction(e -> moveStep(1));
        remove.setOnAction(e -> {
            int i = stepsList.getSelectionModel().getSelectedIndex();
            if (i >= 0) {
                draftSteps.remove(i);
                commitDraft();
            }
        });
        HBox listButtons = new HBox(6, up, down, remove);

        stepType.getItems().setAll(Arrays.stream(ActionType.values()).filter(ActionType::allowedInSequence)
                .collect(Collectors.toList()));
        stepType.setCellFactory(lv -> new TypeCell());
        stepType.setButtonCell(new TypeCell());
        stepType.setValue(ActionType.OPEN_URL);
        stepType.valueProperty().addListener((o, a, b) -> updateStepInput());
        stepValue.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (stepType.getValue() == ActionType.SEND_SHORTCUT) {
                e.consume();
                String captured = ShortcutCapture.fromEvent(e);
                if (captured != null) {
                    stepValue.setText(captured);
                }
            } else if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                e.consume();
                addStep();
            }
        });
        stepBrowse.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            boolean exe = stepType.getValue() == ActionType.OPEN_APP;
            fc.setTitle(i18n.t(exe ? "editor.chooseExe" : "editor.chooseFile"));
            if (exe && com.apso.macro.platform.OsInfo.isWindows()) {
                fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(i18n.t("editor.exeFilter"), "*.exe", "*.com"));
            }
            File f = fc.showOpenDialog(main.scene().getWindow());
            if (f != null) {
                stepValue.setText(f.getAbsolutePath());
            }
        });
        stepFolder.setText(i18n.t("editor.folder"));
        stepFolder.setOnAction(e -> {
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle(i18n.t("editor.chooseFolder"));
            File f = dc.showDialog(main.scene().getWindow());
            if (f != null) {
                stepValue.setText(f.getAbsolutePath());
            }
        });
        stepApps.setText(i18n.t("apps.button"));
        stepApps.setOnAction(e -> AppPicker.show(main.scene(), i18n).ifPresent(app -> {
            boolean exe = app.hasExe() && stepType.getValue() == ActionType.OPEN_APP;
            if (!exe) {
                stepType.setValue(ActionType.OPEN_PATH);
            }
            stepValue.setText((exe ? app.exe() : app.shortcut()).toString());
        }));
        Button add = new Button(i18n.t("editor.stepAdd"));
        add.getStyleClass().add("accent");
        add.setOnAction(e -> addStep());
        HBox.setHgrow(stepValue, Priority.ALWAYS);
        stepType.setMaxWidth(Double.MAX_VALUE);
        add.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        stepBrowse.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        stepFolder.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        stepValue.setMaxWidth(Double.MAX_VALUE);
        javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttonRow = new HBox(6, stepBrowse, stepFolder, spacer, add);
        buttonRow.setAlignment(Pos.CENTER_LEFT);
        stepApps.setMaxWidth(Double.MAX_VALUE);
        VBox addRow = new VBox(6, stepType, stepValue, stepApps, buttonRow);

        gapSpinner.setEditable(true);
        gapSpinner.setPrefWidth(90);
        gapSpinner.valueProperty().addListener((o, a, b) -> commitDraft());
        HBox gapRow = new HBox(8, gapSpinner, new Label(i18n.t("editor.gapUnit")));
        gapRow.setAlignment(Pos.CENTER_LEFT);
        Label gapHint = Ui.muted(i18n.t("editor.gapHint"));
        gapHint.setWrapText(true);
        stepError.getStyleClass().add("text-error");
        stepError.setWrapText(true);
        Label hint = Ui.muted(i18n.t("editor.stepsHint", BindingValidatorLimits.STEPS, BindingValidatorLimits.TOTAL_SECONDS));
        hint.setWrapText(true);
        updateStepInput();
        return new VBox(6, fieldLabel("editor.steps"), stepsList, listButtons,
                fieldLabel("editor.gap"), gapRow, gapHint,
                fieldLabel("editor.stepNew"), addRow, stepError, hint);
    }

    /** Limites mostrados no texto de ajuda. */
    private static final class BindingValidatorLimits {
        static final int STEPS = com.apso.macro.action.BindingValidator.MAX_STEPS;
        static final int TOTAL_SECONDS = com.apso.macro.action.BindingValidator.MAX_TOTAL_WAIT_MS / 1000;
    }

    private void updateStepInput() {
        ActionType t = stepType.getValue() == null ? ActionType.OPEN_URL : stepType.getValue();
        stepValue.clear();
        stepError.setText("");
        boolean hasValue = switch (t) {
            case OPEN_APP, OPEN_PATH, OPEN_URL, SEND_SHORTCUT, TYPE_TEXT, WAIT, DISPLAY_RESOLUTION -> true;
            default -> false;
        };
        showNode(stepValue, hasValue);
        showNode(stepBrowse, t.usesPath());
        showNode(stepFolder, t == ActionType.OPEN_PATH);
        showNode(stepApps, t.usesPath());
        stepBrowse.setText(t == ActionType.OPEN_PATH ? i18n.t("editor.file") : "…");
        stepValue.setEditable(t != ActionType.SEND_SHORTCUT);
        stepValue.setPromptText(hasValue ? i18n.t("editor.stepValue." + t.name()) : "");
        stepValue.getStyleClass().remove("mono");
        if (t == ActionType.SEND_SHORTCUT) {
            stepValue.getStyleClass().add("mono");
        }
    }

    private void addStep() {
        ActionType t = stepType.getValue() == null ? ActionType.OPEN_URL : stepType.getValue();
        String v = stepValue.getText() == null ? "" : stepValue.getText();
        Binding step = switch (t) {
            case OPEN_APP -> Binding.openApp(cleanPath(v), List.of());
            case OPEN_PATH -> Binding.openPath(cleanPath(v));
            case OPEN_URL -> Binding.openUrl(blankToNull(v));
            case SEND_SHORTCUT -> Binding.sendShortcut(blankToNull(v));
            case TYPE_TEXT -> Binding.typeText(v.isEmpty() ? null : v);
            case WAIT -> Binding.waitMs(parseMs(v));
            case DISPLAY_RESOLUTION -> Binding.displayResolution(blankToNull(v));
            default -> Binding.simple(t);
        };
        if (draftSteps.size() >= com.apso.macro.action.BindingValidator.MAX_STEPS) {
            stepError.setText(i18n.t("validation.steps.tooMany", com.apso.macro.action.BindingValidator.MAX_STEPS));
            return;
        }
        List<ValidationIssue> issues = com.apso.macro.action.BindingValidator.validateStep("step", step);
        if (!issues.isEmpty()) {
            stepError.setText(i18n.issue(issues.get(0)));
            return;
        }
        stepError.setText("");
        draftSteps.add(step);
        stepsList.getSelectionModel().select(draftSteps.size() - 1);
        stepValue.clear();
        commitDraft();
    }

    /** App escolhido na lista: o .exe quando der; senão abre pelo próprio atalho. */
    private void useApp(com.apso.macro.platform.InstalledApps.App app) {
        ActionType t = typeBox.getValue();
        boolean exe = app.hasExe() && t == ActionType.OPEN_APP;
        if (!exe && t != ActionType.OPEN_PATH) {
            typeBox.setValue(ActionType.OPEN_PATH);
        }
        pathField.setText((exe ? app.exe() : app.shortcut()).toString());
        if (labelField.getText() == null || labelField.getText().isBlank()) {
            labelField.setText(app.name());
        }
        commitDraft();
    }

    /** Lista as resoluções do monitor (uma vez) e mostra a atual e a normal. */
    private void refreshDisplayModes() {
        boolean was = loading;
        loading = true;
        try {
            String keep = displayBox.getValue();
            if (displayBox.getItems().size() <= 1) {
                java.util.List<String> modes = ctx.platform.displayModes();
                java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<>(modes);
                if (keep != null) {
                    all.add(keep);
                }
                displayBox.getItems().setAll(all);
            }
            displayBox.setValue(keep);
        } finally {
            loading = was;
        }
        if (com.apso.macro.platform.OsInfo.isWindows()) {
            try {
                String now = com.apso.macro.platform.DisplayModes.current().map(m -> m.text()).orElse("?");
                String normal = com.apso.macro.platform.DisplayModes.normal().map(m -> m.text()).orElse("?");
                displayNow.setText(i18n.t("editor.displayNow", now, normal));
            } catch (RuntimeException | Error ex) {
                displayNow.setText("");
            }
        }
    }

    private int gapMillis() {
        Double v = gapSpinner.getValue();
        return v == null ? 0 : (int) Math.round(Math.max(0, Math.min(10, v)) * 1000);
    }

    private static int parseMs(String v) {
        try {
            return Integer.parseInt(v.strip());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void moveStep(int delta) {
        int i = stepsList.getSelectionModel().getSelectedIndex();
        int j = i + delta;
        if (i < 0 || j < 0 || j >= draftSteps.size()) {
            return;
        }
        Binding b = draftSteps.remove(i);
        draftSteps.add(j, b);
        stepsList.getSelectionModel().select(j);
        commitDraft();
    }

    private Label fieldLabel(String key) {
        Label l = new Label(i18n.t(key));
        l.getStyleClass().add("field-label");
        return l;
    }

    private static HBox row(TextField field, Node... buttons) {
        HBox h = new HBox(6);
        h.getChildren().add(field);
        h.getChildren().addAll(buttons);
        HBox.setHgrow(field, Priority.ALWAYS);
        return h;
    }

    /** Célula da lista de tipos: tipos indisponíveis aparecem desabilitados. */
    private final class TypeCell extends ListCell<ActionType> {
        @Override
        protected void updateItem(ActionType item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setDisable(false);
                return;
            }
            ActionExecutor.Availability av = ctx.registry.availability(item);
            setText(i18n.action(item) + (av.available() ? "" : "  " + i18n.t("editor.unavailableSuffix")));
            setDisable(!av.available());
        }
    }

    // ------------------------------------------------------------------ seleção e campos

    /** Avisa quando o MacroPad está ligado mas este app ainda não aprendeu as teclas dele. */
    private void refreshPadWarning() {
        var m = ctx.mapping();
        boolean show = ctx.realPadConnected() && (m == null || m.usable().isEmpty());
        padWarning.setText(show ? i18n.t("editor.padNotLearned") : "");
        padWarning.setVisible(show);
        padWarning.setManaged(show);
    }

    private void select(ControlId control) {
        refreshPadWarning();
        selected = control;
        ctx.settings.lastControl = control.name();
        ToggleButton t = tiles.get(control);
        if (t != null && !t.isSelected()) {
            t.setSelected(true);
        }
        propTitle.setText(main.controlName(control));
        String note = switch (control) {
            case KNOB_PRESS -> i18n.t("editor.note.knobPress");
            case KNOB_CW, KNOB_CCW -> i18n.t("editor.note.knobTurn");
            default -> control.isChord() ? i18n.t("editor.note.chord") : "";
        };
        var m = ctx.mapping();
        if (m != null && m.nativeControls().contains(control)) {
            note = (note.isEmpty() ? "" : note + "\n\n") + i18n.t("editor.note.native");
        }
        propNote.setText(note);
        propNote.setVisible(!note.isEmpty());
        propNote.setManaged(!note.isEmpty());
        loadFields(working.binding(control));
    }

    private void loadFields(Binding b) {
        loading = true;
        try {
            labelField.setText(b.label() == null ? "" : b.label());
            typeBox.setValue(b.type() == null ? ActionType.NONE : b.type());
            pathField.setText(b.path() == null ? "" : b.path());
            argsArea.setText(String.join("\n", b.argsOrEmpty()));
            urlField.setText(b.url() == null ? "" : b.url());
            keysField.setText(b.keys() == null ? "" : b.keys());
            textArea.setText(b.text() == null ? "" : b.text());
            if (b.display() != null && !displayBox.getItems().contains(b.display())) {
                displayBox.getItems().add(b.display());
            }
            displayBox.setValue(b.display());
            draftSteps.setAll(b.stepsOrEmpty());
            gapSpinner.getValueFactory().setValue(b.gapOrZero() / 1000.0);
            stepError.setText("");
            refreshTargetBox(b.target());
        } finally {
            loading = false;
        }
        updateParams();
        refreshValidation();
    }

    private void refreshTargetBox(String targetId) {
        boolean was = loading;
        loading = true;
        try {
            List<Profile> others = ctx.profiles.profiles().stream()
                    .filter(p -> !p.id().equals(working.id()))
                    .collect(Collectors.toList());
            targetBox.getItems().setAll(others);
            targetBox.setValue(others.stream().filter(p -> p.id().equals(targetId)).findFirst().orElse(null));
        } finally {
            loading = was;
        }
    }

    private void updateParams() {
        ActionType t = typeBox.getValue() == null ? ActionType.NONE : typeBox.getValue();
        paramsBox.getChildren().clear();
        boolean app = t == ActionType.OPEN_APP;
        showNode(browseApp, app);
        showNode(browseFile, !app);
        showNode(browseFolder, !app);
        switch (t) {
            case OPEN_APP -> paramsBox.getChildren().addAll(executableLabel, pathBox, argsLabel, argsArea, argsHint);
            case OPEN_PATH -> paramsBox.getChildren().addAll(pathLabel, pathBox);
            case OPEN_URL -> paramsBox.getChildren().add(urlParams);
            case SEND_SHORTCUT -> paramsBox.getChildren().add(keysParams);
            case SWITCH_PROFILE -> paramsBox.getChildren().add(targetParams);
            case TYPE_TEXT -> paramsBox.getChildren().add(textParams);
            case DISPLAY_RESOLUTION -> {
                refreshDisplayModes();
                paramsBox.getChildren().add(displayParams);
            }
            case SEQUENCE -> paramsBox.getChildren().add(stepsParams);
            default -> {
                typeDescription.setText(i18n.t("editor.desc." + t.name()));
                paramsBox.getChildren().add(typeDescription);
            }
        }
        ActionExecutor.Availability av = ctx.registry.availability(t);
        availabilityLabel.setText(av.available() ? "" : i18n.t(av.reasonKey()));
        availabilityLabel.setVisible(!av.available());
        availabilityLabel.setManaged(!av.available());
    }

    private Binding buildBinding() {
        ActionType t = typeBox.getValue() == null ? ActionType.NONE : typeBox.getValue();
        Binding b = switch (t) {
            case OPEN_APP -> new Binding(t, null, cleanPath(pathField.getText()), parseArgs(), null, null, null);
            case OPEN_PATH -> new Binding(t, null, cleanPath(pathField.getText()), null, null, null, null);
            case OPEN_URL -> new Binding(t, null, null, null, blankToNull(urlField.getText()), null, null);
            case SEND_SHORTCUT -> Binding.sendShortcut(blankToNull(keysField.getText()));
            case SWITCH_PROFILE -> new Binding(t, null, null, null, null,
                    targetBox.getValue() == null ? null : targetBox.getValue().id(), null);
            case TYPE_TEXT -> Binding.typeText(textArea.getText().isEmpty() ? null : textArea.getText());
            case DISPLAY_RESOLUTION -> Binding.displayResolution(displayBox.getValue());
            case SEQUENCE -> Binding.sequence(new java.util.ArrayList<>(draftSteps)).withGap(gapMillis());
            default -> Binding.simple(t);
        };
        return b.withLabel(labelField.getText());
    }

    private List<String> parseArgs() {
        return Arrays.stream(argsArea.getText().split("\\R"))
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }

    /** Aceita caminhos colados com aspas ("Copiar como caminho" do Explorer). */
    static String cleanPath(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.strip();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1).strip();
        }
        return s.isEmpty() ? null : s;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private void commitDraft() {
        if (loading || selected == null) {
            return;
        }
        working = working.withBinding(selected, buildBinding());
        updateTile(selected);
        updateDirty();
        refreshValidation();
    }

    // ------------------------------------------------------------------ estado visual

    private void refreshAllTiles() {
        rebuildChords();
        for (ControlId c : ControlId.values()) {
            updateTile(c);
        }
    }

    private void updateTile(ControlId c) {
        ToggleButton t = tiles.get(c);
        if (t == null) {
            return;
        }
        Label[] labels = (Label[]) t.getUserData();
        Binding b = working.binding(c);
        String summary = Ui.summary(i18n, b, ctx.profiles);
        String typeName = b.isNone() ? "" : i18n.action(b.type());
        labels[0].setText(summary);
        labels[1].setText(typeName.equals(summary) ? "" : typeName);
        t.getStyleClass().remove("tile-empty");
        if (b.isNone()) {
            t.getStyleClass().add("tile-empty");
        }
    }

    private void refreshValidation() {
        List<ValidationIssue> issues = ProfileValidator.validate(working);
        for (ControlId c : ControlId.values()) {
            ToggleButton t = tiles.get(c);
            if (t == null) {
                continue;
            }
            boolean bad = issues.stream().anyMatch(i -> i.field().startsWith(c.name() + ".") || i.field().equals(c.name()));
            t.getStyleClass().remove("tile-error");
            if (bad) {
                t.getStyleClass().add("tile-error");
            }
        }
        List<String> mine = issues.stream()
                .filter(i -> selected != null && (i.field().startsWith(selected.name() + ".")))
                .map(i18n::issue)
                .distinct()
                .collect(Collectors.toList());
        issuesLabel.setText(String.join("\n", mine));
        issuesLabel.setVisible(!mine.isEmpty());
        issuesLabel.setManaged(!mine.isEmpty());

        Binding b = selected == null ? Binding.none() : working.binding(selected);
        String warn = mine.isEmpty() ? pathWarning(b) : null;
        warningLabel.setText(warn == null ? "" : warn);
        warningLabel.setVisible(warn != null);
        warningLabel.setManaged(warn != null);

        boolean available = ctx.registry.availability(b.type() == null ? ActionType.NONE : b.type()).available();
        testBtn.setDisable(b.isNone() || !mine.isEmpty() || !available);
        saveBtn.setDisable(!isDirty() || !issues.isEmpty());
        if (!issues.isEmpty() && isDirty()) {
            saveBtn.setTooltip(new Tooltip(i18n.t("editor.fixBeforeSave")));
        } else {
            saveBtn.setTooltip(new Tooltip("Ctrl+S"));
        }
    }

    /** Aviso (não bloqueia): o caminho não existe neste PC. */
    private String pathWarning(Binding b) {
        if (b.type() == null || !b.type().usesPath() || b.path() == null) {
            return null;
        }
        if (b.path().startsWith("\\\\")) {
            return null; // caminho de rede: não verificar aqui para não travar a interface
        }
        try {
            if (!Files.exists(Path.of(b.path()))) {
                return i18n.t("editor.warn.missing");
            }
        } catch (InvalidPathException e) {
            return null;
        }
        return null;
    }

    private void updateDirty() {
        boolean dirty = isDirty();
        dirtyLabel.setVisible(dirty);
        dirtyLabel.setManaged(dirty);
        discardBtn.setDisable(!dirty);
        saveBtn.setDisable(!dirty || !ProfileValidator.validate(working).isEmpty());
    }

    private void updateActivateButton() {
        boolean isActive = ctx.profiles.active() != null && ctx.profiles.active().id().equals(saved.id());
        activateBtn.setText(isActive ? i18n.t("editor.isActive") : i18n.t("editor.activate"));
        activateBtn.setDisable(isActive);
    }

    private void refreshProfileBox() {
        updatingProfileBox = true;
        try {
            profileBox.getItems().setAll(ctx.profiles.profiles());
            profileBox.getItems().stream().filter(p -> p.id().equals(saved.id())).findFirst()
                    .ifPresent(profileBox::setValue);
        } finally {
            updatingProfileBox = false;
        }
    }

    // ------------------------------------------------------------------ ações do usuário

    private void onProfileBoxChanged(Profile old, Profile val) {
        if (updatingProfileBox || val == null || val.id().equals(saved.id())) {
            return;
        }
        if (!confirmLeave()) {
            updatingProfileBox = true;
            profileBox.setValue(old);
            updatingProfileBox = false;
            return;
        }
        loadProfile(val);
    }

    /** Abre um perfil no editor (pergunta antes se houver rascunho de outro perfil). */
    void openProfile(String id) {
        if (id.equals(saved.id())) {
            return;
        }
        Optional<Profile> p = ctx.profiles.find(id);
        if (p.isPresent() && confirmLeave()) {
            loadProfile(p.get());
        }
    }

    private void loadProfile(Profile p) {
        saved = p;
        working = p.copy();
        refreshProfileBox();
        refreshAllTiles();
        select(selected == null ? ControlId.K1 : selected);
        updateDirty();
        updateActivateButton();
    }

    /** Salva o rascunho. Retorna true se ficou tudo salvo. */
    public boolean save() {
        if (!isDirty()) {
            return true;
        }
        try {
            saved = ctx.profiles.save(working);
            working = saved.copy();
            updateDirty();
            refreshValidation();
            main.setStatus(i18n.t("editor.saved", saved.name()), "status-ok");
            return true;
        } catch (ProfileFormatException e) {
            String detail = e.issues().stream().map(i -> i.field() + ": " + i18n.issue(i))
                    .collect(Collectors.joining("\n"));
            Ui.error(main.scene(), i18n.t("editor.saveFailed"), detail.isEmpty() ? i18n.t(e.messageKey()) : detail);
        } catch (IOException e) {
            Ui.error(main.scene(), i18n.t("editor.saveFailed"), i18n.t("error.io", e.getMessage()));
        } catch (IllegalStateException e) {
            Ui.error(main.scene(), i18n.t("editor.saveFailed"), i18n.t(e.getMessage()));
        }
        return false;
    }

    private void discard() {
        working = saved.copy();
        refreshAllTiles();
        select(selected);
        updateDirty();
    }

    /** Pergunta o que fazer com alterações não salvas. Retorna true se pode continuar. */
    public boolean confirmLeave() {
        if (!isDirty()) {
            return true;
        }
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        Ui.style(a, main.scene());
        a.setTitle(i18n.t("editor.unsavedTitle"));
        a.setHeaderText(i18n.t("editor.unsavedTitle"));
        a.setContentText(i18n.t("editor.unsavedText", saved.name()));
        a.setGraphic(null);
        ButtonType saveType = new ButtonType(i18n.t("editor.save"), ButtonBar.ButtonData.YES);
        ButtonType discardType = new ButtonType(i18n.t("editor.discard"), ButtonBar.ButtonData.NO);
        ButtonType cancel = new ButtonType(i18n.t("common.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        a.getButtonTypes().setAll(saveType, discardType, cancel);
        Optional<ButtonType> r = a.showAndWait();
        if (r.isEmpty() || r.get() == cancel) {
            return false;
        }
        if (r.get() == saveType) {
            return save();
        }
        discard();
        return true;
    }

    private void testCurrent() {
        Binding b = buildBinding();
        if (b.isNone()) {
            return;
        }
        ctx.dispatcher.submit("test", selected, b, working.id());
    }

    private void chooseFile(boolean executable) {
        FileChooser fc = new FileChooser();
        fc.setTitle(i18n.t(executable ? "editor.chooseExe" : "editor.chooseFile"));
        if (executable && com.apso.macro.platform.OsInfo.isWindows()) {
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(i18n.t("editor.exeFilter"), "*.exe", "*.com"));
        }
        initialDir().ifPresent(fc::setInitialDirectory);
        File f = fc.showOpenDialog(main.scene().getWindow());
        if (f != null) {
            pathField.setText(f.getAbsolutePath());
        }
    }

    private void chooseFolder() {
        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle(i18n.t("editor.chooseFolder"));
        initialDir().ifPresent(dc::setInitialDirectory);
        File f = dc.showDialog(main.scene().getWindow());
        if (f != null) {
            pathField.setText(f.getAbsolutePath());
        }
    }

    private Optional<File> initialDir() {
        String p = cleanPath(pathField.getText());
        if (p == null) {
            return Optional.empty();
        }
        try {
            Path path = Path.of(p);
            Path dir = Files.isDirectory(path) ? path : path.getParent();
            return dir != null && Files.isDirectory(dir) ? Optional.of(dir.toFile()) : Optional.empty();
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    // ------------------------------------------------------------------ eventos externos

    void onProfilesChanged() {
        Optional<Profile> current = ctx.profiles.find(saved.id());
        if (current.isEmpty()) {
            // o perfil em edição foi excluído
            loadProfile(ctx.profiles.active());
            return;
        }
        Profile fresh = current.get();
        if (isDirty()) {
            saved = fresh;
            working = working.withName(fresh.name());
        } else {
            saved = fresh;
            working = fresh.copy();
        }
        refreshProfileBox();
        refreshTargetBox(working.binding(selected).target());
        refreshAllTiles();
        updateDirty();
        refreshValidation();
        updateActivateButton();
    }

    void onActiveChanged() {
        updateActivateButton();
    }

    private static void showNode(Node n, boolean show) {
        n.setVisible(show);
        n.setManaged(show);
    }
}

package com.apso.macro.ui;

import com.apso.macro.action.Binding;
import com.apso.macro.app.AppContext;
import com.apso.macro.device.ControlId;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileFormatException;
import com.apso.macro.profile.ProfileManager;
import com.apso.macro.profile.ProfileRepository;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.util.stream.Collectors;

/** Criar, renomear, duplicar, excluir, ativar, importar (com revisão) e exportar perfis. */
public final class ProfilesView {

    private final MainView main;
    private final AppContext ctx;
    private final I18n i18n;
    private final VBox root = new VBox(14);
    private final ListView<Profile> list = new ListView<>();
    private final VBox problemsBox = new VBox(4);
    private Button activate;
    private final javafx.scene.control.ColorPicker colorPicker = new javafx.scene.control.ColorPicker();
    private boolean updatingColor;

    ProfilesView(MainView main) {
        this.main = main;
        this.ctx = main.ctx();
        this.i18n = main.i18n();
        build();
        refresh();
    }

    public Node root() {
        return root;
    }

    private void build() {
        root.getStyleClass().add("view");
        list.setCellFactory(lv -> new ProfileCell());
        list.getStyleClass().add("profile-list");
        list.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                editSelected();
            }
        });
        VBox.setVgrow(list, Priority.ALWAYS);

        activate = button("profiles.activate", this::activateSelected);
        activate.getStyleClass().add("accent");
        list.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> updateActivate());
        Button edit = button("profiles.edit", this::editSelected);
        Button create = button("profiles.new", this::createProfile);
        Button rename = button("profiles.rename", this::renameSelected);
        Button duplicate = button("profiles.duplicate", this::duplicateSelected);
        Button delete = button("profiles.delete", this::deleteSelected);
        delete.getStyleClass().add("danger");
        Button importBtn = button("profiles.import", this::importProfile);
        Button exportBtn = button("profiles.export", this::exportSelected);

        colorPicker.setMaxWidth(Double.MAX_VALUE);
        colorPicker.getStyleClass().add("button");
        colorPicker.setOnAction(e -> {
            Profile p = selected();
            if (p == null || updatingColor) {
                return;
            }
            String hex = Ui.hex(colorPicker.getValue());
            if (!hex.equalsIgnoreCase(p.displayColor()) || p.color() == null) {
                run(() -> ctx.profiles.setColor(p.id(), hex));
            }
        });
        colorPicker.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        list.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> syncColor());

        for (Button b : new Button[]{edit, rename, duplicate, delete, exportBtn}) {
            b.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        }

        VBox actions = new VBox(8, activate, edit, create, rename, duplicate, delete,
                Ui.withClass(new Label(i18n.t("profiles.color")), "field-label"), colorPicker,
                Ui.withClass(new Label(i18n.t("profiles.files")), "field-label"), importBtn, exportBtn);
        actions.setPrefWidth(200);
        for (Node n : actions.getChildren()) {
            if (n instanceof Button b) {
                b.setMaxWidth(Double.MAX_VALUE);
            }
        }

        VBox left = new VBox(10, problemsBox, list);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox body = new HBox(16, left, actions);
        VBox.setVgrow(body, Priority.ALWAYS);
        root.getChildren().setAll(Ui.title(i18n.t("nav.PROFILES")), Ui.muted(i18n.t("profiles.hint")), body);
    }

    private void syncColor() {
        Profile p = selected();
        updatingColor = true;
        try {
            colorPicker.setValue(p == null ? javafx.scene.paint.Color.TRANSPARENT
                    : javafx.scene.paint.Color.web(p.displayColor()));
        } finally {
            updatingColor = false;
        }
    }

    private Button button(String key, Runnable action) {
        Button b = new Button(i18n.t(key));
        b.setOnAction(e -> action.run());
        return b;
    }

    void refresh() {
        Profile sel = list.getSelectionModel().getSelectedItem();
        list.getItems().setAll(ctx.profiles.profiles());
        String keepId = sel != null ? sel.id() : ctx.profiles.active() == null ? null : ctx.profiles.active().id();
        list.getItems().stream().filter(p -> p.id().equals(keepId)).findFirst()
                .ifPresent(p -> list.getSelectionModel().select(p));

        problemsBox.getChildren().clear();
        for (ProfileRepository.LoadProblem p : ctx.profiles.loadProblems()) {
            Label l = new Label(i18n.t("profiles.loadProblem", p.file().getFileName().toString(),
                    i18n.t(p.messageKey(), p.detail() == null ? "" : i18n.t(p.detail()))));
            l.getStyleClass().add("text-warn");
            l.setWrapText(true);
            problemsBox.getChildren().add(l);
        }
        problemsBox.setVisible(!problemsBox.getChildren().isEmpty());
        problemsBox.setManaged(!problemsBox.getChildren().isEmpty());
        updateActivate();
        syncColor();
    }

    private void updateActivate() {
        Profile sel = selected();
        Profile active = ctx.profiles.active();
        activate.setDisable(sel == null || (active != null && active.id().equals(sel.id())));
    }

    private final class ProfileCell extends ListCell<Profile> {
        @Override
        protected void updateItem(Profile p, boolean empty) {
            super.updateItem(p, empty);
            if (empty || p == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            Label name = new Label(p.name());
            name.getStyleClass().add("profile-name");
            long used = java.util.Arrays.stream(ControlId.values()).filter(c -> !p.binding(c).isNone()).count();
            Label meta = Ui.muted(p.id() + "  ·  " + i18n.t("profiles.usedControls", used));
            VBox text = new VBox(2, name, meta);
            javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(7,
                    javafx.scene.paint.Color.web(p.displayColor()));
            HBox row = new HBox(10, dot, text, Ui.spacer());
            row.setAlignment(Pos.CENTER_LEFT);
            Profile active = ctx.profiles.active();
            if (active != null && active.id().equals(p.id())) {
                Label badge = new Label(i18n.t("profiles.activeBadge"));
                badge.getStyleClass().add("badge-ok");
                row.getChildren().add(badge);
            }
            setText(null);
            setGraphic(row);
        }
    }

    private Profile selected() {
        return list.getSelectionModel().getSelectedItem();
    }

    private void activateSelected() {
        Profile p = selected();
        if (p != null) {
            ctx.profiles.activate(p.id());
        }
    }

    private void editSelected() {
        Profile p = selected();
        if (p == null) {
            return;
        }
        main.show(MainView.ViewId.ACTIONS);
        main.actionsView().openProfile(p.id());
    }

    private void createProfile() {
        Ui.askText(main.scene(), i18n.t("profiles.new"), i18n.t("profiles.askName"), "")
                .ifPresent(name -> run(() -> {
                    Profile p = ctx.profiles.create(name);
                    select(p.id());
                }));
    }

    private void renameSelected() {
        Profile p = selected();
        if (p == null) {
            return;
        }
        Ui.askText(main.scene(), i18n.t("profiles.rename"), i18n.t("profiles.askName"), p.name())
                .ifPresent(name -> run(() -> ctx.profiles.rename(p.id(), name)));
    }

    private void duplicateSelected() {
        Profile p = selected();
        if (p == null) {
            return;
        }
        Ui.askText(main.scene(), i18n.t("profiles.duplicate"), i18n.t("profiles.askName"),
                        i18n.t("profiles.copyName", p.name()))
                .ifPresent(name -> run(() -> {
                    Profile copy = ctx.profiles.duplicate(p.id(), name);
                    select(copy.id());
                }));
    }

    private void deleteSelected() {
        Profile p = selected();
        if (p == null) {
            return;
        }
        if (ctx.profiles.profiles().size() <= 1) {
            Ui.error(main.scene(), i18n.t("profiles.delete"), i18n.t("profiles.lastOne"));
            return;
        }
        boolean ok = Ui.confirm(main.scene(), i18n, i18n.t("profiles.deleteTitle", p.name()),
                i18n.t("profiles.deleteText"), i18n.t("profiles.delete"));
        if (ok) {
            run(() -> ctx.profiles.delete(p.id()));
        }
    }

    private void exportSelected() {
        Profile p = selected();
        if (p == null) {
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle(i18n.t("profiles.export"));
        fc.setInitialFileName(p.id() + ".json");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", "*.json"));
        File f = fc.showSaveDialog(main.scene().getWindow());
        if (f != null) {
            run(() -> {
                ctx.profiles.export(p.id(), f.toPath());
                main.setStatus(i18n.t("profiles.exported", f.getName()), "status-ok");
            });
        }
    }

    private void importProfile() {
        FileChooser fc = new FileChooser();
        fc.setTitle(i18n.t("profiles.import"));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", "*.json"));
        File f = fc.showOpenDialog(main.scene().getWindow());
        if (f == null) {
            return;
        }
        ProfileManager.ImportPreview preview;
        try {
            preview = ctx.profiles.prepareImport(f.toPath());
        } catch (ProfileFormatException e) {
            String detail = e.issues().isEmpty() ? i18n.t(e.messageKey(), "")
                    : e.issues().stream().map(i -> i.field() + ": " + i18n.issue(i)).collect(Collectors.joining("\n"));
            Ui.error(main.scene(), i18n.t("profiles.importFailed"), detail);
            return;
        } catch (IOException e) {
            Ui.error(main.scene(), i18n.t("profiles.importFailed"), i18n.t("error.io", e.getMessage()));
            return;
        }
        if (reviewImport(preview)) {
            run(() -> {
                Profile p = ctx.profiles.commitImport(preview);
                select(p.id());
                main.setStatus(i18n.t("profiles.imported", p.name()), "status-ok");
            });
        }
    }

    /** Mostra todas as ações do perfil importado. Nada é executado nem ativado. */
    private boolean reviewImport(ProfileManager.ImportPreview preview) {
        Profile p = preview.profile();
        Dialog<ButtonType> d = new Dialog<>();
        Ui.style(d, main.scene());
        d.setTitle(i18n.t("review.title"));
        d.setHeaderText(i18n.t("review.header", p.name()));

        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(8);
        int r = 0;
        for (ControlId c : ControlId.values()) {
            Binding b = p.binding(c);
            Label control = new Label(main.controlName(c));
            control.getStyleClass().add("field-label");
            Label type = new Label(b.isNone() ? i18n.t("summary.none") : i18n.action(b.type())
                    + (b.label() == null ? "" : "  (" + b.label() + ")"));
            Label detail = new Label(Ui.detail(i18n, b));
            detail.getStyleClass().add("mono");
            detail.setWrapText(true);
            detail.setMaxWidth(420);
            g.addRow(r++, control, type, detail);
        }
        VBox content = new VBox(12, Ui.muted(i18n.t("review.warning")));
        if (preview.idChanged()) {
            content.getChildren().add(Ui.muted(i18n.t("review.idChanged", preview.originalId(), p.id())));
        }
        ScrollPane sp = new ScrollPane(g);
        sp.setFitToWidth(true);
        sp.setPrefViewportHeight(320);
        content.getChildren().add(sp);
        content.setPrefWidth(720);
        d.getDialogPane().setContent(content);
        ButtonType add = new ButtonType(i18n.t("review.add"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(i18n.t("common.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().setAll(add, cancel);
        return d.showAndWait().filter(b -> b == add).isPresent();
    }

    private void select(String id) {
        list.getItems().stream().filter(p -> p.id().equals(id)).findFirst()
                .ifPresent(p -> list.getSelectionModel().select(p));
    }

    @FunctionalInterface
    private interface Op {
        void run() throws Exception;
    }

    private void run(Op op) {
        try {
            op.run();
        } catch (ProfileFormatException e) {
            String detail = e.issues().isEmpty() ? i18n.t(e.messageKey(), "")
                    : e.issues().stream().map(i18n::issue).distinct().collect(Collectors.joining("\n"));
            Ui.error(main.scene(), i18n.t("profiles.opFailed"), detail);
        } catch (IllegalStateException e) {
            Ui.error(main.scene(), i18n.t("profiles.opFailed"), i18n.t(e.getMessage()));
        } catch (Exception e) {
            Ui.error(main.scene(), i18n.t("profiles.opFailed"), i18n.t("error.io", String.valueOf(e.getMessage())));
        }
    }
}

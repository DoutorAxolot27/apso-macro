package com.apso.macro.ui;

import com.apso.macro.platform.InstalledApps;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Lista os apps do menu Iniciar e da Área de Trabalho, com busca, para escolher pelo nome. */
final class AppPicker {

    /** Lista lida uma vez por execução do app (ler os atalhos leva alguns segundos). */
    private static volatile List<InstalledApps.App> cache;

    private AppPicker() {
    }

    static Optional<InstalledApps.App> show(Scene owner, I18n i18n) {
        Dialog<InstalledApps.App> d = new Dialog<>();
        Ui.style(d, owner);
        d.setTitle(i18n.t("apps.title"));
        d.setHeaderText(i18n.t("apps.header"));

        var all = FXCollections.<InstalledApps.App>observableArrayList();
        FilteredList<InstalledApps.App> shown = new FilteredList<>(all, a -> true);
        TextField search = new TextField();
        search.setPromptText(i18n.t("apps.search"));
        ListView<InstalledApps.App> list = new ListView<>(shown);
        list.setPrefSize(460, 380);
        Label loading = Ui.muted(i18n.t("apps.loading"));
        list.setPlaceholder(loading);
        list.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(InstalledApps.App item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    return;
                }
                setText(item.name() + (item.source().equals("desktop") ? "   · " + i18n.t("apps.desktop") : ""));
            }
        });
        search.textProperty().addListener((o, a, b) -> {
            String q = b == null ? "" : b.strip().toLowerCase(Locale.ROOT);
            shown.setPredicate(app -> q.isEmpty() || app.name().toLowerCase(Locale.ROOT).contains(q));
            if (!shown.isEmpty()) {
                list.getSelectionModel().selectFirst();
            }
        });
        Label hint = Ui.muted(i18n.t("apps.hint"));
        hint.setWrapText(true);
        hint.setMaxWidth(460);
        d.getDialogPane().setContent(new VBox(8, search, list, hint));

        ButtonType ok = new ButtonType(i18n.t("apps.choose"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(i18n.t("common.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().setAll(ok, cancel);
        var okButton = d.getDialogPane().lookupButton(ok);
        okButton.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        list.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && list.getSelectionModel().getSelectedItem() != null) {
                d.setResult(list.getSelectionModel().getSelectedItem());
                d.close();
            }
        });
        d.setResultConverter(bt -> bt == ok ? list.getSelectionModel().getSelectedItem() : null);

        List<InstalledApps.App> cached = cache;
        if (cached != null) {
            all.setAll(cached);
        } else {
            Ui.background("scan-apps", () -> {
                List<InstalledApps.App> found = InstalledApps.scan();
                cache = found;
                Platform.runLater(() -> {
                    all.setAll(found);
                    if (found.isEmpty()) {
                        loading.setText(i18n.t("apps.none"));
                    }
                });
            });
        }
        Platform.runLater(search::requestFocus);
        return d.showAndWait();
    }
}

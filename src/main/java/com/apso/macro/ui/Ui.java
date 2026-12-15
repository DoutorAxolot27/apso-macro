package com.apso.macro.ui;

import com.apso.macro.action.Binding;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileManager;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.net.URI;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;

/** Pequenos utilitários de interface: diálogos com o tema do app e textos de resumo. */
public final class Ui {

    private Ui() {
    }

    public static <T> Dialog<T> style(Dialog<T> dialog, Scene owner) {
        if (owner != null) {
            dialog.initOwner(owner.getWindow());
            dialog.getDialogPane().getStylesheets().setAll(owner.getStylesheets());
        }
        dialog.getDialogPane().getStyleClass().add("apso-dialog");
        return dialog;
    }

    public static Optional<String> askText(Scene owner, String title, String header, String initial) {
        TextInputDialog d = new TextInputDialog(initial == null ? "" : initial);
        style(d, owner);
        d.setTitle(title);
        d.setHeaderText(header);
        d.setGraphic(null);
        return d.showAndWait().map(String::strip).filter(s -> !s.isEmpty());
    }

    public static boolean confirm(Scene owner, I18n i18n, String title, String text, String okLabel) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        style(a, owner);
        a.setTitle(title);
        a.setHeaderText(title);
        a.setContentText(text);
        a.setGraphic(null);
        ButtonType ok = new ButtonType(okLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(i18n.t("common.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        a.getButtonTypes().setAll(ok, cancel);
        return a.showAndWait().filter(b -> b == ok).isPresent();
    }

    public static void error(Scene owner, String title, String text) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        style(a, owner);
        a.setTitle(title);
        a.setHeaderText(title);
        a.setContentText(text);
        a.setGraphic(null);
        a.showAndWait();
    }

    public static void info(Scene owner, String title, String text) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        style(a, owner);
        a.setTitle(title);
        a.setHeaderText(title);
        a.setContentText(text);
        a.setGraphic(null);
        a.showAndWait();
    }

    public static Label title(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("view-title");
        return l;
    }

    public static Label section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-title");
        return l;
    }

    public static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        l.setWrapText(true);
        return l;
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    public static Node withClass(Node node, String... classes) {
        node.getStyleClass().addAll(classes);
        return node;
    }

    /** Texto curto para mostrar na tecla. */
    /** Cor JavaFX em "#RRGGBB". */
    public static String hex(javafx.scene.paint.Color c) {
        return String.format(java.util.Locale.ROOT, "#%02X%02X%02X",
                (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255));
    }

    public static String summary(I18n i18n, Binding b, ProfileManager profiles) {
        if (b == null || b.isNone()) {
            return i18n.t("summary.none");
        }
        if (b.label() != null && !b.label().isBlank()) {
            return b.label();
        }
        return switch (b.type()) {
            case OPEN_APP, OPEN_PATH -> fileName(b.path());
            case OPEN_URL -> host(b.url());
            case SEND_SHORTCUT -> String.valueOf(b.keys());
            case SWITCH_PROFILE -> "→ " + profiles.find(b.target()).map(Profile::name).orElse(String.valueOf(b.target()));
            case TYPE_TEXT -> shortText(b.text());
            case SEQUENCE -> i18n.t("summary.sequence", b.stepsOrEmpty().size());
            case DISPLAY_RESOLUTION -> String.valueOf(b.display());
            default -> i18n.action(b.type());
        };
    }

    /** Descrição completa, usada na revisão de importação. */
    public static String detail(I18n i18n, Binding b) {
        if (b == null || b.isNone()) {
            return "";
        }
        return switch (b.type()) {
            case OPEN_APP -> b.path() + (b.argsOrEmpty().isEmpty() ? ""
                    : "\n" + i18n.t("review.args", String.join("  |  ", b.argsOrEmpty())));
            case OPEN_PATH -> String.valueOf(b.path());
            case OPEN_URL -> String.valueOf(b.url());
            case SEND_SHORTCUT -> String.valueOf(b.keys());
            case SWITCH_PROFILE -> i18n.t("review.target", String.valueOf(b.target()));
            case TYPE_TEXT -> String.valueOf(b.text());
            case DISPLAY_RESOLUTION -> String.valueOf(b.display());
            case SEQUENCE -> {
                StringBuilder sb = new StringBuilder();
                var steps = b.stepsOrEmpty();
                if (b.gapOrZero() > 0) {
                    sb.append(i18n.t("review.gap", b.gapOrZero() / 1000.0)).append("\n");
                }
                for (int i = 0; i < steps.size(); i++) {
                    sb.append(i == 0 ? "" : "\n").append(i + 1).append(". ").append(stepText(i18n, steps.get(i)));
                }
                yield sb.toString();
            }
            default -> "";
        };
    }

    /** Uma linha descrevendo um passo de sequência: "Abrir site: emgngroup.com". */
    public static String stepText(I18n i18n, Binding step) {
        if (step == null || step.type() == null) {
            return "?";
        }
        String name = i18n.action(step.type());
        String value = switch (step.type()) {
            case WAIT -> i18n.t("summary.waitMs", step.waitMs() == null ? 0 : step.waitMs());
            case OPEN_APP, OPEN_PATH -> fileName(step.path());
            case OPEN_URL -> host(step.url());
            case SEND_SHORTCUT -> String.valueOf(step.keys());
            case TYPE_TEXT -> shortText(step.text());
            case DISPLAY_RESOLUTION -> String.valueOf(step.display());
            default -> "";
        };
        return value.isEmpty() ? name : name + ": " + value;
    }

    static String shortText(String text) {
        if (text == null) {
            return "";
        }
        String one = text.replaceAll("\\s+", " ").strip();
        return one.length() <= 24 ? "\u201C" + one + "\u201D" : "\u201C" + one.substring(0, 23) + "\u2026\u201D";
    }

    static String fileName(String path) {
        if (path == null || path.isBlank()) {
            return "?";
        }
        try {
            Path p = Path.of(path).getFileName();
            return p == null ? path : p.toString();
        } catch (InvalidPathException e) {
            return path;
        }
    }

    static String host(String url) {
        if (url == null) {
            return "?";
        }
        try {
            String h = URI.create(url.strip()).getHost();
            return h == null ? url : h.replaceFirst("^www\\.", "");
        } catch (IllegalArgumentException e) {
            return url;
        }
    }

    /** Roda fora da thread JavaFX. */
    public static void background(String name, Runnable task) {
        Thread t = new Thread(task, name);
        t.setDaemon(true);
        t.start();
    }
}

package com.isp.ui.components;

import com.isp.ui.App;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.StageStyle;
import org.kordamp.ikonli.Ikon;

/** Boîtes de dialogue de confirmation et d'information, au style de l'application. */
public final class Dialogs {

    private Dialogs() {
    }

    /** Prépare un dialogue modal, sans décoration système, au thème courant. */
    public static <R> Dialog<R> base(Dialog<R> d) {
        d.initOwner(App.stage());
        d.initModality(Modality.WINDOW_MODAL);
        d.initStyle(StageStyle.TRANSPARENT);
        DialogPane pane = d.getDialogPane();
        App.applyTheme(pane);
        pane.getStyleClass().add("app-dialog");
        d.setOnShown(e -> pane.getScene().setFill(null));
        return d;
    }

    /** En-tête standard : icône teintée + titre + sous-titre. */
    public static HBox header(Ikon icon, String title, String subtitle, String tone) {
        StackPane bubble = new StackPane(Icons.of(icon, 22));
        bubble.getStyleClass().addAll("icon-bubble", "tone-" + tone);
        Label t = new Label(title);
        t.getStyleClass().add("dialog-title");
        VBox texts = new VBox(2, t);
        if (subtitle != null && !subtitle.isBlank()) {
            Label s = new Label(subtitle);
            s.getStyleClass().add("dialog-subtitle");
            s.setWrapText(true);
            texts.getChildren().add(s);
        }
        HBox h = new HBox(14, bubble, texts);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("dialog-header");
        return h;
    }

    public static boolean confirm(String title, String message, String confirmText, boolean danger) {
        Dialog<ButtonType> d = base(new Dialog<>());
        DialogPane pane = d.getDialogPane();
        Label msg = new Label(message);
        msg.setWrapText(true);
        msg.getStyleClass().add("dialog-message");
        VBox content = new VBox(18, header(danger ? Icons.WARNING : Icons.INFO, title, null, danger ? "danger" : "primary"), msg);
        content.setPrefWidth(440);
        pane.setContent(content);
        ButtonType ok = new ButtonType(confirmText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
        pane.getButtonTypes().addAll(cancel, ok);
        Button okBtn = (Button) pane.lookupButton(ok);
        okBtn.getStyleClass().add(danger ? "btn-danger" : "btn-primary");
        ((Button) pane.lookupButton(cancel)).getStyleClass().add("btn-ghost");
        return d.showAndWait().filter(b -> b == ok).isPresent();
    }

    public static void info(String title, String message) {
        Dialog<ButtonType> d = base(new Dialog<>());
        DialogPane pane = d.getDialogPane();
        Label msg = new Label(message);
        msg.setWrapText(true);
        msg.getStyleClass().add("dialog-message");
        VBox content = new VBox(18, header(Icons.INFO, title, null, "primary"), msg);
        content.setPrefWidth(460);
        pane.setContent(content);
        ButtonType ok = new ButtonType("Fermer", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().add(ok);
        ((Button) pane.lookupButton(ok)).getStyleClass().add("btn-primary");
        d.showAndWait();
    }
}

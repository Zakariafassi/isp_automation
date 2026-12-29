package com.isp.ui.components;

import com.isp.ui.App;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;

/** Notifications éphémères affichées en haut à droite de la fenêtre. */
public final class Toast {

    private Toast() {
    }

    public static void success(String message) {
        show(message, "toast-success", Icons.SUCCESS, 3500);
    }

    public static void info(String message) {
        show(message, "toast-info", Icons.INFO, 4000);
    }

    public static void warning(String message) {
        show(message, "toast-warning", Icons.WARNING, 5000);
    }

    public static void error(String message) {
        show(message, "toast-error", Icons.ERROR, 6500);
    }

    private static void show(String message, String style, Ikon icon, int millis) {
        Pane layer = App.toastLayer();
        if (layer == null) {
            return;
        }
        Label text = new Label(message);
        text.setWrapText(true);
        text.getStyleClass().add("toast-text");
        HBox.setHgrow(text, Priority.ALWAYS);

        Button close = new Button();
        close.setGraphic(Icons.of(Icons.CLOSE, 14));
        close.getStyleClass().addAll("icon-button", "toast-close");

        HBox box = new HBox(10, Icons.of(icon, 20, "toast-icon"), text, close);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().addAll("toast", style);
        box.setMaxWidth(380);
        box.setMinWidth(300);
        box.setOpacity(0);
        box.setTranslateX(40);
        layer.getChildren().add(0, box);

        FadeTransition fadeIn = new FadeTransition(Duration.millis(220), box);
        fadeIn.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(220), box);
        slide.setToX(0);
        new ParallelTransition(fadeIn, slide).play();

        Runnable dismiss = () -> {
            FadeTransition out = new FadeTransition(Duration.millis(200), box);
            out.setToValue(0);
            out.setOnFinished(e -> layer.getChildren().remove(box));
            out.play();
        };
        close.setOnAction(e -> dismiss.run());
        PauseTransition wait = new PauseTransition(Duration.millis(millis));
        wait.setOnFinished(e -> dismiss.run());
        wait.play();
    }
}

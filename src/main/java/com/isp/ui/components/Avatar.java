package com.isp.ui.components;

import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

/** Pastille ronde avec les initiales ; la teinte est dérivée du nom (stable). */
public final class Avatar {

    private static final int TONES = 6;

    private Avatar() {
    }

    public static StackPane of(String name, double size) {
        Label l = new Label(Fmt.initials(name));
        l.getStyleClass().add("avatar-text");
        l.setStyle("-fx-font-size: " + Math.round(size * 0.38) + "px;");
        StackPane p = new StackPane(l);
        p.getStyleClass().addAll("avatar", "avatar-" + (Math.abs(name == null ? 0 : name.hashCode()) % TONES));
        p.setMinSize(size, size);
        p.setPrefSize(size, size);
        p.setMaxSize(size, size);
        return p;
    }

    /** Pile d'avatars qui se chevauchent (au plus {@code max}), suivie du nombre restant. */
    public static javafx.scene.layout.HBox stack(java.util.List<String> names, double size, int max) {
        javafx.scene.layout.HBox h = new javafx.scene.layout.HBox(-size * 0.28);
        h.getStyleClass().add("avatar-stack");
        h.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        names.stream().limit(max).forEach(n -> h.getChildren().add(of(n, size)));
        if (names.size() > max) {
            Label more = new Label("+" + (names.size() - max));
            more.getStyleClass().add("avatar-text");
            more.setStyle("-fx-font-size: " + Math.round(size * 0.34) + "px;");
            StackPane p = new StackPane(more);
            p.getStyleClass().addAll("avatar", "avatar-1");
            p.setMinSize(size, size);
            p.setMaxSize(size, size);
            h.getChildren().add(p);
        }
        return h;
    }
}

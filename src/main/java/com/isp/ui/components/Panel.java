package com.isp.ui.components;

import com.isp.ui.App;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;

/** Panneau de contenu : en-tête (icône, titre, sous-titre, action) et corps libre. */
public class Panel extends VBox {

    private final HBox header = new HBox(12);
    private final VBox titles = new VBox(2);
    private final HBox right = new HBox(8);
    private final Label title = new Label();

    public Panel(String title, String subtitle) {
        getStyleClass().add("panel");
        setSpacing(16);
        this.title.setText(title);
        this.title.getStyleClass().add("panel-title");
        titles.getChildren().add(this.title);
        if (subtitle != null && !subtitle.isBlank()) {
            Label s = new Label(subtitle);
            s.getStyleClass().add("panel-sub");
            s.setWrapText(true);
            titles.getChildren().add(s);
        }
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        right.setAlignment(Pos.CENTER_RIGHT);
        right.setMinWidth(Region.USE_PREF_SIZE);
        titles.setMinWidth(0);
        header.getChildren().addAll(titles, spacer, right);
        header.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(header);
        setMaxHeight(Double.MAX_VALUE);
    }

    public Panel icon(Ikon icon) {
        StackPane b = new StackPane(Icons.of(icon, 16));
        b.getStyleClass().add("panel-icon");
        header.getChildren().add(0, b);
        return this;
    }

    public Panel headerNode(Node n) {
        right.getChildren().add(n);
        return this;
    }

    /** Lien de navigation vers une page de l'application. */
    public Panel link(String text, String pageKey) {
        if (App.stage() != null) {
            Button link = new Button(text, Icons.of(Icons.NEXT, 16));
            link.setContentDisplay(ContentDisplay.RIGHT);
            link.getStyleClass().add("btn-link");
            link.setOnAction(e -> App.navigate(pageKey));
            right.getChildren().add(link);
        }
        return this;
    }

    public Panel body(Node... nodes) {
        getChildren().addAll(nodes);
        for (Node n : nodes) {
            VBox.setVgrow(n, Priority.SOMETIMES);
        }
        return this;
    }

    public Panel hideHeader() {
        getChildren().remove(header);
        return this;
    }

    public Panel style(String... classes) {
        getStyleClass().addAll(classes);
        return this;
    }
}

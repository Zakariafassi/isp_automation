package com.isp.ui;

import com.isp.ui.components.Icons;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;

/** Base des pages : en-tête (rubrique, titre, sous-titre, actions) et contenu défilant. */
public abstract class Page extends ScrollPane {

    protected final VBox content = new VBox(20);
    private final HBox headerActions = new HBox(10);
    private final Label subtitleLabel = new Label();
    private final Label eyebrow = new Label();
    private final HBox header;

    protected Page(String title, String subtitle) {
        getStyleClass().add("page");
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);

        Label t = new Label(title);
        t.getStyleClass().add("page-title");
        subtitleLabel.setText(subtitle);
        subtitleLabel.getStyleClass().add("page-subtitle");
        subtitleLabel.setWrapText(true);
        eyebrow.getStyleClass().add("eyebrow");
        eyebrow.setManaged(false);
        eyebrow.setVisible(false);
        VBox titles = new VBox(2, eyebrow, t, subtitleLabel);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        headerActions.setAlignment(Pos.CENTER_RIGHT);
        headerActions.setMinWidth(Region.USE_PREF_SIZE);
        header = new HBox(16, titles, spacer, headerActions);
        header.setAlignment(Pos.BOTTOM_LEFT);
        header.getStyleClass().add("page-header");

        content.getStyleClass().add("page-content");
        content.getChildren().add(header);
        setContent(content);
    }

    /** Rubrique affichée au-dessus du titre (fixée par la navigation). */
    public void setEyebrow(String text) {
        eyebrow.setText(text == null ? "" : text.toUpperCase(java.util.Locale.FRANCE));
        boolean show = text != null && !text.isBlank();
        eyebrow.setVisible(show);
        eyebrow.setManaged(show);
    }

    protected Button headerAction(String text, Ikon icon, boolean primary, Runnable action) {
        Button b = new Button(text, Icons.of(icon, 17));
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.getStyleClass().add(primary ? "btn-primary" : "btn-secondary");
        b.setOnAction(e -> action.run());
        headerActions.getChildren().add(b);
        return b;
    }

    protected void headerNode(Node n) {
        if (n instanceof Region r) {
            r.setMaxHeight(Region.USE_PREF_SIZE);
        }
        headerActions.getChildren().add(0, n);
    }

    /** Masque l'en-tête standard (pages qui ouvrent sur un bandeau). */
    protected void hideHeader() {
        header.setVisible(false);
        header.setManaged(false);
    }

    protected void setSubtitle(String s) {
        subtitleLabel.setText(s);
    }

    /** Recharge les données depuis la base. */
    public abstract void refresh();
}

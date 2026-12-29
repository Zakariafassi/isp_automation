package com.isp.ui;

import com.isp.db.DatabaseConfig;
import com.isp.db.DatabaseStartupException;
import com.isp.ui.components.Icons;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Paramètres avancés de connexion, accessibles uniquement depuis l'écran d'erreur de démarrage
 * (la base étant indisponible, aucun compte applicatif ne peut encore être vérifié).
 * Une fois connecté, l'administrateur dispose de la page « Base de données ».
 */
public class DatabaseSettingsView extends StackPane {

    public DatabaseSettingsView(DatabaseStartupException from, DatabaseConfig current) {
        getStyleClass().add("setup-view");

        StackPane bubble = new StackPane(Icons.of(Icons.DATABASE, 26));
        bubble.getStyleClass().addAll("icon-bubble", "icon-bubble-lg", "tone-primary");
        Label title = new Label("Paramètres avancés de la base de données");
        title.getStyleClass().add("setup-title");
        Label sub = new Label("Réservé à l'administrateur. Indiquez le compte de votre serveur MySQL local : "
                + "la base est utilisée si elle existe, sinon elle est créée avec ses tables. "
                + "Ces paramètres sont mémorisés et ne seront plus demandés.");
        sub.getStyleClass().add("setup-subtitle");
        sub.setWrapText(true);

        Button back = new Button("Retour", Icons.of(Icons.PREV, 18));
        back.getStyleClass().add("btn-ghost");
        back.setOnAction(e -> {
            if (from != null) {
                App.showConnectionError(from, current);
            } else {
                App.boot();
            }
        });
        DatabaseSettingsForm form = new DatabaseSettingsForm(current, back);
        form.setOnSaved(App::boot);

        VBox card = new VBox(22, new VBox(14, bubble, title, sub), form);
        card.getStyleClass().addAll("card", "setup-card");
        card.setMaxWidth(640);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        ScrollPane scroll = new ScrollPane(new StackPane(card));
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        getChildren().add(scroll);
        setAlignment(Pos.CENTER);
    }
}

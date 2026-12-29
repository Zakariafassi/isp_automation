package com.isp.ui;

import com.isp.db.DatabaseConfig;
import com.isp.db.DatabaseStartupException;
import com.isp.db.DatabaseStartupException.Kind;
import com.isp.db.MySqlService;
import com.isp.ui.components.Async;
import com.isp.ui.components.Icons;
import com.isp.ui.components.Toast;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Écran affiché quand la base de données n'est pas disponible au démarrage :
 * explique la cause et la marche à suivre (démarrer le service MySQL, identifiants...).
 */
public class ConnectionErrorView extends StackPane {

    private final DatabaseStartupException error;
    private final DatabaseConfig config;
    private final VBox steps = new VBox(10);
    private final Label serviceLine = new Label();
    private final Button startService = new Button("Démarrer le service MySQL", Icons.of(Icons.PLAY, 18));
    private final Button retry = new Button("Réessayer", Icons.of(Icons.REFRESH, 18));

    public ConnectionErrorView(DatabaseStartupException error, DatabaseConfig config) {
        this.error = error;
        this.config = config;
        getStyleClass().add("setup-view");

        boolean firstRun = error.kind() == Kind.ACCESS_DENIED && !DatabaseConfig.fileExists() && !config.hasExternalSettings();

        StackPane bubble = new StackPane(Icons.of(icon(firstRun), 26));
        bubble.getStyleClass().addAll("icon-bubble", "icon-bubble-lg", firstRun ? "tone-primary" : "tone-danger");
        Label title = new Label(title(firstRun));
        title.getStyleClass().add("setup-title");
        title.setWrapText(true);
        Label sub = new Label(firstRun
                ? "L'application utilise votre serveur MySQL local (" + config.describe() + "). "
                + "Un administrateur doit indiquer une seule fois le compte MySQL à utiliser ; il sera mémorisé pour les démarrages suivants."
                : error.getMessage());
        sub.getStyleClass().add("setup-subtitle");
        sub.setWrapText(true);
        VBox head = new VBox(14, bubble, title, sub);

        Label howTo = new Label("Comment résoudre le problème");
        howTo.getStyleClass().add("form-label");
        buildSteps(firstRun);

        serviceLine.getStyleClass().add("notice-box");
        serviceLine.setWrapText(true);
        serviceLine.setMaxWidth(Double.MAX_VALUE);
        serviceLine.setVisible(false);
        serviceLine.setManaged(false);

        Label details = new Label("Cible : " + config.describe() + "\n" + error.technicalDetail());
        details.getStyleClass().addAll("readonly-value", "muted-small");
        details.setWrapText(true);
        details.setMaxWidth(Double.MAX_VALUE);
        details.setVisible(false);
        details.setManaged(false);
        Hyperlink toggle = new Hyperlink("Afficher les détails techniques");
        toggle.getStyleClass().add("subtle-link");
        toggle.setOnAction(e -> {
            boolean show = !details.isVisible();
            details.setVisible(show);
            details.setManaged(show);
            toggle.setText(show ? "Masquer les détails techniques" : "Afficher les détails techniques");
        });

        Button settings = new Button("Paramètres avancés", Icons.of(Icons.DATABASE, 18));
        settings.getStyleClass().add(firstRun ? "btn-primary" : "btn-ghost");
        settings.setOnAction(e -> App.showDatabaseSettings(error, config));
        startService.getStyleClass().add("btn-secondary");
        startService.setVisible(false);
        startService.setManaged(false);
        retry.getStyleClass().add(firstRun ? "btn-secondary" : "btn-primary");
        retry.setDefaultButton(!firstRun);
        retry.setOnAction(e -> App.boot());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttons = firstRun ? new HBox(10, retry, spacer, settings) : new HBox(10, settings, spacer, startService, retry);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        for (Button b : new Button[]{settings, startService, retry}) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }

        VBox card = new VBox(20, head, new VBox(10, howTo, steps), serviceLine, new VBox(6, toggle, details), buttons);
        card.getStyleClass().addAll("card", "setup-card");
        card.setMaxWidth(680);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        ScrollPane scroll = new ScrollPane(new StackPane(card));
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.getStyleClass().add("transparent-scroll");
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        getChildren().add(scroll);
        setAlignment(Pos.CENTER);

        if (error.kind() == Kind.SERVER_UNREACHABLE && MySqlService.supported() && !config.hasCustomUrl()) {
            probeService();
        }
    }

    private Ikon icon(boolean firstRun) {
        if (firstRun) {
            return Icons.DATABASE;
        }
        return switch (error.kind()) {
            case SERVER_UNREACHABLE -> Icons.SERVER;
            case ACCESS_DENIED, INSUFFICIENT_PRIVILEGES -> Icons.LOCK;
            default -> Icons.ERROR;
        };
    }

    private String title(boolean firstRun) {
        if (firstRun) {
            return "Configuration initiale de la base de données";
        }
        return switch (error.kind()) {
            case SERVER_UNREACHABLE -> "Le serveur MySQL est inaccessible";
            case ACCESS_DENIED -> "Identifiants MySQL refusés";
            case INSUFFICIENT_PRIVILEGES -> "Droits MySQL insuffisants";
            case SCHEMA_TOO_NEW -> "Version de l'application trop ancienne";
            case SCHEMA_INVALID -> "Structure de la base incomplète";
            case DRIVER_MISSING -> "Pilote MySQL introuvable";
            default -> "La base de données n'a pas pu être ouverte";
        };
    }

    private void buildSteps(boolean firstRun) {
        List<String> list = new ArrayList<>();
        String service = "MySQL";
        switch (error.kind()) {
            case SERVER_UNREACHABLE -> {
                list.add("Vérifiez que le service MySQL est démarré : touche Windows + R, tapez « services.msc », "
                        + "recherchez le service « " + service + "… », clic droit puis « Démarrer ».");
                list.add("Ou, dans un terminal ouvert en tant qu'administrateur : net start <nom du service MySQL>.");
                list.add("Vérifiez que MySQL écoute bien sur " + config.getHost() + ":" + config.getPort()
                        + " (port 3306 par défaut), puis cliquez sur « Réessayer ».");
            }
            case ACCESS_DENIED -> {
                if (firstRun) {
                    list.add("Cliquez sur « Paramètres avancés » et saisissez le compte MySQL (par exemple root, "
                            + "ou un compte dédié à l'application) et son mot de passe.");
                    list.add("La base « " + config.getDatabase() + " » et ses tables sont utilisées si elles existent, "
                            + "sinon elles sont créées automatiquement. Aucune donnée existante n'est supprimée.");
                    list.add("Les démarrages suivants se connectent automatiquement, sans cette étape.");
                } else {
                    list.add("Le mot de passe du compte MySQL « " + config.getUser() + " » a peut-être changé.");
                    list.add("Un administrateur peut corriger le compte dans « Paramètres avancés », ou via les variables "
                            + "d'environnement ISP_DB_USER et ISP_DB_PASSWORD.");
                }
            }
            case INSUFFICIENT_PRIVILEGES -> {
                list.add("Connectez-vous à MySQL avec un compte administrateur (root) et exécutez :");
                list.add("GRANT ALL PRIVILEGES ON `" + config.getDatabase() + "`.* TO '" + config.getUser() + "'@'localhost';");
                list.add("Puis cliquez sur « Réessayer ».");
            }
            case SCHEMA_TOO_NEW -> list.add("Installez la dernière version de ISP Automation System. "
                    + "Les données n'ont pas été modifiées.");
            case SCHEMA_INVALID -> {
                list.add("Une ou plusieurs tables ont été supprimées ou renommées manuellement.");
                list.add("Restaurez la base depuis une sauvegarde, ou contactez l'administrateur. "
                        + "L'application ne recrée pas les tables d'une base déjà initialisée.");
            }
            default -> {
                list.add("Consultez les détails techniques ci-dessous.");
                list.add("Corrigez la configuration dans « Paramètres avancés » si nécessaire, puis cliquez sur « Réessayer ».");
            }
        }
        steps.getChildren().clear();
        int n = 1;
        for (String s : list) {
            Label num = new Label(String.valueOf(n++));
            num.getStyleClass().add("nav-counter");
            num.setMinWidth(Region.USE_PREF_SIZE);
            Label text = new Label(s);
            text.setWrapText(true);
            if (s.startsWith("GRANT") || s.startsWith("net start")) {
                text.getStyleClass().add("readonly-value");
                text.setStyle("-fx-font-family: 'Consolas';");
            }
            HBox.setHgrow(text, Priority.ALWAYS);
            HBox row = new HBox(10, num, text);
            row.setAlignment(Pos.TOP_LEFT);
            steps.getChildren().add(row);
        }
    }

    /** Détecte le service Windows MySQL en tâche de fond pour personnaliser les instructions. */
    private void probeService() {
        Thread t = new Thread(() -> {
            Optional<MySqlService.Info> info = MySqlService.primary();
            Platform.runLater(() -> showService(info));
        }, "mysql-service-probe");
        t.setDaemon(true);
        t.start();
    }

    private void showService(Optional<MySqlService.Info> info) {
        if (info.isEmpty()) {
            serviceLine.setText("Aucun service Windows « MySQL… » n'a été trouvé sur cet ordinateur. "
                    + "Si MySQL est installé autrement (XAMPP, WAMP, conteneur...), démarrez-le depuis son outil.");
            serviceLine.setGraphic(Icons.of(Icons.INFO, 16));
            serviceLine.setVisible(true);
            serviceLine.setManaged(true);
            return;
        }
        MySqlService.Info s = info.get();
        String cmd = MySqlService.startCommand(s.name());
        serviceLine.setText("Service détecté : « " + s.name() + " » — " + s.statusLabel() + "."
                + (s.running() ? " Le service fonctionne : vérifiez l'hôte et le port dans « Paramètres avancés »."
                : " Commande (terminal administrateur) : " + cmd));
        serviceLine.setGraphic(Icons.of(s.running() ? Icons.INFO : Icons.WARNING, 16));
        serviceLine.setVisible(true);
        serviceLine.setManaged(true);
        if (!s.running()) {
            Hyperlink copy = new Hyperlink("Copier la commande");
            copy.getStyleClass().add("subtle-link");
            copy.setOnAction(e -> {
                ClipboardContent cc = new ClipboardContent();
                cc.putString(cmd);
                Clipboard.getSystemClipboard().setContent(cc);
                Toast.success("Commande copiée : " + cmd);
            });
            int idx = getCardChildren().indexOf(serviceLine);
            if (idx >= 0) {
                getCardChildren().add(idx + 1, copy);
            }
            startService.setVisible(true);
            startService.setManaged(true);
            startService.setOnAction(e -> startService(s.name()));
        }
    }

    private javafx.collections.ObservableList<javafx.scene.Node> getCardChildren() {
        ScrollPane scroll = (ScrollPane) getChildren().get(0);
        StackPane wrap = (StackPane) scroll.getContent();
        return ((VBox) wrap.getChildren().get(0)).getChildren();
    }

    private void startService(String name) {
        ProgressIndicator pi = new ProgressIndicator();
        pi.setPrefSize(16, 16);
        pi.getStyleClass().add("button-spinner");
        startService.setGraphic(pi);
        startService.setDisable(true);
        retry.setDisable(true);
        Async.exec(() -> MySqlService.startElevated(name), () -> {
            Toast.success("Service « " + name + " » démarré. Connexion en cours...");
            App.boot();
        }, t -> {
            startService.setGraphic(Icons.of(Icons.PLAY, 18));
            startService.setDisable(false);
            retry.setDisable(false);
            Toast.error(t.getMessage());
        });
    }
}

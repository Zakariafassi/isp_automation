package com.isp.ui;

import com.isp.db.Database;
import com.isp.db.DatabaseBootstrap;
import com.isp.db.DatabaseConfig;
import com.isp.db.DatabaseStartupException;
import com.isp.security.Session;
import com.isp.service.AuthService;
import com.isp.ui.components.Async;
import com.isp.ui.components.Icons;
import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;

/** Point d'entrée de l'interface : fenêtre, thème, navigation entre les écrans principaux. */
public final class App {

    public static final String NAME = "ISP Automation System";

    private static Stage stage;
    private static Scene scene;
    private static final StackPane viewHolder = new StackPane();
    private static final VBox toastLayer = new VBox(10);
    private static MainLayout main;

    private App() {
    }

    public static void start(Stage s) {
        stage = s;
        toastLayer.setPickOnBounds(false);
        toastLayer.setAlignment(Pos.TOP_RIGHT);
        toastLayer.setPadding(new Insets(76, 24, 24, 24));
        toastLayer.setMaxWidth(Double.MAX_VALUE);
        StackPane root = new StackPane(viewHolder, toastLayer);
        StackPane.setAlignment(toastLayer, Pos.TOP_RIGHT);

        // Adapte la fenêtre à l'écran (mise à l'échelle Windows 125 %, 150 %...).
        javafx.geometry.Rectangle2D screen = javafx.stage.Screen.getPrimary().getVisualBounds();
        double w = Math.min(1440, screen.getWidth() - 40);
        double h = Math.min(900, screen.getHeight() - 40);
        scene = new Scene(root, w, h);
        applyTheme(scene);
        stage.setTitle(NAME);
        stage.setMinWidth(Math.min(1024, screen.getWidth()));
        stage.setMinHeight(Math.min(640, screen.getHeight()));
        if (screen.getWidth() < 1300 || screen.getHeight() < 800) {
            stage.setMaximized(true);
        }
        stage.getIcons().add(appIcon());
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            Async.shutdown();
            Database.close();
        });
        stage.show();
        boot();
    }

    /**
     * Connexion automatique, en arrière-plan, au serveur MySQL local : résolution de la configuration
     * (fichier + variables d'environnement), création de la base si besoin, migrations du schéma.
     * En cas d'échec, un écran explique la cause et la marche à suivre.
     */
    public static void boot() {
        main = null;
        Session.close();
        DatabaseConfig cfg = DatabaseConfig.resolve();
        setView(loading("Connexion au serveur MySQL (" + cfg.describe() + ")..."));
        Async.run(() -> {
            DatabaseBootstrap.Result result = DatabaseBootstrap.start(cfg);
            boolean adminCreated = new AuthService().ensureDefaultAdmin();
            return new Object[]{result, adminCreated};
        }, r -> {
            DatabaseBootstrap.Result result = (DatabaseBootstrap.Result) r[0];
            boolean adminCreated = (Boolean) r[1];
            System.out.println("[DB] Connecté à " + result.target() + " — " + result.serverVersion()
                    + " — schéma v" + result.schema().currentVersion()
                    + (result.databaseCreated() ? " (base créée)" : "")
                    + (result.schema().changed() ? " (migrations : " + result.schema().applied().size() + ")" : ""));
            StringBuilder notice = new StringBuilder();
            if (result.databaseCreated()) {
                notice.append("Base de données « ").append(cfg.getDatabase()).append(" » créée sur le serveur MySQL. ");
            }
            if (adminCreated) {
                notice.append(adminNotice());
            }
            showLogin(notice.length() == 0 ? null : notice.toString().trim());
        }, err -> {
            DatabaseStartupException e = DatabaseStartupException.classify(err, cfg);
            System.err.println("[DB] Échec de connexion (" + e.kind() + ") : " + e.getMessage() + "\n  " + e.technicalDetail());
            showConnectionError(e, cfg);
        });
    }

    public static String adminNotice() {
        return "Compte administrateur créé : " + AuthService.DEFAULT_ADMIN_EMAIL + " / " + AuthService.DEFAULT_ADMIN_PASSWORD
                + " — pensez à changer ce mot de passe.";
    }

    public static void showConnectionError(DatabaseStartupException error, DatabaseConfig cfg) {
        main = null;
        setView(new ConnectionErrorView(error, cfg));
    }

    /** Paramètres avancés hors session (base indisponible) : accessibles depuis l'écran d'erreur. */
    public static void showDatabaseSettings(DatabaseStartupException from, DatabaseConfig cfg) {
        main = null;
        setView(new DatabaseSettingsView(from, cfg));
    }

    public static void showLogin(String notice) {
        main = null;
        setView(new LoginView(notice));
    }

    public static void showMain() {
        main = new MainLayout();
        setView(main);
    }

    /** Navigation depuis n'importe quelle page (ex. carte du tableau de bord). */
    public static void navigate(String key) {
        if (main != null) {
            main.navigate(key);
        }
    }

    public static void refreshNavBadges() {
        if (main != null) {
            main.refreshBadges();
        }
    }

    private static void setView(Node view) {
        view.setOpacity(0);
        viewHolder.getChildren().setAll(view);
        FadeTransition ft = new FadeTransition(Duration.millis(260), view);
        ft.setToValue(1);
        ft.play();
    }

    public static Node loading(String text) {
        ProgressIndicator pi = new ProgressIndicator();
        pi.setPrefSize(42, 42);
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        VBox box = new VBox(16, pi, l);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("loading-screen");
        return box;
    }

    public static Stage stage() {
        return stage;
    }

    public static Pane toastLayer() {
        return toastLayer;
    }

    public static void applyTheme(Scene s) {
        s.getStylesheets().setAll(Theme.stylesheets());
    }

    public static void applyTheme(Parent p) {
        p.getStylesheets().setAll(Theme.stylesheets());
    }

    public static void toggleTheme() {
        Theme.toggle();
        applyTheme(scene);
    }

    /** Icône de fenêtre générée (dégradé + pictogramme réseau). */
    private static WritableImage appIcon() {
        Rectangle bg = new Rectangle(64, 64);
        bg.setArcWidth(18);
        bg.setArcHeight(18);
        bg.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#3B82F6")), new Stop(1, Color.web("#1E3A8A"))));
        var icon = Icons.of(Icons.LOGO, 40);
        icon.setIconColor(Color.WHITE);
        StackPane p = new StackPane(bg, icon);
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        new Scene(p, 64, 64, Color.TRANSPARENT);
        return p.snapshot(sp, null);
    }
}

package com.isp.ui;

import com.isp.db.DatabaseBootstrap;
import com.isp.db.DatabaseConfig;
import com.isp.db.DatabaseStartupException;
import com.isp.service.ValidationException;
import com.isp.ui.components.Async;
import com.isp.ui.components.Icons;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.BooleanSupplier;

/**
 * Formulaire des paramètres avancés MySQL (administrateur).
 * Teste la connexion, enregistre le fichier de configuration puis relance la connexion.
 * Les valeurs imposées par variables d'environnement sont affichées en lecture seule.
 */
public class DatabaseSettingsForm extends VBox {

    private final DatabaseConfig effective;
    private final TextField host = new TextField();
    private final TextField port = new TextField();
    private final TextField database = new TextField();
    private final TextField user = new TextField();
    private final PasswordField password = new PasswordField();
    private final Label status = new Label();
    private final Button test = new Button("Tester la connexion", Icons.of(Icons.PULSE, 18));
    private final Button save = new Button("Enregistrer et reconnecter", Icons.of(Icons.CHECK, 18));
    private BooleanSupplier confirmBeforeSave = () -> true;
    private Runnable onSaved = () -> { };

    public DatabaseSettingsForm(DatabaseConfig current, Node... leadingButtons) {
        super(18);
        this.effective = current.copy();
        host.setText(current.getHost());
        port.setText(String.valueOf(current.getPort()));
        database.setText(current.getDatabase());
        user.setText(current.getUser());
        // le mot de passe enregistré n'est jamais réaffiché : champ vide = inchangé
        password.setPromptText(current.getPassword().isEmpty() ? "Mot de passe MySQL" : "•••••• (inchangé si laissé vide)");
        lockIfExternal(host, "host");
        lockIfExternal(port, "port");
        lockIfExternal(database, "name");
        lockIfExternal(user, "user");
        lockIfExternal(password, "password");

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(14);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(70);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(30);
        grid.getColumnConstraints().addAll(c1, c2);
        grid.add(field("Serveur (hôte)", host), 0, 0);
        grid.add(field("Port", port), 1, 0);
        grid.add(field("Nom de la base", database), 0, 1, 2, 1);
        grid.add(field("Utilisateur MySQL", user), 0, 2, 2, 1);
        grid.add(field("Mot de passe", password), 0, 3, 2, 1);
        getChildren().add(grid);

        if (current.hasCustomUrl()) {
            getChildren().add(note("Une URL JDBC personnalisée est définie (" + current.getUrl()
                    + ") : elle remplace le serveur, le port et le nom de la base.", false));
        }
        if (current.hasExternalSettings()) {
            getChildren().add(note("Certaines valeurs sont imposées par des variables d'environnement ISP_DB_* "
                    + "ou des propriétés -Disp.db.* : elles sont prioritaires et ne peuvent pas être modifiées ici.", false));
        }

        status.setWrapText(true);
        status.setManaged(false);
        status.setVisible(false);
        status.setMaxWidth(Double.MAX_VALUE);

        test.getStyleClass().add("btn-secondary");
        test.setOnAction(e -> testConnection());
        save.getStyleClass().add("btn-primary");
        save.setDefaultButton(true);
        save.setOnAction(e -> saveAndReconnect());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttons = new HBox(10);
        buttons.getChildren().addAll(leadingButtons);
        buttons.getChildren().addAll(spacer, test, save);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        for (Node n : buttons.getChildren()) {
            if (n instanceof Button b) {
                b.setMinWidth(Region.USE_PREF_SIZE);
            }
        }

        Label where = new Label("Enregistré dans " + DatabaseConfig.file() + " (accès limité à votre compte Windows).");
        where.getStyleClass().add("muted-small");
        where.setWrapText(true);

        getChildren().addAll(status, buttons, where);
    }

    public void setConfirmBeforeSave(BooleanSupplier confirm) {
        this.confirmBeforeSave = confirm;
    }

    public void setOnSaved(Runnable onSaved) {
        this.onSaved = onSaved;
    }

    private void lockIfExternal(TextInputControl control, String key) {
        if (effective.isExternal(key)) {
            control.setDisable(true);
            if (control instanceof PasswordField) {
                control.setPromptText("Fourni par l'environnement");
            }
        }
    }

    private VBox field(String label, Node control) {
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        if (control instanceof Region r) {
            r.setMaxWidth(Double.MAX_VALUE);
        }
        return new VBox(6, l, control);
    }

    private Label note(String text, boolean ok) {
        Label n = new Label(text, Icons.of(ok ? Icons.SUCCESS : Icons.INFO, 16));
        n.getStyleClass().add("notice-box");
        n.setWrapText(true);
        n.setMaxWidth(Double.MAX_VALUE);
        return n;
    }

    /** Applique la saisie sur une configuration de base (seules les valeurs non imposées sont modifiées). */
    private DatabaseConfig applyInput(DatabaseConfig base) {
        if (host.getText().isBlank() || database.getText().isBlank() || user.getText().isBlank()) {
            throw new ValidationException("Le serveur, le nom de la base et l'utilisateur sont obligatoires.");
        }
        if (!DatabaseBootstrap.isValidDatabaseName(database.getText().trim())) {
            throw new ValidationException("Le nom de la base ne doit contenir que des lettres, chiffres et « _ » (64 max).");
        }
        int p;
        try {
            p = Integer.parseInt(port.getText().trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Le port doit être un nombre (3306 par défaut).");
        }
        if (p < 1 || p > 65535) {
            throw new ValidationException("Le port doit être compris entre 1 et 65535.");
        }
        DatabaseConfig c = base.copy();
        if (!effective.isExternal("host")) {
            c.setHost(host.getText().trim());
        }
        if (!effective.isExternal("port")) {
            c.setPort(p);
        }
        if (!effective.isExternal("name")) {
            c.setDatabase(database.getText().trim());
        }
        if (!effective.isExternal("user")) {
            c.setUser(user.getText().trim());
        }
        if (!effective.isExternal("password")) {
            c.setPassword(password.getText().isEmpty() ? effective.getPassword() : password.getText());
        }
        return c;
    }

    private void testConnection() {
        DatabaseConfig c;
        try {
            c = applyInput(effective);
        } catch (ValidationException ex) {
            showStatus(ex.getMessage(), false);
            return;
        }
        busy(test, true);
        Async.run(() -> DatabaseBootstrap.checkServer(c), version -> {
            busy(test, false);
            showStatus("Connexion réussie : " + version + " (" + c.describe() + ").", true);
        }, t -> {
            busy(test, false);
            showStatus(describe(t), false);
        });
    }

    private void saveAndReconnect() {
        DatabaseConfig toTest;
        DatabaseConfig toSave;
        try {
            toTest = applyInput(effective);
            toSave = applyInput(DatabaseConfig.fileOnly());
        } catch (ValidationException ex) {
            showStatus(ex.getMessage(), false);
            return;
        }
        if (!confirmBeforeSave.getAsBoolean()) {
            return;
        }
        busy(save, true);
        Async.exec(() -> {
            DatabaseBootstrap.checkServer(toTest); // aucun enregistrement si la connexion échoue
            toSave.save();
        }, () -> {
            busy(save, false);
            onSaved.run();
        }, t -> {
            busy(save, false);
            showStatus(describe(t), false);
        });
    }

    private static String describe(Throwable t) {
        if (t instanceof DatabaseStartupException d) {
            return d.getMessage() + "\n" + d.technicalDetail();
        }
        return Async.message(t);
    }

    private void busy(Button b, boolean on) {
        test.setDisable(on);
        save.setDisable(on);
        if (on) {
            ProgressIndicator pi = new ProgressIndicator();
            pi.setPrefSize(16, 16);
            pi.getStyleClass().add("button-spinner");
            b.setUserData(b.getGraphic());
            b.setGraphic(pi);
        } else if (b.getUserData() instanceof Node g) {
            b.setGraphic(g);
        }
    }

    private void showStatus(String text, boolean ok) {
        status.setText(text);
        status.setGraphic(Icons.of(ok ? Icons.SUCCESS : Icons.ERROR, 18));
        status.getStyleClass().removeAll("notice-success", "notice-error");
        status.getStyleClass().addAll("notice-box", ok ? "notice-success" : "notice-error");
        status.setManaged(true);
        status.setVisible(true);
    }
}

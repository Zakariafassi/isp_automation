package com.isp.ui;

import com.isp.service.AuthService;
import com.isp.ui.components.Async;
import com.isp.ui.components.Icons;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;

/**
 * Écran de connexion : toile sombre animée (constellation de nœuds réseau), message de marque
 * à gauche, carte de connexion à droite.
 */
public class LoginView extends StackPane {

    private final TextField email = new TextField();
    private final PasswordField password = new PasswordField();
    private final TextField passwordVisible = new TextField();
    private final Label error = new Label();
    private final Button submit = new Button("Se connecter");
    private HBox emailGroup;
    private HBox passwordGroup;

    public LoginView(String notice) {
        getStyleClass().add("login-view");
        Constellation sky = new Constellation();
        VBox brand = buildBrand();
        VBox formSide = buildForm(notice);
        HBox.setHgrow(brand, Priority.ALWAYS);
        brand.setPrefWidth(640);
        formSide.setMinWidth(460);
        HBox row = new HBox(brand, formSide);
        getChildren().addAll(sky, row);
    }

    private VBox buildBrand() {
        Label name = new Label("ISP");
        name.getStyleClass().add("brand-word");
        Label accent = new Label("Automation");
        accent.getStyleClass().add("brand-word-accent");
        HBox word = new HBox(5, name, accent);
        word.setAlignment(Pos.BASELINE_LEFT);
        HBox top = new HBox(12, com.isp.ui.components.BrandMark.of(40), word);
        top.setAlignment(Pos.CENTER_LEFT);

        Label eyebrow = new Label("PLATEFORME D'OPÉRATIONS FAI");
        eyebrow.getStyleClass().add("hero-eyebrow");
        Label headline = new Label("Le réseau, les abonnés et la facturation,");
        headline.getStyleClass().add("login-headline");
        headline.setWrapText(true);
        Label headline2 = new Label("sur une seule ligne.");
        headline2.getStyleClass().add("login-headline-accent");
        headline2.setWrapText(true);
        Label sub = new Label("Supervisez vos équipements en direct, automatisez la facturation mensuelle "
                + "et suivez chaque intervention, du ticket à la clôture.");
        sub.getStyleClass().add("login-sub");
        sub.setWrapText(true);
        sub.setMaxWidth(520);

        HBox stats = new HBox(22,
                stat("24/7", "supervision réseau"));
        stats.getChildren().get(0).getStyleClass().add("last");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Region spacer2 = new Region();
        VBox.setVgrow(spacer2, Priority.ALWAYS);
        Label foot = new Label("© " + java.time.Year.now() + " " + App.NAME + " · gestion d'un fournisseur d'accès à Internet");
        foot.getStyleClass().add("login-foot");

        VBox text = new VBox(10, eyebrow, new VBox(0, headline, headline2), sub);
        VBox box = new VBox(26, top, spacer, text, stats, spacer2, foot);
        box.getStyleClass().add("login-brand");
        return box;
    }

    private static VBox stat(String value, String label) {
        Label v = new Label(value);
        v.getStyleClass().add("login-stat-value");
        Label l = new Label(label);
        l.getStyleClass().add("login-stat-label");
        VBox b = new VBox(2, v, l);
        b.getStyleClass().add("login-stat");
        return b;
    }

    private VBox buildForm(String notice) {
        Label title = new Label("Connexion");
        title.getStyleClass().add("login-title");
        Label sub = new Label("Accédez à votre espace avec vos identifiants.");
        sub.getStyleClass().add("login-subtitle");

        VBox card = new VBox(18, new VBox(6, title, sub));
        card.getStyleClass().add("login-card");
        card.setMaxWidth(420);

        if (notice != null) {
            Label n = new Label(notice, Icons.of(Icons.INFO, 18));
            n.setWrapText(true);
            n.getStyleClass().add("notice-box");
            card.getChildren().add(n);
        }

        email.setPromptText("nom@exemple.ma");
        password.setPromptText("Votre mot de passe");
        passwordVisible.setPromptText("Votre mot de passe");
        passwordVisible.textProperty().bindBidirectional(password.textProperty());
        passwordVisible.setVisible(false);
        passwordVisible.setManaged(false);

        Button eye = new Button();
        eye.setGraphic(Icons.of(Icons.VIEW, 18));
        eye.getStyleClass().addAll("icon-button", "input-addon");
        eye.setFocusTraversable(false);
        eye.setOnAction(e -> {
            boolean show = !passwordVisible.isVisible();
            passwordVisible.setVisible(show);
            passwordVisible.setManaged(show);
            password.setVisible(!show);
            password.setManaged(!show);
        });

        emailGroup = inputWithIcon(Icons.EMAIL, email);
        passwordGroup = inputWithIcon(Icons.LOCK, password, passwordVisible, eye);
        card.getChildren().addAll(
                labeled("Adresse e-mail", emailGroup),
                labeled("Mot de passe", passwordGroup));

        // Dès que l'utilisateur corrige un champ, on retire l'erreur affichée.
        email.textProperty().addListener((o, a, b) -> clearError());
        password.textProperty().addListener((o, a, b) -> clearError());

        error.getStyleClass().add("form-error");
        error.setWrapText(true);
        error.setMaxWidth(Double.MAX_VALUE);
        error.setGraphic(Icons.of(Icons.ERROR, 16));
        error.setVisible(false);
        error.setManaged(false);

        submit.getStyleClass().addAll("btn-primary", "btn-large");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        submit.setOnAction(e -> login());

        Label secure = new Label("Mots de passe hachés · accès selon votre rôle", Icons.of(Icons.SHIELD, 14));
        secure.getStyleClass().add("login-secure");
        HBox secureRow = new HBox(secure);
        secureRow.setAlignment(Pos.CENTER);
        card.getChildren().addAll(error, submit, secureRow);

        VBox side = new VBox(card);
        side.setAlignment(Pos.CENTER);
        side.getStyleClass().add("login-form-side");
        javafx.application.Platform.runLater(email::requestFocus);
        return side;
    }

    private VBox labeled(String label, javafx.scene.Node input) {
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        return new VBox(7, l, input);
    }

    private HBox inputWithIcon(Ikon icon, javafx.scene.Node... nodes) {
        HBox h = new HBox(8);
        h.getChildren().add(Icons.of(icon, 18, "input-icon"));
        for (javafx.scene.Node n : nodes) {
            if (n instanceof TextField tf) {
                HBox.setHgrow(tf, Priority.ALWAYS);
                tf.getStyleClass().add("bare-input");
            }
            h.getChildren().add(n);
        }
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("input-group");
        return h;
    }

    private void clearError() {
        error.setVisible(false);
        error.setManaged(false);
        emailGroup.getStyleClass().remove("invalid");
        passwordGroup.getStyleClass().remove("invalid");
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisible(true);
        error.setManaged(true);
    }

    private void markInvalid(HBox group) {
        if (!group.getStyleClass().contains("invalid")) {
            group.getStyleClass().add("invalid");
        }
    }

    private TextField activePasswordField() {
        return passwordVisible.isVisible() ? passwordVisible : password;
    }

    private void login() {
        clearError();
        String mail = email.getText() == null ? "" : email.getText().trim();
        String pwd = password.getText() == null ? "" : password.getText();

        // Validation locale : pas d'aller-retour serveur pour des champs vides.
        boolean mailMissing = mail.isEmpty();
        boolean pwdMissing = pwd.isEmpty();
        if (mailMissing || pwdMissing) {
            if (mailMissing) markInvalid(emailGroup);
            if (pwdMissing) markInvalid(passwordGroup);
            showError(mailMissing && pwdMissing ? "Saisissez votre e-mail et votre mot de passe."
                    : mailMissing ? "Saisissez votre adresse e-mail."
                    : "Saisissez votre mot de passe.");
            (mailMissing ? email : activePasswordField()).requestFocus();
            return;
        }

        ProgressIndicator pi = new ProgressIndicator();
        pi.setPrefSize(18, 18);
        pi.getStyleClass().add("button-spinner");
        submit.setGraphic(pi);
        submit.setText("Connexion...");
        submit.setDisable(true);
        Async.run(() -> new AuthService().login(mail, pwd), u -> App.showMain(), t -> {
            submit.setGraphic(null);
            submit.setText("Se connecter");
            submit.setDisable(false);
            showError(Async.message(t));
            TextField pf = activePasswordField();
            pf.requestFocus();
            pf.selectAll();
        });
    }

    /** Fond animé : nœuds qui dérivent lentement, reliés quand ils sont proches (évoque un maillage réseau). */
    private static final class Constellation extends javafx.scene.layout.Pane {
        private final javafx.scene.canvas.Canvas canvas = new javafx.scene.canvas.Canvas();
        private final double[][] pts;
        private final javafx.animation.AnimationTimer timer;

        Constellation() {
            setMouseTransparent(true);
            getChildren().add(canvas);
            canvas.widthProperty().bind(widthProperty());
            canvas.heightProperty().bind(heightProperty());
            java.util.Random r = new java.util.Random(11);
            pts = new double[46][4];
            for (double[] p : pts) {
                p[0] = r.nextDouble();
                p[1] = r.nextDouble();
                p[2] = (r.nextDouble() - 0.5) * 0.00016;
                p[3] = (r.nextDouble() - 0.5) * 0.00016;
            }
            timer = new javafx.animation.AnimationTimer() {
                @Override
                public void handle(long now) {
                    step();
                }
            };
            sceneProperty().addListener((o, a, b) -> {
                if (b == null) timer.stop();
                else timer.start();
            });
        }

        private void step() {
            double w = getWidth();
            double h = getHeight();
            var g = canvas.getGraphicsContext2D();
            g.clearRect(0, 0, w, h);
            if (w < 10 || h < 10) return;
            for (double[] p : pts) {
                p[0] += p[2];
                p[1] += p[3];
                if (p[0] < 0 || p[0] > 1) p[2] = -p[2];
                if (p[1] < 0 || p[1] > 1) p[3] = -p[3];
            }
            double max = 150;
            g.setLineWidth(1);
            for (int i = 0; i < pts.length; i++) {
                double x1 = pts[i][0] * w, y1 = pts[i][1] * h;
                for (int j = i + 1; j < pts.length; j++) {
                    double x2 = pts[j][0] * w, y2 = pts[j][1] * h;
                    double d = Math.hypot(x1 - x2, y1 - y2);
                    if (d < max) {
                        g.setStroke(javafx.scene.paint.Color.rgb(46, 230, 197, 0.16 * (1 - d / max)));
                        g.strokeLine(x1, y1, x2, y2);
                    }
                }
            }
            for (int i = 0; i < pts.length; i++) {
                double x = pts[i][0] * w, y = pts[i][1] * h;
                double rad = i % 7 == 0 ? 2.6 : 1.6;
                g.setFill(javafx.scene.paint.Color.rgb(46, 230, 197, i % 7 == 0 ? 0.55 : 0.30));
                g.fillOval(x - rad, y - rad, rad * 2, rad * 2);
            }
        }
    }
}

package com.isp.ui.pages;

import com.isp.db.Database;
import com.isp.model.Client;
import com.isp.model.Technicien;
import com.isp.model.Utilisateur;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.AuthService;
import com.isp.service.Validators;
import com.isp.ui.App;
import com.isp.ui.Page;
import com.isp.ui.Theme;
import com.isp.ui.components.Async;
import com.isp.ui.components.Avatar;
import com.isp.ui.components.Badge;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.Icons;
import com.isp.ui.components.Panel;
import com.isp.ui.components.Toast;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Profil de l'utilisateur connecté : informations, mot de passe, préférences. */
public class ProfilPage extends Page {

    public ProfilPage() {
        super("Mon profil", "Vos informations de compte et vos préférences.");
        Utilisateur u = Session.user();

        hideHeader();

        // --- carte d'identité : bandeau + avatar en surimpression
        Region cover = new Region();
        cover.getStyleClass().add("profile-cover");
        StackPane ring = new StackPane(Avatar.of(u.getNom(), 84));
        ring.getStyleClass().add("profile-avatar-ring");
        ring.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Label name = new Label(u.getNom());
        name.getStyleClass().add("profile-name");
        Label mail = new Label(u.getEmail(), Icons.of(Icons.EMAIL, 15));
        mail.getStyleClass().add("muted");
        HBox badges = new HBox(8, Badge.of(u.getRole()), Badge.of(u.isActif() ? "Compte actif" : "Compte désactivé",
                u.isActif() ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL));
        VBox who = new VBox(6, name, mail, badges);
        who.setStyle("-fx-padding: 54 0 0 0;");
        HBox identity = new HBox(20, ring, who);
        identity.setAlignment(Pos.TOP_LEFT);
        identity.setStyle("-fx-padding: 0 28;");
        identity.setTranslateY(-46);

        HBox facts = new HBox(0);
        facts.getStyleClass().add("metric-strip");
        facts.setStyle("-fx-background-color: transparent; -fx-effect: null; -fx-border-color: transparent; -fx-padding: 0 28 20 28;");
        if (u instanceof Client c) {
            facts.getChildren().addAll(fact("Téléphone", Fmt.orDash(c.getTelephone())), fact("Adresse", Fmt.orDash(c.getAdresse())),
                    fact("Client depuis", Fmt.date(c.getDateInscription())));
        }
        if (u instanceof Technicien t) {
            facts.getChildren().add(fact("Spécialité", Fmt.orDash(t.getSpecialite())));
        }
        facts.getChildren().add(fact("Compte créé le", u.getDateCreation() == null ? "—" : Fmt.dateTime(u.getDateCreation())));
        facts.getChildren().add(fact("Gestion du compte", "Contactez un administrateur pour modifier ces informations"));
        VBox idCard = new VBox(cover, identity, facts);
        idCard.getStyleClass().add("panel");
        idCard.setStyle("-fx-padding: 0;");
        identity.setManaged(true);
        VBox.setMargin(facts, new javafx.geometry.Insets(-46, 0, 0, 0));

        PasswordField current = new PasswordField();
        PasswordField next = new PasswordField();
        PasswordField confirm = new PasswordField();
        current.setPromptText("Mot de passe actuel");
        next.setPromptText("Au moins " + Validators.MIN_PASSWORD + " caractères");
        confirm.setPromptText("Répétez le nouveau mot de passe");
        Label error = new Label();
        error.getStyleClass().add("form-error");
        error.setWrapText(true);
        error.setVisible(false);
        error.setManaged(false);
        Button save = new Button("Mettre à jour le mot de passe", Icons.of(Icons.KEY, 18));
        save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> {
            error.setVisible(false);
            error.setManaged(false);
            String a = current.getText();
            String b = next.getText();
            String c = confirm.getText();
            Async.exec(() -> new AuthService().changePassword(a, b, c), () -> {
                current.clear();
                next.clear();
                confirm.clear();
                Toast.success("Mot de passe modifié.");
            }, t -> {
                error.setText(Async.message(t));
                error.setVisible(true);
                error.setManaged(true);
            });
        });
        VBox pwdForm = new VBox(14, field("Mot de passe actuel", current), field("Nouveau mot de passe", next),
                field("Confirmation", confirm), error, save);
        Panel pwdCard = new Panel("Sécurité", "Mots de passe hachés (PBKDF2-SHA256) : ils ne sont jamais stockés en clair.")
                .icon(Icons.SHIELD).body(pwdForm);

        Button theme = new Button(Theme.isDark() ? "Thème clair" : "Thème sombre",
                Icons.of(Theme.isDark() ? Icons.SUN : Icons.MOON, 16));
        theme.getStyleClass().add("btn-secondary");
        theme.setOnAction(e -> {
            App.toggleTheme();
            theme.setText(Theme.isDark() ? "Thème clair" : "Thème sombre");
            theme.setGraphic(Icons.of(Theme.isDark() ? Icons.SUN : Icons.MOON, 16));
        });
        VBox prefs = new VBox(10,
                pref(Icons.MOON, "Apparence", "Thème clair ou sombre, mémorisé pour vos prochaines sessions.", theme),
                pref(Icons.STAR, "Recherche rapide", "Ouvrez n'importe quelle page au clavier.", keys("Ctrl", "K")),
                pref(Icons.COLLAPSE, "Menu latéral", "Réduisez le menu pour gagner de la place.", keys("Ctrl", "B")));
        if (Session.has(Permission.DATABASE_ADMIN) && Database.config() != null) {
            Label db = new Label(Database.config().describe());
            db.getStyleClass().add("cell-mono");
            prefs.getChildren().add(pref(Icons.DATABASE, "Base de données", "Connexion utilisée par l'application.", db));
        }
        Panel prefCard = new Panel("Préférences", "Apparence et raccourcis de l'application.").icon(Icons.GAUGE).body(prefs);

        GridPane g = new GridPane();
        g.setHgap(20);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(55);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(45);
        g.getColumnConstraints().addAll(c1, c2);
        prefCard.setMaxHeight(Double.MAX_VALUE);
        pwdCard.setMaxHeight(Double.MAX_VALUE);
        g.add(prefCard, 0, 0);
        g.add(pwdCard, 1, 0);
        content.getChildren().addAll(idCard, g);
    }

    private static VBox fact(String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("metric-label");
        Label v = new Label(value);
        v.getStyleClass().add("info-value");
        v.setWrapText(true);
        VBox b = new VBox(4, l, v);
        b.setStyle("-fx-padding: 0 28 0 0;");
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }

    private static HBox pref(org.kordamp.ikonli.Ikon icon, String title, String text, javafx.scene.Node control) {
        StackPane ic = new StackPane(Icons.of(icon, 17));
        ic.getStyleClass().add("panel-icon");
        Label t = new Label(title);
        t.getStyleClass().add("list-title");
        Label s = new Label(text);
        s.getStyleClass().add("list-sub");
        s.setWrapText(true);
        VBox texts = new VBox(2, t, s);
        HBox.setHgrow(texts, Priority.ALWAYS);
        HBox row = new HBox(12, ic, texts, control);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("pref-row");
        if (control instanceof Region r) {
            r.setMinWidth(Region.USE_PREF_SIZE);
        }
        return row;
    }

    private static HBox keys(String... ks) {
        HBox h = new HBox(4);
        h.setAlignment(Pos.CENTER_RIGHT);
        for (String k : ks) {
            Label l = new Label(k);
            l.getStyleClass().add("kbd");
            h.getChildren().add(l);
        }
        return h;
    }

    private VBox field(String label, javafx.scene.Node n) {
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        return new VBox(6, l, n);
    }

    @Override
    public void refresh() {
        // contenu statique : rien à recharger
    }
}

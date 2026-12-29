package com.isp.ui.pages;

import com.isp.model.Client;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.ClientService;
import com.isp.service.Validators;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.Avatar;
import com.isp.ui.components.Badge;
import com.isp.ui.components.MetricStrip;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import java.time.YearMonth;
import java.util.Map;
import java.util.TreeMap;
import com.isp.ui.components.DataTable;
import com.isp.ui.components.DataTable.RowAction;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.FormDialog;
import com.isp.ui.components.Icons;
import com.isp.ui.components.Toast;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.ArrayList;
import java.util.List;

/** Gestion des clients : liste, recherche, création, modification, activation et fiche détaillée. */
public class ClientsPage extends Page {

    private final ClientService service = new ClientService();
    private final DataTable<Client> table = new DataTable<>();
    private final MetricStrip strip = new MetricStrip();
    private final MetricStrip.Metric total = strip.add("Base clients", "primary");
    private final MetricStrip.Metric actifsMetric = strip.add("Comptes actifs", "success");
    private final MetricStrip.Metric sansMetric = strip.add("Sans abonnement", "warning");
    private final MetricStrip.Metric nouveauxMetric = strip.add("Nouveaux ce mois", "info");
    private final HBox avatars = new HBox();
    private final FlowPane cities = new FlowPane(8, 8);

    public ClientsPage() {
        super("Clients", "Gérez les abonnés et leurs comptes d'accès à l'espace client.");
        if (Session.has(Permission.CLIENTS_EDIT)) {
            headerAction("Nouveau client", Icons.ADD, true, () -> openForm(null));
        }

        total.extra(avatars);
        table.searchPrompt("Nom, e-mail, téléphone, ville...")
                .searchBy(c -> c.getNom() + " " + c.getEmail() + " " + c.getTelephone() + " " + c.getAdresse())
                .exportName("clients")
                .emptyMessage("Aucun client", "Ajoutez votre premier client ou modifiez vos filtres.")
                .onOpen(c -> ClientDetailDialog.show(c.getId()));
        table.titleColumn("Client", Client::getNom, Client::getEmail, true, 260);
        table.textColumn("Téléphone", Client::getTelephone, 130);
        table.textColumn("Adresse", Client::getAdresse, 220);
        table.column("Inscription", Client::getDateInscription, Fmt::date, 110);
        table.column("Abonnements actifs", Client::nombreAbonnementsActifs, String::valueOf, 140);
        table.nodeColumn("Statut", Client::isActif,
                c -> Badge.of(c.isActif() ? "Actif" : "Inactif", c.isActif() ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL),
                c -> c.isActif() ? "Actif" : "Inactif", 100);

        table.addFilter("Tous les statuts", List.of(true, false), b -> b ? "Actifs" : "Inactifs",
                (c, b) -> c.isActif() == b);
        table.addFilter("Tous les clients", List.of("avec", "sans"),
                s -> s.equals("avec") ? "Avec abonnement actif" : "Sans abonnement actif",
                (c, s) -> (c.nombreAbonnementsActifs() > 0) == s.equals("avec"));
        table.enableExport();

        List<RowAction<Client>> actions = new ArrayList<>();
        actions.add(RowAction.of("Voir la fiche", Icons.VIEW, c -> ClientDetailDialog.show(c.getId())));
        if (Session.has(Permission.CLIENTS_EDIT)) {
            actions.add(RowAction.of("Modifier", Icons.EDIT, this::openForm));
        }
        if (Session.has(Permission.ABONNEMENTS_EDIT)) {
            actions.add(RowAction.<Client>of("Nouvel abonnement", Icons.ABONNEMENTS,
                    c -> AbonnementsPage.openForm(null, c, this::refresh)).when(Client::isActif));
        }
        if (Session.has(Permission.CLIENTS_EDIT)) {
            actions.add(RowAction.of("Réinitialiser le mot de passe", Icons.KEY, this::resetPassword));
            actions.add(RowAction.<Client>of("Désactiver le compte", Icons.ACCOUNT_OFF, c -> toggle(c, false)).when(Client::isActif));
            actions.add(RowAction.<Client>of("Réactiver le compte", Icons.ACCOUNT_ON, c -> toggle(c, true)).when(c -> !c.isActif()));
        }
        if (Session.has(Permission.CLIENTS_DELETE)) {
            actions.add(RowAction.of("Supprimer", Icons.DELETE, this::delete).danger());
        }
        table.rowActions(2, actions);

        cities.setAlignment(Pos.CENTER_LEFT);
        Label cl = new Label("Répartition géographique");
        cl.getStyleClass().add("metric-label");
        cl.setMinWidth(Region.USE_PREF_SIZE);
        HBox geo = new HBox(14, Icons.of(Icons.MAP, 18), cl, cities);
        geo.setAlignment(Pos.CENTER_LEFT);
        geo.setStyle("-fx-padding: 0 4;");
        content.getChildren().addAll(strip, geo, table);
    }

    /** Ville déduite de l'adresse (dernier élément après la virgule). */
    private static String city(Client c) {
        String a = c.getAdresse();
        if (a == null || a.isBlank()) {
            return null;
        }
        String[] parts = a.split(",");
        return parts[parts.length - 1].trim();
    }

    @Override
    public void refresh() {
        Async.run(service::findAll, list -> {
            table.setItems(list);
            long actifs = list.stream().filter(Client::isActif).count();
            long sans = list.stream().filter(c -> c.isActif() && c.nombreAbonnementsActifs() == 0).count();
            long nouveaux = list.stream().filter(c -> c.getDateInscription() != null
                    && YearMonth.from(c.getDateInscription()).equals(YearMonth.now())).count();
            total.value(String.valueOf(list.size())).caption((list.size() - actifs) + " compte(s) inactif(s)");
            actifsMetric.value(String.valueOf(actifs)).caption(list.isEmpty() ? "—" : Fmt.percent(actifs / (double) list.size()) + " de la base");
            sansMetric.value(String.valueOf(sans)).caption("clients actifs à équiper");
            nouveauxMetric.value(String.valueOf(nouveaux)).caption("inscrits en " + Fmt.monthLong(YearMonth.now()).toLowerCase(Fmt.FR));
            avatars.getChildren().setAll(Avatar.stack(list.stream().map(Client::getNom).toList(), 30, 5));

            Map<String, Long> byCity = new TreeMap<>();
            list.forEach(c -> {
                String v = city(c);
                if (v != null) byCity.merge(v, 1L, Long::sum);
            });
            cities.getChildren().clear();
            byCity.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(8).forEach(e -> {
                Label count = new Label(String.valueOf(e.getValue()));
                count.getStyleClass().add("chip-count");
                Label chip = new Label(e.getKey(), count);
                chip.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
                chip.getStyleClass().addAll("chip", "clickable");
                chip.setTooltip(new javafx.scene.control.Tooltip("Afficher les clients de " + e.getKey()));
                chip.setOnMouseClicked(ev -> table.search(e.getKey()));
                cities.getChildren().add(chip);
            });
            setSubtitle("Gérez les abonnés et leurs comptes d'accès à l'espace client.");
        });
    }

    private void openForm(Client existing) {
        boolean edit = existing != null;
        FormDialog f = new FormDialog(Icons.CLIENTS, edit ? "Modifier le client" : "Nouveau client",
                edit ? existing.getNom() : "Le client pourra se connecter à son espace avec son e-mail.",
                edit ? "Enregistrer" : "Créer le client");
        TextField nom = f.text("Nom complet", edit ? existing.getNom() : "", "Ex. Amine Benali", true, true);
        TextField email = f.text("E-mail", edit ? existing.getEmail() : "", "nom@exemple.ma", true, false);
        TextField tel = f.text("Téléphone", edit ? existing.getTelephone() : "", "06 12 34 56 78", true, false);
        TextField adresse = f.text("Adresse", edit ? existing.getAdresse() : "", "N°, rue, ville", true, true);
        PasswordField pwd = edit ? null : f.password("Mot de passe de l'espace client", "Au moins "
                + Validators.MIN_PASSWORD + " caractères", true, true);
        f.show(() -> {
            if (edit) {
                service.update(existing, nom.getText(), email.getText(), tel.getText(), adresse.getText());
            } else {
                service.create(nom.getText(), email.getText(), tel.getText(), adresse.getText(), pwd.getText());
            }
        }, () -> {
            Toast.success(edit ? "Client mis à jour." : "Client « " + nom.getText().trim() + " » créé.");
            refresh();
        });
    }

    private void resetPassword(Client c) {
        FormDialog f = new FormDialog(Icons.KEY, "Réinitialiser le mot de passe", c.getNom() + " — " + c.getEmail(), "Réinitialiser");
        PasswordField p = f.password("Nouveau mot de passe", "Au moins " + Validators.MIN_PASSWORD + " caractères", true, true);
        f.show(() -> service.resetPassword(c, p.getText()), () -> Toast.success("Mot de passe réinitialisé."));
    }

    private void toggle(Client c, boolean actif) {
        if (!actif && !Dialogs.confirm("Désactiver le client",
                "« " + c.getNom() + " » ne pourra plus se connecter à son espace. Ses données sont conservées.",
                "Désactiver", true)) {
            return;
        }
        Async.exec(() -> service.setActif(c, actif), () -> {
            Toast.success(actif ? "Client réactivé." : "Client désactivé.");
            refresh();
        });
    }

    private void delete(Client c) {
        if (!Dialogs.confirm("Supprimer le client",
                "Supprimer définitivement « " + c.getNom() + " » ? Ses abonnements, factures, paiements et tickets "
                        + "seront également supprimés. Préférez la désactivation pour conserver l'historique.",
                "Supprimer définitivement", true)) {
            return;
        }
        Async.exec(() -> service.delete(c), () -> {
            Toast.success("Client supprimé.");
            refresh();
        });
    }
}

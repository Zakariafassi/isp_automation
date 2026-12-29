package com.isp.ui.pages;

import com.isp.model.Abonnement;
import com.isp.model.Client;
import com.isp.model.Offre;
import com.isp.model.StatutAbonnement;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.AbonnementService;
import com.isp.service.ClientService;
import com.isp.service.OffreService;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.DataTable;
import com.isp.ui.components.DataTable.RowAction;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.FormDialog;
import com.isp.ui.components.Icons;
import com.isp.ui.components.MetricStrip;
import com.isp.ui.components.Toast;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Abonnements : souscription, changement d'offre, suspension, renouvellement et résiliation. */
public class AbonnementsPage extends Page {

    private final AbonnementService service = new AbonnementService();
    private final DataTable<Abonnement> table = new DataTable<>();
    private final ComboBox<String> offreFilter;
    private final ComboBox<StatutAbonnement> statutFilter;
    private final ComboBox<Integer> echeanceFilter;
    private final MetricStrip strip = new MetricStrip();
    private final MetricStrip.Metric mrrMetric = strip.add("Revenu mensuel récurrent", "primary");
    private final MetricStrip.Metric actifs = strip.add("Actifs", "success");
    private final MetricStrip.Metric suspendus = strip.add("Suspendus", "warning");
    private final MetricStrip.Metric resilies = strip.add("Résiliés", "neutral");
    private final MetricStrip.Metric echeances = strip.add("À renouveler", "info");

    public AbonnementsPage() {
        super(Session.isClient() ? "Mes abonnements" : "Abonnements",
                Session.isClient() ? "Vos services souscrits." : "Suivi du cycle de vie des abonnements.");
        boolean client = Session.isClient();
        if (Session.has(Permission.ABONNEMENTS_EDIT)) {
            headerAction("Nouvel abonnement", Icons.ADD, true, () -> openForm(null, null, this::refresh));
        }
        table.searchPrompt(client ? "Rechercher une offre..." : "Client, offre, n°...")
                .searchBy(a -> "#" + a.getId() + " " + a.getClient().getNom() + " " + a.getOffre().getNom())
                .exportName("abonnements")
                .emptyMessage("Aucun abonnement", "Aucun abonnement ne correspond à vos critères.");
        table.column("N°", Abonnement::getId, id -> "#" + id, 70);
        if (!client) {
            table.titleColumn("Client", a -> a.getClient().getNom(), a -> a.getClient().getEmail(), true, 230);
        }
        table.titleColumn("Offre", a -> a.getOffre().getNom(),
                a -> a.getOffre().getDebitMbps() + " Mbps · " + Fmt.label(a.getOffre().getTypeConnexion()), false, 180);
        table.column("Mensualité", a -> a.getOffre().getPrixMensuel(), Fmt::money, 120).getStyleClass().add("figure");
        table.column("Début", Abonnement::getDateDebut, Fmt::date, 105);
        table.nodeColumn("Engagement", Abonnement::getDateFin, a -> {
            long total = Math.max(1, ChronoUnit.DAYS.between(a.getDateDebut(), a.getDateFin()));
            long done = Math.max(0, Math.min(total, ChronoUnit.DAYS.between(a.getDateDebut(), LocalDate.now())));
            long left = ChronoUnit.DAYS.between(LocalDate.now(), a.getDateFin());
            ProgressBar pb = new ProgressBar(done / (double) total);
            pb.setPrefWidth(120);
            pb.getStyleClass().add("term-bar");
            if (a.estActif() && left <= 30) {
                pb.getStyleClass().add("ending");
            }
            Label l = new Label("Fin le " + Fmt.date(a.getDateFin()) + (a.estActif() && left >= 0 ? " · " + left + " j" : ""));
            l.getStyleClass().add("cell-sub");
            VBox v = new VBox(4, l, pb);
            v.setAlignment(Pos.CENTER_LEFT);
            return v;
        }, a -> Fmt.date(a.getDateFin()), 170);
        table.badgeColumn("Statut", Abonnement::getStatut, 110);

        statutFilter = table.addFilter("Tous les statuts", Arrays.asList(StatutAbonnement.values()), Fmt::label,
                (a, s) -> a.getStatut() == s);
        offreFilter = table.addFilter("Toutes les offres", new ArrayList<String>(), s -> s,
                (a, s) -> a.getOffre().getNom().equals(s));
        echeanceFilter = table.addFilter("Toutes les échéances", List.of(30, 90), d -> "Fin dans " + d + " jours",
                (a, d) -> a.estActif() && !a.getDateFin().isAfter(LocalDate.now().plusDays(d)));

        actifs.onClick(() -> statutFilter.setValue(StatutAbonnement.ACTIF));
        suspendus.onClick(() -> statutFilter.setValue(StatutAbonnement.SUSPENDU));
        resilies.onClick(() -> statutFilter.setValue(StatutAbonnement.RESILIE));
        echeances.onClick(() -> echeanceFilter.setValue(30));
        table.enableExport();

        if (Session.has(Permission.ABONNEMENTS_EDIT)) {
            List<RowAction<Abonnement>> actions = new ArrayList<>();
            actions.add(RowAction.<Abonnement>of("Modifier", Icons.EDIT, a -> openForm(a, null, this::refresh))
                    .when(a -> a.getStatut() != StatutAbonnement.RESILIE));
            actions.add(RowAction.<Abonnement>of("Suspendre", Icons.PAUSE, a -> act(a, "Suspendre l'abonnement",
                    "Le service de " + a.getClient().getNom() + " sera suspendu jusqu'à sa réactivation.", service::suspendre,
                    "Abonnement suspendu.")).when(Abonnement::estActif));
            actions.add(RowAction.<Abonnement>of("Réactiver", Icons.PLAY, a -> act(a, null, null, service::reactiver,
                    "Abonnement réactivé.")).when(a -> a.getStatut() == StatutAbonnement.SUSPENDU));
            actions.add(RowAction.<Abonnement>of("Renouveler", Icons.RENEW, a -> act(a, "Renouveler l'abonnement",
                    "L'engagement sera prolongé de " + a.getOffre().getDureeMois() + " mois (nouvelle fin : "
                            + Fmt.date(a.getDateFin().plusMonths(a.getOffre().getDureeMois())) + ").", service::renouveler,
                    "Abonnement renouvelé.")).when(a -> a.getStatut() != StatutAbonnement.RESILIE));
            actions.add(RowAction.<Abonnement>of("Résilier", Icons.CANCEL, a -> act(a, "Résilier l'abonnement",
                    "La résiliation est définitive et prend effet aujourd'hui.", service::resilier, "Abonnement résilié."))
                    .when(a -> a.getStatut() != StatutAbonnement.RESILIE).danger());
            if (Session.has(Permission.ABONNEMENTS_DELETE)) {
                actions.add(RowAction.<Abonnement>of("Supprimer", Icons.DELETE, a -> act(a, "Supprimer l'abonnement",
                        "Supprimer définitivement l'abonnement n°" + a.getId() + " et ses factures ?", service::delete,
                        "Abonnement supprimé.")).danger());
            }
            table.rowActions(2, actions);
        }
        content.getChildren().addAll(strip, table);
    }

    @Override
    public void refresh() {
        Async.run(service::findAll, list -> {
            String selected = offreFilter.getValue();
            List<String> offres = list.stream().map(a -> a.getOffre().getNom()).distinct().sorted().toList();
            offreFilter.getItems().setAll((String) null);
            offreFilter.getItems().addAll(offres);
            offreFilter.setValue(offres.contains(selected) ? selected : null);
            table.setItems(list);
            long nActifs = list.stream().filter(Abonnement::estActif).count();
            long nSusp = list.stream().filter(a -> a.getStatut() == StatutAbonnement.SUSPENDU).count();
            long nRes = list.stream().filter(a -> a.getStatut() == StatutAbonnement.RESILIE).count();
            long soon = list.stream().filter(a -> a.estActif() && !a.getDateFin().isAfter(LocalDate.now().plusDays(30))).count();
            double mrr = list.stream().filter(Abonnement::estActif).mapToDouble(a -> a.getOffre().getPrixMensuel()).sum();
            mrrMetric.animate(mrr, v -> Fmt.number(Math.round(v))).unit("DH / mois")
                    .caption(nActifs == 0 ? "—" : "panier moyen " + Fmt.moneyShort(mrr / nActifs));
            actifs.value(String.valueOf(nActifs)).caption(list.isEmpty() ? "—" : Fmt.percent(nActifs / (double) list.size()) + " du parc");
            suspendus.value(String.valueOf(nSusp)).caption("service interrompu");
            resilies.value(String.valueOf(nRes)).caption("historique conservé");
            echeances.value(String.valueOf(soon)).caption("fin d'engagement ≤ 30 jours");
            setSubtitle(list.size() + " abonnement(s) · cliquez sur un indicateur pour filtrer la liste");
        });
    }

    private void act(Abonnement a, String title, String message, Consumer<Abonnement> action, String done) {
        if (title != null && !Dialogs.confirm(title, message, title.split(" ")[0], title.startsWith("Résilier") || title.startsWith("Supprimer"))) {
            return;
        }
        Async.exec(() -> action.accept(a), () -> {
            Toast.success(done);
            refresh();
        }, t -> {
            Toast.error(Async.message(t));
            refresh();
        });
    }

    /** Formulaire de souscription / modification (réutilisé depuis la page Clients). */
    public static void openForm(Abonnement existing, Client preset, Runnable after) {
        Async.run(() -> new Object[]{
                existing == null && preset == null ? new ClientService().findActifs() : List.of(),
                new OffreService().findActives()}, r -> {
            @SuppressWarnings("unchecked")
            List<Client> clients = (List<Client>) r[0];
            @SuppressWarnings("unchecked")
            List<Offre> offres = (List<Offre>) r[1];
            show(existing, preset, clients, offres, after);
        });
    }

    private static void show(Abonnement existing, Client preset, List<Client> clients, List<Offre> offres, Runnable after) {
        boolean edit = existing != null;
        Client fixed = edit ? existing.getClient() : preset;
        FormDialog f = new FormDialog(Icons.ABONNEMENTS, edit ? "Modifier l'abonnement n°" + existing.getId() : "Nouvel abonnement",
                fixed != null ? "Client : " + fixed.getNom() : "Souscription d'une offre pour un client.",
                edit ? "Enregistrer" : "Créer l'abonnement");
        ComboBox<Client> client = null;
        if (fixed == null) {
            client = f.searchCombo("Client", clients, c -> c.getNom() + " — " + c.getEmail(),
                    c -> c.getNom() + " " + c.getEmail() + " " + c.getTelephone(),
                    "Rechercher par nom, email ou téléphone...", true, true);
        }
        Offre current = edit ? offres.stream().filter(o -> o.getId() == existing.getOffre().getId()).findFirst().orElse(null) : null;
        ComboBox<Offre> offre = f.combo("Offre", offres, current,
                o -> o.getNom() + " — " + o.getDebitMbps() + " Mbps — " + Fmt.money(o.getPrixMensuel()) + "/mois", true, true);
        DatePicker debut = f.date("Date de début", edit ? existing.getDateDebut() : LocalDate.now(), true, false);
        Label fin = f.field("Fin d'engagement (calculée)", new Label("—"), false, false);
        fin.getStyleClass().add("readonly-value");
        Runnable updateFin = () -> fin.setText(offre.getValue() == null || debut.getValue() == null ? "—"
                : Fmt.date(debut.getValue().plusMonths(offre.getValue().getDureeMois())) + " (" + offre.getValue().getDureeMois() + " mois)");
        offre.valueProperty().addListener((o, a, b) -> updateFin.run());
        debut.valueProperty().addListener((o, a, b) -> updateFin.run());
        updateFin.run();
        if (edit) {
            f.note("La date de fin est recalculée à partir de la date de début et de la durée de l'offre choisie.");
        }
        ComboBox<Client> clientBox = client;
        AbonnementService svc = new AbonnementService();
        f.show(() -> {
            if (edit) {
                svc.update(existing, offre.getValue(), debut.getValue());
            } else {
                svc.create(fixed != null ? fixed : clientBox.getValue(), offre.getValue(), debut.getValue());
            }
        }, () -> {
            Toast.success(edit ? "Abonnement mis à jour." : "Abonnement créé.");
            after.run();
        });
    }
}

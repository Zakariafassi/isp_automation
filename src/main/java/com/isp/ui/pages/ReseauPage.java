package com.isp.ui.pages;

import com.isp.model.Alerte;
import com.isp.model.Equipement;
import com.isp.model.EtatEquipement;
import com.isp.model.NiveauAlerte;
import com.isp.model.Technicien;
import com.isp.model.TypeEquipement;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.ReseauService;
import com.isp.ui.App;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.Badge;
import com.isp.ui.components.DataTable;
import com.isp.ui.components.DataTable.RowAction;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.FormDialog;
import com.isp.ui.components.Icons;
import com.isp.ui.components.NetworkMap;
import com.isp.ui.components.Toast;
import com.isp.ui.components.Viz;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Supervision du réseau, façon centre d'opérations : carte topologique en direct, disponibilité,
 * flux des alertes à traiter, puis inventaire des équipements et historique des alertes.
 */
public class ReseauPage extends Page {

    private final ReseauService service = new ReseauService();
    private final DataTable<Equipement> equipements = new DataTable<>();
    private final DataTable<Alerte> alertes = new DataTable<>();
    private final TabPane tabs = new TabPane();
    private final Tab eqTab;
    private final Tab alertesTab;
    private final NetworkMap map = new NetworkMap("Cœur de réseau");
    private final Viz.RingGauge gauge = new Viz.RingGauge(104, 9, "disponibilité");
    private final GridPane states = new GridPane();
    private final VBox feed = new VBox(8);
    private final Label feedTitle = new Label("Alertes à traiter");
    private final boolean edit = Session.has(Permission.RESEAU_EDIT);
    private Button testAll;

    public ReseauPage() {
        super("Supervision réseau", "Topologie en direct, tests de connectivité réels et gestion des alertes.");
        if (edit) {
            testAll = headerAction("Tester tout le réseau", Icons.PULSE, false, this::testAll);
            headerAction("Nouvel équipement", Icons.ADD, true, () -> openForm(null));
        }

        // --- équipements
        equipements.searchPrompt("Nom, IP, localisation...")
                .searchBy(e -> e.getNom() + " " + e.getAdresseIP() + " " + e.getLocalisation())
                .exportName("equipements")
                .emptyMessage("Aucun équipement", "Ajoutez les équipements à superviser.");
        equipements.nodeColumn("Équipement", e -> e.getNom().toLowerCase(Fmt.FR), e -> {
            StackPane ic = new StackPane(Icons.of(Icons.forEquipement(e.getType()), 17));
            ic.getStyleClass().addAll("icon-bubble-sm", "tone-" + Badge.tone(e.getEtat()).name().toLowerCase());
            Label n = new Label(e.getNom());
            n.getStyleClass().add("cell-title");
            Label t = new Label(Fmt.label(e.getType()));
            t.getStyleClass().add("cell-sub");
            HBox h = new HBox(12, ic, new VBox(1, n, t));
            h.setAlignment(Pos.CENTER_LEFT);
            return h;
        }, Equipement::getNom, 220);
        equipements.textColumn("Adresse IP", Equipement::getAdresseIP, 120).getStyleClass().add("mono");
        equipements.textColumn("Localisation", Equipement::getLocalisation, 190);
        equipements.badgeColumn("État", Equipement::getEtat, 120);
        equipements.nodeColumn("Charge", Equipement::getChargePourcent, e -> {
            ProgressBar pb = new ProgressBar(e.getChargePourcent() / 100.0);
            pb.setPrefWidth(90);
            pb.getStyleClass().addAll("load-bar", e.getChargePourcent() >= 90 ? "load-high" : e.getChargePourcent() >= 70 ? "load-mid" : "load-low");
            Label l = new Label(e.getChargePourcent() + " %");
            l.getStyleClass().add("cell-figure");
            HBox h = new HBox(8, pb, l);
            h.setAlignment(Pos.CENTER_LEFT);
            return h;
        }, e -> e.getChargePourcent() + " %", 150);
        equipements.column("Dernière vérification", Equipement::getDerniereVerification, Fmt::relative, 150);
        equipements.addFilter("Tous les états", Arrays.asList(EtatEquipement.values()), Fmt::label, (e, s) -> e.getEtat() == s);
        equipements.addFilter("Tous les types", Arrays.asList(TypeEquipement.values()), Fmt::label, (e, t) -> e.getType() == t);
        equipements.enableExport();
        if (edit) {
            equipements.rowActions(2, List.of(
                    RowAction.of("Tester la connectivité", Icons.PULSE, this::test),
                    RowAction.of("Modifier", Icons.EDIT, this::openForm),
                    RowAction.of("Changer l'état", Icons.STATE, this::changeState),
                    RowAction.of("Mettre à jour la charge", Icons.GAUGE, this::changeLoad),
                    RowAction.of("Supprimer", Icons.DELETE, this::delete).danger()));
        }

        // --- alertes
        alertes.searchPrompt("Message, équipement, technicien...")
                .searchBy(a -> a.getMessage() + " " + a.getEquipement().getNom() + " "
                        + (a.getTechnicien() == null ? "" : a.getTechnicien().getNom()))
                .exportName("alertes")
                .emptyMessage("Aucune alerte", "Le réseau n'a remonté aucune alerte.");
        alertes.column("Date", Alerte::getDate, Fmt::dateTime, 140);
        alertes.badgeColumn("Niveau", Alerte::getNiveau, 130);
        alertes.titleColumn("Message", Alerte::getMessage, a -> a.getEquipement().getNom() + " · " + a.getEquipement().getAdresseIP(), false, 300);
        alertes.column("Technicien", a -> a.getTechnicien() == null ? null : a.getTechnicien().getNom(), s -> s, 150);
        alertes.nodeColumn("Statut", Alerte::isTraitee,
                a -> Badge.of(a.isTraitee() ? "Traitée" : "À traiter", a.isTraitee() ? Badge.Tone.SUCCESS : Badge.Tone.WARNING),
                a -> a.isTraitee() ? "Traitée" : "À traiter", 110);
        alertes.addFilter("Tous les niveaux", Arrays.asList(NiveauAlerte.values()), Fmt::label, (a, n) -> a.getNiveau() == n);
        ComboBox<Boolean> statut = alertes.addFilter("Tous les statuts", List.of(false, true), b -> b ? "Traitées" : "À traiter",
                (a, b) -> a.isTraitee() == b);
        statut.setValue(false);
        alertes.enableExport();
        if (edit) {
            alertes.rowActions(2, List.of(
                    RowAction.<Alerte>of("Assigner un technicien", Icons.ASSIGN, this::assign).when(a -> !a.isTraitee()),
                    RowAction.<Alerte>of("Marquer comme traitée", Icons.CHECK, this::resolve).when(a -> !a.isTraitee())));
        }

        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add("app-tabs");
        eqTab = new Tab("Inventaire des équipements", equipements);
        eqTab.setGraphic(Icons.of(Icons.RESEAU, 16));
        alertesTab = new Tab("Alertes", alertes);
        alertesTab.setGraphic(Icons.of(Icons.ALERTES, 16));
        tabs.getTabs().addAll(eqTab, alertesTab);

        map.onSelect(e -> {
            tabs.getSelectionModel().select(eqTab);
            equipements.search(e.getNom());
            Toast.info(e.getNom() + " : " + Fmt.label(e.getEtat()) + ", charge " + e.getChargePourcent() + " %.");
        });
        content.getChildren().addAll(buildNoc(), tabs);
    }

    /** Panneau « centre d'opérations » : carte + disponibilité + flux d'alertes. */
    private HBox buildNoc() {
        Label eyebrow = new Label("TOPOLOGIE EN DIRECT");
        eyebrow.getStyleClass().add("hero-eyebrow");
        HBox legend = new HBox(14, legendItem("ok", "En ligne"), legendItem("warn", "Surcharge"),
                legendItem("maint", "Maintenance"), legendItem("down", "Hors ligne"));
        legend.getStyleClass().add("topo-legend");
        legend.setAlignment(Pos.CENTER_LEFT);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox mapHead = new HBox(12, eyebrow, sp, legend);
        mapHead.setAlignment(Pos.CENTER_LEFT);
        map.setPrefHeight(360);
        map.setMinHeight(330);
        VBox.setVgrow(map, Priority.ALWAYS);
        VBox mapSide = new VBox(10, mapHead, map);
        HBox.setHgrow(mapSide, Priority.ALWAYS);

        states.setHgap(14);
        states.setVgap(6);
        HBox top = new HBox(16, gauge, states);
        top.setAlignment(Pos.CENTER_LEFT);

        feedTitle.getStyleClass().add("hero-label");
        Button all = new Button("Tout voir", Icons.of(Icons.NEXT, 15));
        all.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
        all.getStyleClass().add("btn-hero-ghost");
        all.setOnAction(e -> showAlertes());
        Region sp2 = new Region();
        HBox.setHgrow(sp2, Priority.ALWAYS);
        HBox feedHead = new HBox(8, feedTitle, sp2, all);
        feedHead.setAlignment(Pos.CENTER_LEFT);
        ScrollPane feedScroll = new ScrollPane(feed);
        feedScroll.setFitToWidth(true);
        feedScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        feedScroll.getStyleClass().add("transparent-scroll");
        VBox.setVgrow(feedScroll, Priority.ALWAYS);
        Region div = new Region();
        div.getStyleClass().add("hero-hline");
        VBox side = new VBox(14, top, div, feedHead, feedScroll);
        side.setPrefWidth(320);
        side.setMinWidth(290);
        side.setMaxWidth(340);

        Region vdiv = new Region();
        vdiv.getStyleClass().add("hero-divider");
        vdiv.setMaxHeight(Double.MAX_VALUE);
        HBox noc = new HBox(22, mapSide, vdiv, side);
        noc.getStyleClass().add("hero");
        return noc;
    }

    private HBox legendItem(String state, String text) {
        javafx.scene.shape.Circle c = new javafx.scene.shape.Circle(5);
        c.getStyleClass().addAll("topo-node", state);
        c.setStyle("-fx-stroke-width: 2;");
        HBox h = new HBox(6, c, new Label(text));
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    public void showAlertes() {
        tabs.getSelectionModel().select(alertesTab);
    }

    @Override
    public void refresh() {
        Async.run(() -> new Object[]{service.findEquipements(), service.findAlertes()}, r -> {
            @SuppressWarnings("unchecked")
            List<Equipement> eqs = (List<Equipement>) r[0];
            @SuppressWarnings("unchecked")
            List<Alerte> als = (List<Alerte>) r[1];
            equipements.setItems(eqs);
            alertes.setItems(als);
            map.setItems(eqs);
            long on = eqs.stream().filter(e -> e.getEtat() == EtatEquipement.EN_LIGNE).count();
            long todo = als.stream().filter(a -> !a.isTraitee()).count();
            gauge.set(eqs.isEmpty() ? 0 : on / (double) eqs.size(),
                    eqs.isEmpty() ? "—" : Math.round(100.0 * on / eqs.size()) + "%");
            renderStates(eqs);
            renderFeed(als);
            alertesTab.setText("Alertes (" + todo + " à traiter)");
            setSubtitle(eqs.size() + " équipement(s) supervisé(s) · " + todo + " alerte(s) à traiter · "
                    + als.stream().filter(a -> !a.isTraitee() && a.getNiveau() == NiveauAlerte.CRITIQUE).count() + " critique(s)");
            App.refreshNavBadges();
        });
    }

    private void renderStates(List<Equipement> eqs) {
        states.getChildren().clear();
        String[][] defs = {{"EN_LIGNE", "ok"}, {"SURCHARGE", "warn"}, {"MAINTENANCE", "maint"}, {"HORS_LIGNE", "down"}};
        int i = 0;
        for (String[] d : defs) {
            EtatEquipement st = EtatEquipement.valueOf(d[0]);
            long n = eqs.stream().filter(e -> e.getEtat() == st).count();
            Label v = new Label(String.valueOf(n));
            v.getStyleClass().add("hero-chip-value");
            Label l = new Label(Fmt.label(st));
            l.getStyleClass().add("hero-text");
            states.add(new VBox(0, v, l), i % 2, i / 2);
            i++;
        }
    }

    private void renderFeed(List<Alerte> als) {
        feed.getChildren().clear();
        List<Alerte> open = als.stream().filter(a -> !a.isTraitee())
                .sorted(Comparator.comparing((Alerte a) -> a.getNiveau() != NiveauAlerte.CRITIQUE)
                        .thenComparing(Alerte::getDate, Comparator.reverseOrder()))
                .toList();
        feedTitle.setText("Alertes à traiter · " + open.size());
        if (open.isEmpty()) {
            Label ok = new Label("Aucune alerte en attente. Le réseau est stable.", Icons.of(Icons.SUCCESS, 16));
            ok.getStyleClass().add("hero-text");
            ok.setWrapText(true);
            feed.getChildren().add(ok);
            return;
        }
        for (Alerte a : open.subList(0, Math.min(5, open.size()))) {
            Region sev = new Region();
            sev.getStyleClass().addAll("sev-bar", "sev-" + a.getNiveau().name().toLowerCase());
            sev.setMaxHeight(Double.MAX_VALUE);
            Label m = new Label(a.getMessage());
            m.setWrapText(true);
            Label meta = new Label(Fmt.label(a.getNiveau()) + " · " + Fmt.relative(a.getDate())
                    + (a.getTechnicien() == null ? " · non assignée" : " · " + a.getTechnicien().getNom()));
            meta.getStyleClass().add("feed-meta");
            VBox texts = new VBox(2, m, meta);
            HBox.setHgrow(texts, Priority.ALWAYS);
            HBox row = new HBox(10, sev, texts);
            if (edit) {
                Button done = new Button();
                done.setGraphic(Icons.of(Icons.CHECK, 16));
                done.getStyleClass().addAll("icon-button");
                done.setTooltip(new javafx.scene.control.Tooltip("Marquer comme traitée"));
                done.setOnAction(e -> resolve(a));
                row.getChildren().add(done);
            }
            row.getStyleClass().add("feed-item");
            row.setAlignment(Pos.CENTER_LEFT);
            feed.getChildren().add(row);
        }
    }

    private void test(Equipement e) {
        Toast.info("Test de " + e.getNom() + " (" + e.getAdresseIP() + ") en cours...");
        Async.run(() -> service.tester(e), r -> {
            if (r.joignable()) {
                Toast.success(e.getNom() + " répond (" + r.millis() + " ms).");
            } else {
                Toast.warning(e.getNom() + " ne répond pas" + (r.alerte() != null ? " : alerte critique créée." : "."));
            }
            refresh();
        });
    }

    private void testAll() {
        List<Equipement> list = new ArrayList<>(equipements.items());
        if (list.isEmpty()) {
            return;
        }
        if (!Dialogs.confirm("Tester tout le réseau", "Un test de connectivité réel (ping) est envoyé aux " + list.size()
                + " équipements. Ceux qui ne répondent pas passent hors ligne et une alerte est créée.", "Lancer les tests", false)) {
            return;
        }
        testAll.setDisable(true);
        Async.run(() -> {
            int ok = 0;
            for (int i = 0; i < list.size(); i++) {
                int n = i + 1;
                Platform.runLater(() -> testAll.setText("Test " + n + " / " + list.size() + "..."));
                if (service.tester(list.get(i)).joignable()) {
                    ok++;
                }
            }
            return ok;
        }, ok -> {
            testAll.setDisable(false);
            testAll.setText("Tester tout le réseau");
            int ko = list.size() - ok;
            if (ko == 0) {
                Toast.success("Tous les équipements répondent (" + ok + ").");
            } else {
                Toast.warning(ok + " équipement(s) joignable(s), " + ko + " injoignable(s).");
            }
            refresh();
        }, t -> {
            testAll.setDisable(false);
            testAll.setText("Tester tout le réseau");
            Toast.error(Async.message(t));
            refresh();
        });
    }

    private void openForm(Equipement existing) {
        boolean isEdit = existing != null;
        FormDialog f = new FormDialog(Icons.RESEAU, isEdit ? "Modifier l'équipement" : "Nouvel équipement",
                "L'adresse IP est utilisée pour les tests de connectivité.", isEdit ? "Enregistrer" : "Ajouter");
        TextField nom = f.text("Nom", isEdit ? existing.getNom() : "", "Ex. Routeur-Centre", true, false);
        ComboBox<TypeEquipement> type = f.combo("Type", Arrays.asList(TypeEquipement.values()),
                isEdit ? existing.getType() : TypeEquipement.ROUTEUR, Fmt::label, true, false);
        TextField ip = f.text("Adresse IP", isEdit ? existing.getAdresseIP() : "", "192.168.1.1", true, false);
        TextField loc = f.text("Localisation", isEdit ? existing.getLocalisation() : "", "Ville - site", true, false);
        f.show(() -> service.save(isEdit ? existing : new Equipement(), nom.getText(), type.getValue(), ip.getText(), loc.getText()),
                () -> {
                    Toast.success(isEdit ? "Équipement mis à jour." : "Équipement ajouté.");
                    refresh();
                });
    }

    private void changeState(Equipement e) {
        FormDialog f = new FormDialog(Icons.STATE, "Changer l'état", e.getNom() + " — état actuel : " + Fmt.label(e.getEtat()), "Appliquer");
        ComboBox<EtatEquipement> etat = f.combo("Nouvel état", Arrays.asList(EtatEquipement.values()), e.getEtat(), Fmt::label, true, true);
        f.note("Le passage à « Hors ligne » génère automatiquement une alerte critique.");
        f.show(() -> service.changerEtat(e, etat.getValue()), () -> {
            Toast.success("État mis à jour.");
            refresh();
        });
    }

    private void changeLoad(Equipement e) {
        FormDialog f = new FormDialog(Icons.GAUGE, "Mettre à jour la charge", e.getNom(), "Appliquer");
        Slider s = new Slider(0, 100, e.getChargePourcent());
        s.setMajorTickUnit(10);
        s.setShowTickLabels(true);
        s.setSnapToTicks(false);
        Label value = new Label(e.getChargePourcent() + " %");
        value.getStyleClass().add("big-number");
        s.valueProperty().addListener((o, a, b) -> value.setText(Math.round(b.doubleValue()) + " %"));
        f.field("Charge actuelle", new VBox(8, value, s), true, true);
        f.note("Au-delà de 90 %, l'équipement passe en surcharge et une alerte est créée.");
        f.show(() -> service.mettreAJourCharge(e, (int) Math.round(s.getValue())), () -> {
            Toast.success("Charge mise à jour.");
            refresh();
        });
    }

    private void delete(Equipement e) {
        if (!Dialogs.confirm("Supprimer l'équipement", "Supprimer « " + e.getNom() + " » et l'historique de ses alertes ?", "Supprimer", true)) {
            return;
        }
        Async.exec(() -> service.delete(e), () -> {
            Toast.success("Équipement supprimé.");
            refresh();
        });
    }

    private void assign(Alerte a) {
        Async.run(service::findTechniciens, techs -> {
            FormDialog f = new FormDialog(Icons.ASSIGN, "Assigner l'alerte", a.getMessage(), "Assigner");
            ComboBox<Technicien> t = f.combo("Technicien", techs, null, x -> x.getNom() + " — " + Fmt.orDash(x.getSpecialite()), true, true);
            f.show(() -> service.assignerAlerte(a, t.getValue()), () -> {
                Toast.success("Alerte assignée.");
                refresh();
            });
        });
    }

    private void resolve(Alerte a) {
        Async.exec(() -> service.marquerTraitee(a), () -> {
            Toast.success("Alerte marquée comme traitée.");
            refresh();
        });
    }
}

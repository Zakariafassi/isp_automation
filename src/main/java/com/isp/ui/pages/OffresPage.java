package com.isp.ui.pages;

import com.isp.model.Offre;
import com.isp.model.TypeConnexion;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.OffreService;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.Badge;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.FormDialog;
import com.isp.ui.components.Icons;
import com.isp.ui.components.Toast;
import com.isp.ui.components.Viz;
import javafx.geometry.Pos;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Catalogue des offres, présenté sous forme de cartes. */
public class OffresPage extends Page {

    private final OffreService service = new OffreService();
    private final FlowPane grid = new FlowPane(18, 18);
    private final CheckBox showArchived = new CheckBox("Afficher les offres archivées");
    private List<Offre> offres = List.of();
    private Map<Integer, Long> abonnes = Map.of();

    public OffresPage() {
        super(Session.isClient() ? "Nos offres" : "Offres", Session.isClient()
                ? "Découvrez les offres disponibles. Contactez l'assistance pour changer d'offre."
                : "Catalogue des offres commerciales proposées aux clients.");
        if (Session.has(Permission.OFFRES_EDIT)) {
            headerAction("Nouvelle offre", Icons.ADD, true, () -> openForm(null));
        }
        grid.getStyleClass().add("offer-grid");
        if (!Session.isClient()) {
            showArchived.getStyleClass().add("app-check");
            showArchived.selectedProperty().addListener((o, a, b) -> render());
            content.getChildren().add(showArchived);
        }
        content.getChildren().add(grid);
    }

    @Override
    public void refresh() {
        Async.run(() -> new Object[]{service.findAll(), service.abonnesActifsParOffre()}, r -> {
            @SuppressWarnings("unchecked")
            List<Offre> list = (List<Offre>) r[0];
            @SuppressWarnings("unchecked")
            Map<Integer, Long> counts = (Map<Integer, Long>) r[1];
            offres = list;
            abonnes = counts;
            render();
        });
    }

    private void render() {
        grid.getChildren().clear();
        List<Offre> visible = offres.stream().filter(o -> o.isActive() || showArchived.isSelected()).toList();
        if (visible.isEmpty()) {
            grid.getChildren().add(DashboardPage.emptyNote("Aucune offre à afficher."));
        }
        for (Offre o : visible) {
            grid.getChildren().add(card(o));
        }
        long actives = offres.stream().filter(Offre::isActive).count();
        if (!Session.isClient()) {
            setSubtitle(actives + " offre(s) active(s) · " + (offres.size() - actives) + " archivée(s)");
        }
    }

    private VBox card(Offre o) {
        // en-tête teinté selon la technologie
        Label tech = new Label(Fmt.label(o.getTypeConnexion()).toUpperCase(Fmt.FR), Icons.of(Icons.forConnexion(o.getTypeConnexion()), 15));
        tech.getStyleClass().add("offer-tech");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox top = new HBox(8, tech, sp);
        top.setAlignment(Pos.CENTER_LEFT);
        long n = abonnes.getOrDefault(o.getId(), 0L);
        long max = abonnes.values().stream().mapToLong(Long::longValue).max().orElse(0);
        if (!o.isActive()) {
            top.getChildren().add(Badge.of("Archivée", Badge.Tone.NEUTRAL));
        } else if (!Session.isClient() && n > 0 && n == max) {
            Label fav = new Label("La plus souscrite");
            fav.getStyleClass().add("featured-tag");
            top.getChildren().add(fav);
        }
        Label name = new Label(o.getNom());
        name.getStyleClass().add("offer-name");
        boolean giga = o.getDebitMbps() >= 1000;
        Label speed = new Label(giga ? (o.getDebitMbps() / 1000.0 + "").replace(".0", "").replace(".", ",") : String.valueOf(o.getDebitMbps()));
        speed.getStyleClass().add("offer-speed");
        Label unit = new Label(giga ? "Gb/s" : "Mb/s");
        unit.getStyleClass().add("offer-speed-unit");
        Region sp2 = new Region();
        HBox.setHgrow(sp2, Priority.ALWAYS);
        HBox speedRow = new HBox(6, speed, unit, sp2, Viz.signal(o.getDebitMbps(), 26));
        speedRow.setAlignment(Pos.BASELINE_LEFT);
        VBox head = new VBox(8, top, name, speedRow);
        head.getStyleClass().addAll("offer-head", "tech-" + switch (o.getTypeConnexion()) {
            case FIBRE -> "fibre";
            case ADSL -> "adsl";
            case LTE_4G -> "4g";
            case NR_5G -> "5g";
        });

        Label price = new Label(Fmt.money(o.getPrixMensuel()).replace(",00", ""));
        price.getStyleClass().add("offer-price");
        Label per = new Label("/ mois");
        per.getStyleClass().add("muted");
        HBox priceRow = new HBox(6, price, per);
        priceRow.setAlignment(Pos.BASELINE_LEFT);

        VBox features = new VBox(7,
                feature("Engagement de " + o.getDureeMois() + " mois"),
                feature("Débit jusqu'à " + o.getDebitMbps() + " Mb/s"),
                feature("Assistance technique incluse"));

        VBox body = new VBox(14, priceRow, features);
        body.getStyleClass().add("offer-body");
        VBox.setVgrow(body, Priority.ALWAYS);
        VBox card = new VBox(head, body);
        card.getStyleClass().add("offer-card");
        if (!o.isActive()) {
            card.getStyleClass().add("archived");
        }
        card.setPrefWidth(300);

        if (!Session.isClient()) {
            long totalSubs = abonnes.values().stream().mapToLong(Long::longValue).sum();
            Label subs = new Label(n + " abonné(s) actif(s)", Icons.of(Icons.CLIENTS, 16));
            subs.getStyleClass().add("offer-subs");
            Region sp3 = new Region();
            HBox.setHgrow(sp3, Priority.ALWAYS);
            Label share = new Label(totalSubs == 0 ? "—" : Fmt.percent(n / (double) totalSubs) + " du parc");
            share.getStyleClass().add("legend-share");
            HBox subsRow = new HBox(8, subs, sp3, share);
            subsRow.setAlignment(Pos.CENTER_LEFT);
            ProgressBar bar = new ProgressBar(totalSubs == 0 ? 0 : n / (double) totalSubs);
            bar.getStyleClass().add("offer-share");
            bar.setMaxWidth(Double.MAX_VALUE);
            body.getChildren().add(new VBox(6, subsRow, bar));
        }
        if (Session.has(Permission.OFFRES_EDIT)) {
            Button edit = smallButton("Modifier", Icons.EDIT, () -> openForm(o));
            Button archive = smallButton(o.isActive() ? "Archiver" : "Réactiver", o.isActive() ? Icons.ARCHIVE : Icons.UNARCHIVE,
                    () -> toggle(o));
            Button del = new Button();
            del.setGraphic(Icons.of(Icons.DELETE, 17));
            del.getStyleClass().addAll("icon-button", "row-action", "tone-danger");
            del.setTooltip(new Tooltip("Supprimer"));
            del.setOnAction(e -> delete(o));
            Region s2 = new Region();
            HBox.setHgrow(s2, Priority.ALWAYS);
            HBox actions = new HBox(8, edit, archive, s2, del);
            actions.getStyleClass().add("card-actions");
            actions.setAlignment(Pos.CENTER_LEFT);
            body.getChildren().add(actions);
        }
        return card;
    }

    private Label feature(String text) {
        Label l = new Label(text, Icons.of(Icons.CHECK, 16, "check-icon"));
        l.getStyleClass().add("offer-feature");
        return l;
    }

    private Button smallButton(String text, org.kordamp.ikonli.Ikon icon, Runnable r) {
        Button b = new Button(text, Icons.of(icon, 16));
        b.getStyleClass().addAll("btn-secondary", "btn-small");
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> r.run());
        return b;
    }

    private void openForm(Offre existing) {
        boolean edit = existing != null;
        FormDialog f = new FormDialog(Icons.OFFRES, edit ? "Modifier l'offre" : "Nouvelle offre",
                "Les abonnements existants conservent leur offre ; le prix s'applique aux prochaines factures.",
                edit ? "Enregistrer" : "Créer l'offre");
        TextField nom = f.text("Nom de l'offre", edit ? existing.getNom() : "", "Ex. Fibre 500", true, true);
        ComboBox<TypeConnexion> type = f.combo("Type de connexion", Arrays.asList(TypeConnexion.values()),
                edit ? existing.getTypeConnexion() : TypeConnexion.FIBRE, Fmt::label, true, false);
        Spinner<Integer> debit = f.integer("Débit (Mbps)", 1, 100_000, edit ? existing.getDebitMbps() : 100, false);
        TextField prix = f.text("Prix mensuel (DH)", edit ? String.valueOf(existing.getPrixMensuel()) : "", "Ex. 299", true, false);
        Spinner<Integer> duree = f.integer("Engagement (mois)", 1, 60, edit ? existing.getDureeMois() : 12, false);
        f.show(() -> service.save(edit ? existing : new Offre(), nom.getText(), debit.getValue(),
                        FormDialog.parseDouble(prix.getText(), "Prix mensuel"), duree.getValue(), type.getValue()),
                () -> {
                    Toast.success(edit ? "Offre mise à jour." : "Offre créée.");
                    refresh();
                });
    }

    private void toggle(Offre o) {
        boolean archive = o.isActive();
        if (archive && !Dialogs.confirm("Archiver l'offre", "« " + o.getNom()
                + " » ne sera plus proposée aux nouveaux abonnements. Les abonnements en cours ne sont pas modifiés.", "Archiver", false)) {
            return;
        }
        Async.exec(() -> service.setActive(o, !archive), () -> {
            Toast.success(archive ? "Offre archivée." : "Offre réactivée.");
            refresh();
        });
    }

    private void delete(Offre o) {
        if (!Dialogs.confirm("Supprimer l'offre", "Supprimer définitivement « " + o.getNom() + " » ?", "Supprimer", true)) {
            return;
        }
        Async.exec(() -> service.delete(o), () -> {
            Toast.success("Offre supprimée.");
            refresh();
        });
    }
}

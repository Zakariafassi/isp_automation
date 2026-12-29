package com.isp.ui.pages;

import com.isp.model.Abonnement;
import com.isp.model.Facture;
import com.isp.model.StatutTicket;
import com.isp.service.DashboardService;
import com.isp.service.DashboardService.ClientOverview;
import com.isp.ui.App;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.Badge;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.Icons;
import com.isp.ui.components.Panel;
import com.isp.ui.components.Viz;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/** Accueil de l'espace client : sa connexion, son solde, ses abonnements et l'historique de ses factures. */
public class ClientDashboardPage extends Page {

    private final VBox connection = new VBox(10);
    private final VBox balance = new VBox(8);
    private final VBox requests = new VBox(8);
    private final VBox subscriptions = new VBox(10);
    private final VBox invoices = new VBox(0);

    public ClientDashboardPage() {
        super("Mon espace", "Bienvenue dans votre espace client.");
        hideHeader();

        Region d1 = divider();
        Region d2 = divider();
        HBox.setHgrow(connection, Priority.ALWAYS);
        balance.setMinWidth(220);
        requests.setMinWidth(200);
        HBox hero = new HBox(26, connection, d1, balance, d2, requests);
        hero.getStyleClass().add("hero");

        GridPane g = new GridPane();
        g.setHgap(20);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(55);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(45);
        g.getColumnConstraints().addAll(c1, c2);
        Panel subs = new Panel("Mes abonnements", "Vos services et leur période d'engagement").icon(Icons.ABONNEMENTS)
                .link("Offres", "offres").body(subscriptions);
        Panel inv = new Panel("Historique de facturation", "Vos 6 factures les plus récentes").icon(Icons.FACTURES)
                .link("Toutes", "factures").body(invoices);
        subs.setMaxHeight(Double.MAX_VALUE);
        inv.setMaxHeight(Double.MAX_VALUE);
        g.add(subs, 0, 0);
        g.add(inv, 1, 0);
        content.getChildren().addAll(hero, g);
    }

    private static Region divider() {
        Region r = new Region();
        r.getStyleClass().add("hero-divider");
        r.setMaxHeight(Double.MAX_VALUE);
        return r;
    }

    @Override
    public void refresh() {
        Async.run(() -> new DashboardService().loadClient(), this::render);
    }

    private void render(ClientOverview o) {
        renderConnection(o);
        renderBalance(o);
        renderRequests(o);
        renderSubscriptions(o.abonnements());
        renderInvoices(o.factures());
    }

    /** Bloc principal : l'abonnement actif le plus rapide, son débit et son engagement. */
    private void renderConnection(ClientOverview o) {
        Label eyebrow = new Label("MA CONNEXION");
        eyebrow.getStyleClass().add("hero-eyebrow");
        String first = o.client().getNom().split(" ")[0];
        Label title = new Label("Bonjour, " + first);
        title.getStyleClass().add("hero-title");
        connection.getChildren().setAll(eyebrow, title);

        Abonnement main = o.abonnements().stream().filter(Abonnement::estActif)
                .max(Comparator.comparingInt(a -> a.getOffre().getDebitMbps())).orElse(null);
        if (main == null) {
            Label none = new Label("Vous n'avez pas d'abonnement actif pour le moment. Consultez nos offres ou contactez l'assistance.");
            none.getStyleClass().add("hero-text");
            none.setWrapText(true);
            Button offers = heroButton("Découvrir les offres", "offres", true);
            connection.getChildren().addAll(none, new HBox(offers));
            return;
        }
        int mbps = main.getOffre().getDebitMbps();
        boolean giga = mbps >= 1000;
        Label speed = new Label(giga ? (mbps / 1000.0 + "").replace(".0", "").replace(".", ",") : String.valueOf(mbps));
        speed.getStyleClass().add("hero-figure");
        Label unit = new Label(giga ? "Gb/s" : "Mb/s");
        unit.getStyleClass().add("hero-unit");
        HBox speedRow = new HBox(8, speed, unit);
        speedRow.setAlignment(Pos.BASELINE_LEFT);
        Node meter = Viz.signal(mbps, 34);
        HBox figure = new HBox(18, speedRow, meter);
        figure.setAlignment(Pos.BOTTOM_LEFT);
        Label offer = new Label(main.getOffre().getNom() + " · " + Fmt.label(main.getOffre().getTypeConnexion()),
                Icons.of(Icons.forConnexion(main.getOffre().getTypeConnexion()), 16));
        offer.getStyleClass().add("hero-text");

        long total = Math.max(1, ChronoUnit.DAYS.between(main.getDateDebut(), main.getDateFin()));
        long done = Math.max(0, Math.min(total, ChronoUnit.DAYS.between(main.getDateDebut(), LocalDate.now())));
        long left = Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), main.getDateFin()));
        ProgressBar term = new ProgressBar(done / (double) total);
        term.getStyleClass().addAll("term-bar", "hero-term");
        term.setMaxWidth(360);
        term.setPrefWidth(360);
        Label termLabel = new Label("Engagement : " + left + " jour(s) restant(s) · fin le " + Fmt.date(main.getDateFin()));
        termLabel.getStyleClass().add("hero-label");
        connection.getChildren().addAll(figure, offer, new VBox(6, term, termLabel));
    }

    private void renderBalance(ClientOverview o) {
        Label l = new Label("Solde à régler");
        l.getStyleClass().add("hero-label");
        Label v = new Label(Fmt.money(o.soldeDu()).replace(",00", ""));
        v.getStyleClass().add("hero-chip-value");
        v.setStyle("-fx-font-size: 30px;");
        long open = o.factures().stream().filter(f -> !f.estPayee()).count();
        long late = o.factures().stream().filter(Facture::estEnRetard).count();
        Label sub = new Label(open == 0 ? "Vous êtes à jour, merci !"
                : open + " facture(s) à régler" + (late > 0 ? " · " + late + " échue(s)" : ""));
        sub.getStyleClass().add("hero-text");
        sub.setWrapText(true);
        HBox chip = new HBox(open == 0 ? stateChip("À jour", "ok") : stateChip(late > 0 ? "Paiement en retard" : "Échéance à venir", late > 0 ? "alert" : "warn"));
        Label paid = new Label(o.factures().stream().filter(Facture::estPayee).count() + " facture(s) réglée(s) · "
                + o.paiements().size() + " paiement(s)");
        paid.getStyleClass().add("hero-label");
        paid.setWrapText(true);
        balance.getChildren().setAll(l, v, chip, sub, paid, new HBox(heroButton("Mes factures", "factures", false)));
    }

    private void renderRequests(ClientOverview o) {
        Label l = new Label("Assistance");
        l.getStyleClass().add("hero-label");
        long open = o.tickets().stream().filter(t -> t.getStatut() != StatutTicket.CLOTURE).count();
        Label v = new Label(String.valueOf(open));
        v.getStyleClass().add("hero-chip-value");
        v.setStyle("-fx-font-size: 30px;");
        Label sub = new Label(open == 0 ? "Aucune demande en cours" : "demande(s) en cours de traitement");
        sub.getStyleClass().add("hero-text");
        sub.setWrapText(true);
        Label tot = new Label(o.tickets().size() + " demande(s) au total");
        tot.getStyleClass().add("hero-label");
        Region sp = new Region();
        VBox.setVgrow(sp, Priority.ALWAYS);
        requests.getChildren().setAll(l, v, sub, tot, sp, new HBox(heroButton("Contacter l'assistance", "tickets", true)));
    }

    private static Node stateChip(String text, String tone) {
        Label c = new Label(text);
        c.getStyleClass().addAll("hero-chip", tone);
        c.setStyle("-fx-padding: 3 10;");
        return c;
    }

    private static Button heroButton(String text, String page, boolean primary) {
        Button b = new Button(text, Icons.of(Icons.ARROW_RIGHT, 15));
        b.setContentDisplay(ContentDisplay.RIGHT);
        b.getStyleClass().add(primary ? "btn-hero" : "btn-hero-ghost");
        b.setOnAction(e -> App.navigate(page));
        return b;
    }

    private void renderSubscriptions(List<Abonnement> list) {
        subscriptions.getChildren().clear();
        if (list.isEmpty()) {
            subscriptions.getChildren().add(DashboardPage.emptyNote("Vous n'avez aucun abonnement."));
        }
        for (Abonnement a : list) {
            StackPane ic = new StackPane(Icons.of(Icons.forConnexion(a.getOffre().getTypeConnexion()), 20));
            ic.getStyleClass().addAll("icon-bubble", "tone-" + Badge.tone(a.getStatut()).name().toLowerCase());
            Label name = new Label(a.getOffre().getNom());
            name.getStyleClass().add("list-title-lg");
            Label det = new Label(a.getOffre().getDebitMbps() + " Mb/s · " + Fmt.label(a.getOffre().getTypeConnexion())
                    + " · depuis le " + Fmt.date(a.getDateDebut()));
            det.getStyleClass().add("list-sub");
            long total = Math.max(1, ChronoUnit.DAYS.between(a.getDateDebut(), a.getDateFin()));
            long done = Math.max(0, Math.min(total, ChronoUnit.DAYS.between(a.getDateDebut(), LocalDate.now())));
            ProgressBar pb = new ProgressBar(done / (double) total);
            pb.getStyleClass().add("term-bar");
            pb.setMaxWidth(Double.MAX_VALUE);
            Label end = new Label("Fin d'engagement le " + Fmt.date(a.getDateFin()));
            end.getStyleClass().add("cell-sub");
            VBox texts = new VBox(4, name, det, pb, end);
            HBox.setHgrow(texts, Priority.ALWAYS);
            Label price = new Label(Fmt.money(a.getOffre().getPrixMensuel()).replace(",00", ""));
            price.getStyleClass().add("metric-value");
            Label per = new Label("par mois");
            per.getStyleClass().add("cell-sub");
            VBox right = new VBox(4, Badge.of(a.getStatut()), price, per);
            right.setAlignment(Pos.TOP_RIGHT);
            right.setMinWidth(Region.USE_PREF_SIZE);
            HBox row = new HBox(14, ic, texts, right);
            row.setAlignment(Pos.TOP_LEFT);
            row.getStyleClass().add("tile");
            subscriptions.getChildren().add(row);
        }
    }

    /** Factures en frise chronologique : un point par facture, coloré selon son statut. */
    private void renderInvoices(List<Facture> list) {
        invoices.getChildren().clear();
        if (list.isEmpty()) {
            invoices.getChildren().add(DashboardPage.emptyNote("Aucune facture pour le moment."));
            return;
        }
        List<Facture> shown = list.stream().limit(6).toList();
        for (int i = 0; i < shown.size(); i++) {
            Facture f = shown.get(i);
            Region dot = new Region();
            dot.getStyleClass().addAll("timeline-dot", "fill-" + Badge.tone(f.getStatut()).name().toLowerCase());
            Region line = new Region();
            line.getStyleClass().add("timeline-line");
            VBox.setVgrow(line, Priority.ALWAYS);
            line.setVisible(i < shown.size() - 1);
            VBox rail = new VBox(4, dot, line);
            rail.setAlignment(Pos.TOP_CENTER);
            rail.setMinWidth(14);
            Label n = new Label(Fmt.periode(f.getPeriode()));
            n.getStyleClass().add("list-title");
            Label d = new Label(f.getNumero() + " · échéance " + Fmt.date(f.getDateEcheance()));
            d.getStyleClass().add("list-sub");
            VBox texts = new VBox(2, n, d);
            texts.setStyle("-fx-padding: 0 0 14 0;");
            HBox.setHgrow(texts, Priority.ALWAYS);
            Label m = new Label(Fmt.money(f.getMontant()));
            m.getStyleClass().add("cell-figure");
            VBox right = new VBox(4, m, Badge.of(f.getStatut()));
            right.setAlignment(Pos.TOP_RIGHT);
            right.setMinWidth(Region.USE_PREF_SIZE);
            HBox row = new HBox(12, rail, texts, right);
            row.setAlignment(Pos.TOP_LEFT);
            row.getStyleClass().add("timeline-row");
            row.setOnMouseClicked(e -> FacturesPage.showDetail(f));
            invoices.getChildren().add(row);
        }
    }
}

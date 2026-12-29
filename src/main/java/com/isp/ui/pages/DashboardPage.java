package com.isp.ui.pages;

import com.isp.model.Alerte;
import com.isp.model.EtatEquipement;
import com.isp.model.JournalActivite;
import com.isp.model.NiveauAlerte;
import com.isp.model.StatutFacture;
import com.isp.security.Session;
import com.isp.service.DashboardService;
import com.isp.service.DashboardService.Bucket;
import com.isp.service.DashboardService.Stats;
import com.isp.ui.App;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.Badge;
import com.isp.ui.components.ChartCard;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.Icons;
import com.isp.ui.components.MetricStrip;
import com.isp.ui.components.Panel;
import com.isp.ui.components.Viz;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;
import org.kordamp.ikonli.Ikon;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Tableau de bord du personnel, pensé comme un centre d'opérations : un bandeau « en direct »
 * (disponibilité du réseau, encaissements du mois, points d'attention), un bandeau d'indicateurs,
 * puis les tendances et les flux.
 */
public class DashboardPage extends Page {

    private final DashboardService service = new DashboardService();

    // bandeau opérationnel
    private final Label heroTitle = new Label();
    private final Label heroText = new Label();
    private final Viz.RingGauge gauge = new Viz.RingGauge(118, 10, "disponibilité");
    private final Label gaugeSub = new Label();
    private final Label revenueFigure = new Label("—");
    private final HBox revenueTrend = new HBox(6);
    private final Viz.Sparkline spark = new Viz.Sparkline(220, 52);
    private final VBox chips = new VBox(8);

    // indicateurs
    private final MetricStrip strip = new MetricStrip();
    private final MetricStrip.Metric clients = strip.add("Clients", "primary").navigate("clients");
    private final MetricStrip.Metric abonnements = strip.add("Abonnements actifs", "success").navigate("abonnements");
    private final MetricStrip.Metric encaisse = strip.add("Encaissé au total", "info").navigate("paiements");
    private final MetricStrip.Metric attente = strip.add("À recouvrer", "warning").navigate("factures");

    private final ChartCard revenueCard = new ChartCard("Encaissements", "Paiements reçus sur les 12 derniers mois");
    private final VBox offresBody = new VBox();
    private final VBox networkBody = new VBox(12);
    private final VBox invoicesBody = new VBox(16);
    private final VBox activityBody = new VBox(0);

    public DashboardPage() {
        super("Tableau de bord", "");
        hideHeader();

        content.getChildren().addAll(buildHero(), strip,
                grid(new double[]{62, 38}, revenueCard,
                        new Panel("Abonnés par offre", "Abonnements actifs, par offre commerciale")
                                .icon(Icons.OFFRES).link("Catalogue", "offres").body(offresBody)),
                grid(new double[]{34, 33, 33},
                        new Panel("Recouvrement", "Factures émises, par statut de paiement")
                                .icon(Icons.FACTURES).link("Factures", "factures").body(invoicesBody),
                        new Panel("Réseau", "Équipements supervisés et alertes")
                                .icon(Icons.RESEAU).link("Superviser", "reseau").body(networkBody),
                        new Panel("Activité récente", "Dernières actions enregistrées")
                                .icon(Icons.JOURNAL).link("Journal", "journal").body(activityBody)));
    }

    private Node buildHero() {
        String first = Session.user() == null ? "" : Session.user().getNom().trim().split("\\s+")[0];
        int h = LocalTime.now().getHour();
        Label eyebrow = new Label("CENTRE D'OPÉRATIONS");
        eyebrow.getStyleClass().add("hero-eyebrow");
        heroTitle.setText((h < 18 ? "Bonjour" : "Bonsoir") + (first.isEmpty() ? "" : ", " + first));
        heroTitle.getStyleClass().add("hero-title");
        heroTitle.setWrapText(true);
        heroTitle.setMinHeight(Region.USE_PREF_SIZE);
        heroText.getStyleClass().add("hero-text");
        heroText.setWrapText(true);
        heroText.setText("Chargement des indicateurs...");
        Button refresh = new Button("Actualiser", Icons.of(Icons.REFRESH, 16));
        refresh.getStyleClass().add("btn-hero-ghost");
        refresh.setOnAction(e -> refresh());
        Button go = new Button("Supervision", Icons.of(Icons.TOPOLOGY, 16));
        go.getStyleClass().add("btn-hero");
        go.setOnAction(e -> App.navigate("reseau"));
        HBox actions = new HBox(8, go, refresh);
        VBox left = new VBox(6, eyebrow, heroTitle, heroText, spacer(6), actions);
        left.setPrefWidth(270);
        left.setMinWidth(220);
        HBox.setHgrow(left, Priority.SOMETIMES);

        gaugeSub.getStyleClass().add("hero-label");
        VBox gaugeBox = new VBox(8, gauge, gaugeSub);
        gaugeBox.setAlignment(Pos.CENTER);
        gaugeBox.setMinWidth(Region.USE_PREF_SIZE);

        Label revLabel = new Label("Encaissé ce mois-ci");
        revLabel.getStyleClass().add("hero-label");
        revenueFigure.getStyleClass().add("hero-figure");
        revenueTrend.setAlignment(Pos.CENTER_LEFT);
        spark.setMaxWidth(Double.MAX_VALUE);
        VBox revenue = new VBox(4, revLabel, revenueFigure, revenueTrend, spark);
        revenue.setMinWidth(190);
        revenue.setPrefWidth(240);
        HBox.setHgrow(revenue, Priority.ALWAYS);

        Label watch = new Label("Points d'attention");
        watch.getStyleClass().add("hero-label");
        VBox watchBox = new VBox(8, watch, chips);
        watchBox.setMinWidth(190);
        watchBox.setPrefWidth(210);

        HBox hero = new HBox(24, left, divider(), gaugeBox, divider(), revenue, divider(), watchBox);
        hero.getStyleClass().add("hero");
        hero.setAlignment(Pos.CENTER_LEFT);
        return hero;
    }

    private static Region spacer(double h) {
        Region r = new Region();
        r.setMinHeight(h);
        return r;
    }

    private static Region divider() {
        Region d = new Region();
        d.getStyleClass().add("hero-divider");
        d.setMaxHeight(Double.MAX_VALUE);
        return d;
    }

    private Node chip(Ikon icon, String tone, long value, String label, String target) {
        Label v = new Label(String.valueOf(value));
        v.getStyleClass().add("hero-chip-value");
        v.setMinWidth(Region.USE_PREF_SIZE);
        Label l = new Label(label);
        l.getStyleClass().add("hero-text");
        l.setMinWidth(0);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox row = new HBox(10, Icons.of(icon, 17), l, sp, v);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("hero-chip");
        if (value > 0) {
            row.getStyleClass().add(tone);
        }
        if (App.stage() != null) {
            row.setOnMouseClicked(e -> App.navigate(target));
        }
        return row;
    }

    private GridPane grid(double[] percents, Node... nodes) {
        GridPane g = new GridPane();
        g.setHgap(20);
        for (int i = 0; i < nodes.length; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(percents[i]);
            g.getColumnConstraints().add(c);
            g.add(nodes[i], i, 0);
            GridPane.setVgrow(nodes[i], Priority.ALWAYS);
            if (nodes[i] instanceof Region r) {
                r.setMaxHeight(Double.MAX_VALUE);
            }
        }
        return g;
    }

    @Override
    public void refresh() {
        Async.run(service::load, this::render);
    }

    private void render(Stats s) {
        long enLigne = s.equipementsParEtat().getOrDefault(EtatEquipement.EN_LIGNE, 0L);
        double dispo = s.totalEquipements() == 0 ? 0 : enLigne / (double) s.totalEquipements();
        gauge.set(dispo, s.totalEquipements() == 0 ? "—" : Math.round(dispo * 100) + "%");
        gaugeSub.setText(enLigne + " / " + s.totalEquipements() + " en ligne");

        List<String> attention = new ArrayList<>();
        if (s.alertesNonTraitees() > 0) attention.add(s.alertesNonTraitees() + " alerte(s) réseau");
        if (s.ticketsUrgents() > 0) attention.add(s.ticketsUrgents() + " ticket(s) urgent(s)");
        if (s.facturesEnRetard() > 0) attention.add(s.facturesEnRetard() + " facture(s) en retard");
        heroText.setText(attention.isEmpty()
                ? "Tout est sous contrôle : aucune alerte, aucun ticket urgent, aucune facture en retard."
                : "À traiter aujourd'hui : " + String.join(", ", attention) + ".");

        revenueFigure.setText(Fmt.moneyShort(s.revenuMois()));
        revenueTrend.getChildren().clear();
        if (s.revenuMoisPrecedent() > 0) {
            double r = (s.revenuMois() - s.revenuMoisPrecedent()) / s.revenuMoisPrecedent();
            Label t = new Label((r >= 0 ? "+" : "") + Fmt.percent(r), Icons.of(r >= 0 ? Icons.TREND_UP : Icons.TREND_DOWN, 13));
            t.getStyleClass().addAll("trend", r >= 0 ? "trend-up" : "trend-down");
            Label vs = new Label("vs " + Fmt.moneyShort(s.revenuMoisPrecedent()) + " le mois dernier");
            vs.getStyleClass().add("hero-text");
            revenueTrend.getChildren().addAll(t, vs);
        } else {
            Label vs = new Label("Mois en cours");
            vs.getStyleClass().add("hero-text");
            revenueTrend.getChildren().add(vs);
        }
        spark.setData(new ArrayList<>(s.revenusParMois().values()));
        Tooltip.install(spark, new Tooltip("Tendance des encaissements sur 12 mois"));

        chips.getChildren().setAll(
                chip(Icons.ALERTES, "alert", s.alertesNonTraitees(), "Alertes réseau", "reseau"),
                chip(Icons.TICKETS, "alert", s.ticketsUrgents(), "Tickets urgents", "tickets"),
                chip(Icons.FACTURES, "warn", s.facturesEnRetard(), "Factures échues", "factures"));

        clients.animate(s.totalClients(), v -> Fmt.number(Math.round(v)))
                .caption(s.clientsActifs() + " actifs · +" + s.nouveauxClientsMois() + " ce mois-ci");
        abonnements.animate(s.abonnementsActifs(), v -> Fmt.number(Math.round(v)))
                .caption(s.abonnementsSuspendus() + " suspendu(s) · " + s.abonnementsResilies() + " résilié(s)");
        encaisse.animate(s.revenuTotal(), v -> Fmt.number(Math.round(v))).unit("DH")
                .caption("depuis la mise en service");
        attente.animate(s.montantEnAttente(), v -> Fmt.number(Math.round(v))).unit("DH")
                .caption(s.facturesEnAttente() + " facture(s) · " + s.facturesEnRetard() + " en retard");

        renderRevenue(s.revenusParMois());
        renderOffres(s.abonnesParOffre());
        renderNetwork(s);
        renderInvoices(s.facturesParStatut());
        renderActivity(s.activites());
    }

    // ---- graphiques ---------------------------------------------------------------

    private void renderRevenue(Map<YearMonth, Double> data) {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number n) {
                return Fmt.compact(n.doubleValue());
            }

            @Override
            public Number fromString(String s) {
                return 0;
            }
        });
        y.setMinorTickVisible(false);
        AreaChart<String, Number> chart = new AreaChart<>(x, y);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setCreateSymbols(true);
        chart.getStyleClass().add("revenue-chart");
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Encaissements");
        x.setTickLabelRotation(0);
        boolean[] first = {true};
        data.forEach((m, v) -> {
            String mon = Fmt.capitalize(m.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, Fmt.FR).replace(".", ""));
            mon = mon.length() > 4 ? mon.substring(0, 4) : mon;
            String label = first[0] || m.getMonthValue() == 1 ? mon + " " + String.valueOf(m.getYear()).substring(2) : mon;
            first[0] = false;
            series.getData().add(new XYChart.Data<>(label, v));
        });
        chart.getData().add(series);
        List<YearMonth> months = new ArrayList<>(data.keySet());
        for (int i = 0; i < series.getData().size(); i++) {
            XYChart.Data<String, Number> d = series.getData().get(i);
            Tooltip tip = new Tooltip(Fmt.monthLong(months.get(i)) + "\n" + Fmt.money(d.getYValue().doubleValue()));
            tip.setShowDelay(Duration.millis(60));
            Tooltip.install(d.getNode(), tip);
        }
        revenueCard.content(chart, () -> valuesTable("Mois", "Montant encaissé",
                data.entrySet().stream().map(e -> new String[]{Fmt.monthLong(e.getKey()), Fmt.money(e.getValue())}).toList()))
                .bodyHeight(270);
    }

    private void renderOffres(Map<String, Long> data) {
        offresBody.getChildren().clear();
        if (data.isEmpty()) {
            offresBody.getChildren().add(emptyNote("Aucun abonnement actif."));
            return;
        }
        List<Map.Entry<String, Long>> sorted = data.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).toList();
        List<Viz.Part> parts = new ArrayList<>();
        long other = 0;
        for (int i = 0; i < sorted.size(); i++) {
            if (i < 7 || sorted.size() == 8) {
                parts.add(new Viz.Part(sorted.get(i).getKey(), sorted.get(i).getValue(), "cat-" + (i + 1)));
            } else {
                other += sorted.get(i).getValue();
            }
        }
        if (other > 0) {
            parts.add(new Viz.Part("Autres offres", other, "cat-8"));
        }
        offresBody.getChildren().add(Viz.donut(parts, 150, "abonnés actifs", v -> Fmt.number(Math.round(v)), true));
    }

    private Node valuesTable(String c1, String c2, List<String[]> rows) {
        GridPane g = new GridPane();
        g.getStyleClass().add("values-table");
        ColumnConstraints a = new ColumnConstraints();
        a.setPercentWidth(60);
        ColumnConstraints b = new ColumnConstraints();
        b.setPercentWidth(40);
        g.getColumnConstraints().addAll(a, b);
        Label h1 = new Label(c1);
        Label h2 = new Label(c2);
        h1.getStyleClass().add("values-head");
        h2.getStyleClass().add("values-head");
        h1.setMaxWidth(Double.MAX_VALUE);
        h2.setMaxWidth(Double.MAX_VALUE);
        g.addRow(0, h1, h2);
        int r = 1;
        for (String[] row : rows) {
            Label l1 = new Label(row[0]);
            Label l2 = new Label(row[1]);
            l1.getStyleClass().add("values-cell");
            l2.getStyleClass().addAll("values-cell", "num");
            l1.setMaxWidth(Double.MAX_VALUE);
            l2.setMaxWidth(Double.MAX_VALUE);
            g.addRow(r++, l1, l2);
        }
        javafx.scene.control.ScrollPane sp = new javafx.scene.control.ScrollPane(g);
        sp.setFitToWidth(true);
        sp.getStyleClass().add("transparent-scroll");
        return sp;
    }

    // ---- réseau ---------------------------------------------------------------

    private void renderNetwork(Stats s) {
        networkBody.getChildren().clear();
        long total = s.totalEquipements();
        List<Viz.Part> parts = List.of(
                new Viz.Part("En ligne", s.equipementsParEtat().getOrDefault(EtatEquipement.EN_LIGNE, 0L), "fill-success"),
                new Viz.Part("Surcharge", s.equipementsParEtat().getOrDefault(EtatEquipement.SURCHARGE, 0L), "fill-warning"),
                new Viz.Part("Maintenance", s.equipementsParEtat().getOrDefault(EtatEquipement.MAINTENANCE, 0L), "fill-info"),
                new Viz.Part("Hors ligne", s.equipementsParEtat().getOrDefault(EtatEquipement.HORS_LIGNE, 0L), "fill-danger"));
        networkBody.getChildren().add(Viz.segmentBar(parts, v -> Math.round(v) + " équipement(s)"));
        GridPane states = new GridPane();
        states.setHgap(10);
        states.setVgap(6);
        ColumnConstraints c0 = new ColumnConstraints();
        c0.setPercentWidth(50);
        states.getColumnConstraints().addAll(c0, c0);
        int i = 0;
        for (Viz.Part p : parts) {
            Region sw = new Region();
            sw.getStyleClass().addAll("legend-swatch", p.styleClass());
            Label n = new Label(p.name());
            n.getStyleClass().add("seg-legend-label");
            Label v = new Label(String.valueOf(Math.round(p.value())));
            v.getStyleClass().add("state-count");
            HBox cell = new HBox(7, sw, n, v);
            cell.setAlignment(Pos.CENTER_LEFT);
            states.add(cell, i % 2, i / 2);
            i++;
        }
        networkBody.getChildren().add(states);
        if (total == 0) {
            networkBody.getChildren().add(emptyNote("Aucun équipement supervisé."));
        }

        Label alertsTitle = new Label("Alertes à traiter · " + s.alertesNonTraitees());
        alertsTitle.getStyleClass().add("section-label");
        networkBody.getChildren().add(alertsTitle);
        if (s.dernieresAlertes().isEmpty()) {
            networkBody.getChildren().add(emptyNote("Aucune alerte en attente. Le réseau est stable."));
        }
        for (Alerte a : s.dernieresAlertes().subList(0, Math.min(3, s.dernieresAlertes().size()))) {
            StackPane ic = new StackPane(Icons.of(a.getNiveau() == NiveauAlerte.CRITIQUE ? Icons.ERROR
                    : a.getNiveau() == NiveauAlerte.AVERTISSEMENT ? Icons.WARNING : Icons.INFO, 15));
            ic.getStyleClass().addAll("icon-bubble-sm", "tone-" + Badge.tone(a.getNiveau()).name().toLowerCase());
            Label m = new Label(a.getMessage());
            m.getStyleClass().add("list-title");
            m.setWrapText(true);
            Label t = new Label(Fmt.label(a.getNiveau()) + " · " + Fmt.relative(a.getDate()));
            t.getStyleClass().add("list-sub");
            VBox texts = new VBox(1, m, t);
            HBox.setHgrow(texts, Priority.ALWAYS);
            HBox row = new HBox(10, ic, texts);
            row.setAlignment(Pos.TOP_LEFT);
            networkBody.getChildren().add(row);
        }
    }

    // ---- factures ---------------------------------------------------------------

    private void renderInvoices(Map<StatutFacture, Bucket> data) {
        invoicesBody.getChildren().clear();
        long total = data.values().stream().mapToLong(Bucket::nombre).sum();
        if (total == 0) {
            invoicesBody.getChildren().add(emptyNote("Aucune facture émise pour le moment."));
            return;
        }
        double paid = data.getOrDefault(StatutFacture.PAYEE, new Bucket(0, 0)).nombre() / (double) total;
        Label big = new Label(Fmt.percent(paid));
        big.getStyleClass().add("big-number");
        Label cap = new Label("des factures sont soldées");
        cap.getStyleClass().add("muted");
        HBox head = new HBox(10, big, cap);
        head.setAlignment(Pos.BASELINE_LEFT);
        invoicesBody.getChildren().add(head);

        StatutFacture[] order = {StatutFacture.PAYEE, StatutFacture.PARTIELLE, StatutFacture.IMPAYEE};
        List<Viz.Part> parts = new ArrayList<>();
        for (StatutFacture st : order) {
            parts.add(new Viz.Part(Fmt.label(st), data.getOrDefault(st, new Bucket(0, 0)).nombre(),
                    "fill-" + Badge.tone(st).name().toLowerCase()));
        }
        invoicesBody.getChildren().add(Viz.segmentBar(parts, v -> Math.round(v) + " facture(s)"));

        VBox rows = new VBox(2);
        for (StatutFacture st : order) {
            Bucket b = data.getOrDefault(st, new Bucket(0, 0));
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label n = new Label(Fmt.number(b.nombre()));
            n.getStyleClass().add("legend-value");
            Label amount = new Label(Fmt.moneyShort(b.montant()));
            amount.getStyleClass().add("legend-share");
            amount.setMinWidth(90);
            HBox row = new HBox(10, Badge.of(st), sp, n, amount);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("legend-row");
            rows.getChildren().add(row);
        }
        invoicesBody.getChildren().add(rows);
        Label note = new Label("Nombre de factures et montants facturés (TTC).");
        note.getStyleClass().add("muted-small");
        invoicesBody.getChildren().add(note);
    }

    // ---- activité ---------------------------------------------------------

    private void renderActivity(List<JournalActivite> list) {
        activityBody.getChildren().clear();
        if (list.isEmpty()) {
            activityBody.getChildren().add(emptyNote("Aucune activité enregistrée."));
            return;
        }
        List<JournalActivite> shown = list.subList(0, Math.min(6, list.size()));
        for (int i = 0; i < shown.size(); i++) {
            JournalActivite j = shown.get(i);
            String who = j.getUtilisateur() == null ? "Système" : j.getUtilisateur().getNom();
            Label action = new Label(j.getAction());
            action.getStyleClass().add("list-title");
            action.setWrapText(true);
            Label meta = new Label(who + " · " + Fmt.relative(j.getDate()));
            meta.getStyleClass().add("list-sub");
            VBox texts = new VBox(2, action, meta);
            texts.setPadding(new Insets(0, 0, 14, 0));
            HBox.setHgrow(texts, Priority.ALWAYS);
            Region dot = new Region();
            dot.getStyleClass().add("timeline-dot");
            Region line = new Region();
            line.getStyleClass().add("timeline-line");
            VBox.setVgrow(line, Priority.ALWAYS);
            line.setVisible(i < shown.size() - 1);
            VBox rail = new VBox(2, dot, line);
            rail.setAlignment(Pos.TOP_CENTER);
            rail.setPadding(new Insets(4, 0, 0, 0));
            rail.setMinWidth(12);
            HBox row = new HBox(12, rail, texts);
            activityBody.getChildren().add(row);
        }
    }

    static Label emptyNote(String text) {
        Label l = new Label(text, Icons.of(Icons.INFO, 16));
        l.getStyleClass().add("empty-note");
        l.setWrapText(true);
        return l;
    }
}

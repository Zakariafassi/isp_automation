package com.isp.ui.pages;

import com.isp.model.ModePaiement;
import com.isp.model.Paiement;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.FacturationService;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.DataTable;
import com.isp.ui.components.DataTable.RowAction;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.Icons;
import com.isp.ui.components.Panel;
import com.isp.ui.components.Toast;
import com.isp.ui.components.Viz;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Historique des encaissements : registre du mois, répartition par mode de paiement, journal détaillé. */
public class PaiementsPage extends Page {

    private final FacturationService service = new FacturationService();
    private final DataTable<Paiement> table = new DataTable<>();
    private final ComboBox<YearMonth> moisFilter;
    private final Label monthTitle = new Label();
    private final Label monthValue = new Label("—");
    private final Label monthCount = new Label();
    private final Label avgValue = new Label("—");
    private final Viz.Sparkline spark = new Viz.Sparkline(260, 56);
    private final VBox modes = new VBox(10);

    public PaiementsPage() {
        super(Session.isClient() ? "Mes paiements" : "Paiements",
                Session.isClient() ? "Historique de vos règlements." : "Historique de tous les encaissements enregistrés.");
        boolean client = Session.isClient();
        if (Session.has(Permission.PAIEMENTS_EDIT)) {
            headerAction("Enregistrer un paiement", Icons.ADD, true, () -> FacturesPage.openPaiement(null, this::refresh));
        }
        table.searchPrompt(client ? "N° de facture..." : "Client, n° de facture...")
                .searchBy(p -> p.getFacture().getNumero() + " " + p.getFacture().getAbonnement().getClient().getNom())
                .exportName("paiements")
                .emptyMessage("Aucun paiement", "Aucun encaissement ne correspond à vos critères.");
        table.column("Date", Paiement::getDate, Fmt::date, 110);
        table.nodeColumn("Facture", p -> p.getFacture().getNumero(), p -> {
            Label n = new Label(p.getFacture().getNumero());
            n.getStyleClass().add("cell-mono");
            Label s = new Label(Fmt.periode(p.getFacture().getPeriode()));
            s.getStyleClass().add("cell-sub");
            return new VBox(1, n, s);
        }, p -> p.getFacture().getNumero(), 180);
        if (!client) {
            table.titleColumn("Client", p -> p.getFacture().getAbonnement().getClient().getNom(), null, true, 220);
        }
        table.nodeColumn("Mode", Paiement::getMode, p -> {
            Label l = new Label(Fmt.label(p.getMode()), Icons.of(icon(p.getMode()), 16));
            l.getStyleClass().add("chip");
            return l;
        }, p -> Fmt.label(p.getMode()), 160);
        table.column("Montant", Paiement::getMontant, Fmt::money, 130).getStyleClass().add("figure");

        table.addFilter("Tous les modes", Arrays.asList(ModePaiement.values()), Fmt::label, (p, m) -> p.getMode() == m);
        moisFilter = table.addFilter("Tous les mois", new ArrayList<YearMonth>(), Fmt::monthLong,
                (p, m) -> YearMonth.from(p.getDate()).equals(m));
        table.enableExport();

        if (Session.has(Permission.PAIEMENTS_EDIT)) {
            table.rowActions(1, List.of(RowAction.of("Annuler ce paiement", Icons.CANCEL, this::cancel).danger()));
        }

        GridPane g = new GridPane();
        g.setHgap(20);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(46);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(54);
        g.getColumnConstraints().addAll(c1, c2);
        Panel ledger = new Panel("Registre du mois", null).icon(Icons.REVENUE).body(buildLedger());
        Panel byMode = new Panel("Modes de paiement", "Montants encaissés sur tout l'historique").icon(Icons.PAIEMENTS).body(modes);
        g.add(ledger, 0, 0);
        g.add(byMode, 1, 0);
        content.getChildren().addAll(g, table);
    }

    private Node buildLedger() {
        monthTitle.getStyleClass().add("metric-label");
        monthValue.getStyleClass().add("big-number");
        monthCount.getStyleClass().add("metric-caption");
        VBox left = new VBox(4, monthTitle, monthValue, monthCount);
        Label al = new Label("Paiement moyen");
        al.getStyleClass().add("metric-label");
        avgValue.getStyleClass().add("state-count");
        VBox right = new VBox(4, al, avgValue);
        right.setAlignment(Pos.TOP_RIGHT);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox top = new HBox(left, sp, right);
        Label trend = new Label("Encaissements des 12 derniers mois");
        trend.getStyleClass().add("muted-small");
        spark.setMaxWidth(Double.MAX_VALUE);
        Tooltip.install(spark, new Tooltip("Montants encaissés par mois (12 derniers mois)"));
        return new VBox(12, top, spark, trend);
    }

    private static Ikon icon(ModePaiement m) {
        return switch (m) {
            case CARTE -> org.kordamp.ikonli.materialdesign2.MaterialDesignC.CREDIT_CARD_OUTLINE;
            case VIREMENT -> org.kordamp.ikonli.materialdesign2.MaterialDesignB.BANK_TRANSFER;
            case ESPECES -> Icons.REVENUE;
            case CHEQUE -> org.kordamp.ikonli.materialdesign2.MaterialDesignC.CHECKBOOK;
        };
    }

    @Override
    public void refresh() {
        Async.run(service::findPaiements, list -> {
            YearMonth sel = moisFilter.getValue();
            List<YearMonth> months = list.stream().map(p -> YearMonth.from(p.getDate())).distinct()
                    .sorted((a, b) -> b.compareTo(a)).toList();
            moisFilter.getItems().setAll((YearMonth) null);
            moisFilter.getItems().addAll(months);
            moisFilter.setValue(months.contains(sel) ? sel : null);
            table.setItems(list);

            YearMonth now = YearMonth.now();
            List<Paiement> thisMonth = list.stream().filter(p -> YearMonth.from(p.getDate()).equals(now)).toList();
            double sum = thisMonth.stream().mapToDouble(Paiement::getMontant).sum();
            monthTitle.setText(Fmt.monthLong(now));
            monthValue.setText(Fmt.moneyShort(sum));
            monthCount.setText(thisMonth.size() + " paiement(s) ce mois-ci · " + list.size() + " au total");
            double avg = list.isEmpty() ? 0 : list.stream().mapToDouble(Paiement::getMontant).average().orElse(0);
            avgValue.setText(Fmt.money(avg));

            Map<YearMonth, Double> byMonth = new LinkedHashMap<>();
            for (int i = 11; i >= 0; i--) {
                byMonth.put(now.minusMonths(i), 0.0);
            }
            list.forEach(p -> byMonth.computeIfPresent(YearMonth.from(p.getDate()), (k, v) -> v + p.getMontant()));
            spark.setData(new ArrayList<>(byMonth.values()));
            renderModes(list);
        });
    }

    private void renderModes(List<Paiement> list) {
        modes.getChildren().clear();
        double total = list.stream().mapToDouble(Paiement::getMontant).sum();
        for (ModePaiement m : ModePaiement.values()) {
            List<Paiement> in = list.stream().filter(p -> p.getMode() == m).toList();
            double amount = in.stream().mapToDouble(Paiement::getMontant).sum();
            double share = total == 0 ? 0 : amount / total;
            StackPane ic = new StackPane(Icons.of(icon(m), 16));
            ic.getStyleClass().add("panel-icon");
            Label name = new Label(Fmt.label(m));
            name.getStyleClass().add("list-title");
            name.setMinWidth(110);
            Region track = new Region();
            track.getStyleClass().addAll("segment-part", "fill-track");
            Region fill = new Region();
            fill.getStyleClass().addAll("segment-part", "fill-primary");
            StackPane bar = new StackPane(track, fill);
            StackPane.setAlignment(fill, Pos.CENTER_LEFT);
            bar.setMaxHeight(10);
            track.setMaxHeight(10);
            fill.setMaxHeight(10);
            fill.maxWidthProperty().bind(bar.widthProperty().multiply(share));
            HBox.setHgrow(bar, Priority.ALWAYS);
            Label value = new Label(Fmt.moneyShort(amount));
            value.getStyleClass().add("legend-value");
            value.setMinWidth(90);
            value.setAlignment(Pos.CENTER_RIGHT);
            Label pct = new Label(Fmt.percent(share));
            pct.getStyleClass().add("legend-share");
            HBox row = new HBox(12, ic, name, bar, value, pct);
            row.setAlignment(Pos.CENTER_LEFT);
            Tooltip.install(row, new Tooltip(Fmt.label(m) + " : " + in.size() + " paiement(s), " + Fmt.money(amount)));
            modes.getChildren().add(row);
        }
    }

    private void cancel(Paiement p) {
        if (!Dialogs.confirm("Annuler le paiement", "Annuler le paiement de " + Fmt.money(p.getMontant()) + " sur la facture "
                + p.getFacture().getNumero() + " ? Le statut de la facture sera recalculé.", "Annuler le paiement", true)) {
            return;
        }
        Async.exec(() -> service.annulerPaiement(p), () -> {
            Toast.success("Paiement annulé.");
            refresh();
        });
    }
}

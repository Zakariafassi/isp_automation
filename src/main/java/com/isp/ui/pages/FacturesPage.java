package com.isp.ui.pages;

import com.isp.model.Facture;
import com.isp.model.ModePaiement;
import com.isp.model.Paiement;
import com.isp.model.StatutFacture;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.FacturationService;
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
import com.isp.ui.components.BrandMark;
import com.isp.ui.components.Panel;
import com.isp.ui.components.Toast;
import com.isp.ui.components.Viz;
import javafx.geometry.Pos;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Facturation : génération mensuelle, suivi des statuts, encaissements. */
public class FacturesPage extends Page {

    private final FacturationService service = new FacturationService();
    private final DataTable<Facture> table = new DataTable<>();
    private final ComboBox<String> periodeFilter;
    private final Viz.RingGauge rate = new Viz.RingGauge(108, 10, "recouvré");
    private final Label totalValue = new Label("—");
    private final Label totalSub = new Label();
    private final VBox collection = new VBox(14);

    public FacturesPage() {
        super(Session.isClient() ? "Mes factures" : "Factures",
                Session.isClient() ? "Historique de vos factures mensuelles." : "Factures mensuelles des abonnements et suivi des encaissements.");
        boolean client = Session.isClient();
        if (Session.has(Permission.FACTURES_EDIT)) {
            headerAction("Générer les factures", Icons.GENERATE, true, this::generate);
        }
        Label tl = new Label(client ? "Total facturé" : "Montant total facturé");
        tl.getStyleClass().add("metric-label");
        totalValue.getStyleClass().add("big-number");
        totalSub.getStyleClass().add("metric-caption");
        VBox totalBox = new VBox(4, tl, totalValue, totalSub);
        totalBox.setMinWidth(Region.USE_PREF_SIZE);
        HBox.setHgrow(collection, Priority.ALWAYS);
        Region div = new Region();
        div.getStyleClass().add("metric-divider");
        div.setMaxHeight(Double.MAX_VALUE);
        HBox recap = new HBox(24, rate, totalBox, div, collection);
        recap.setAlignment(Pos.CENTER_LEFT);
        Panel kpis = new Panel("Recouvrement", null).icon(Icons.REVENUE).body(recap);

        table.searchPrompt(client ? "N° de facture, période..." : "N° de facture, client, offre...")
                .searchBy(f -> f.getNumero() + " " + f.getAbonnement().getClient().getNom() + " " + f.getAbonnement().getOffre().getNom()
                        + " " + Fmt.periode(f.getPeriode()))
                .exportName("factures")
                .emptyMessage("Aucune facture", "Générez les factures du mois pour les abonnements actifs.")
                .onOpen(FacturesPage::showDetail);
        table.nodeColumn("Facture", Facture::getNumero, f -> {
            Label n = new Label(f.getNumero());
            n.getStyleClass().add("cell-mono");
            Label o = new Label(f.getAbonnement().getOffre().getNom());
            o.getStyleClass().add("cell-sub");
            return new VBox(1, n, o);
        }, Facture::getNumero, 160);
        if (!client) {
            table.titleColumn("Client", f -> f.getAbonnement().getClient().getNom(), null, true, 195);
        }
        table.column("Période", Facture::getPeriode, Fmt::periodeShort, 100);
        table.column("Échéance", Facture::getDateEcheance, Fmt::date, 112);
        table.column("Montant", Facture::getMontant, Fmt::money, 100).getStyleClass().add("figure");
        table.nodeColumn("Réglé", Facture::getMontantPaye, f -> {
            ProgressBar pb = new ProgressBar(f.getMontant() == 0 ? 0 : f.getMontantPaye() / f.getMontant());
            pb.setPrefWidth(56);
            pb.getStyleClass().addAll("load-bar", f.estPayee() ? "load-low" : f.getMontantPaye() > 0 ? "load-mid" : "load-high");
            Label l = new Label(Fmt.money(f.getMontantPaye()));
            l.getStyleClass().add("cell-sub");
            VBox v = new VBox(3, l, pb);
            v.setAlignment(Pos.CENTER_LEFT);
            return v;
        }, f -> Fmt.money(f.getMontantPaye()), 120);
        table.column("Reste", Facture::getResteAPayer, Fmt::money, 100).getStyleClass().add("figure");
        table.nodeColumn("Statut", Facture::getStatut, f -> {
            HBox h = new HBox(6, Badge.of(f.getStatut()));
            if (f.estEnRetard()) {
                h.getChildren().add(Badge.of("En retard", Badge.Tone.DANGER));
            }
            h.setAlignment(Pos.CENTER_LEFT);
            return h;
        }, f -> Fmt.label(f.getStatut()) + (f.estEnRetard() ? " (en retard)" : ""), 190);

        table.addFilter("Tous les statuts", Arrays.asList(StatutFacture.values()), Fmt::label, (f, s) -> f.getStatut() == s);
        periodeFilter = table.addFilter("Toutes les périodes", new ArrayList<String>(), Fmt::periode, (f, p) -> f.getPeriode().equals(p));
        table.addFilter("Toutes les échéances", List.of(Boolean.TRUE), b -> "En retard uniquement", (f, b) -> f.estEnRetard());
        table.enableExport();

        List<RowAction<Facture>> actions = new ArrayList<>();
        actions.add(RowAction.of("Détail de la facture", Icons.VIEW, FacturesPage::showDetail));
        if (Session.has(Permission.PAIEMENTS_EDIT)) {
            actions.add(RowAction.<Facture>of("Enregistrer un paiement", Icons.PAIEMENTS, f -> openPaiement(f, this::refresh))
                    .when(f -> !f.estPayee()));
        }
        if (Session.has(Permission.FACTURES_EDIT)) {
            actions.add(RowAction.<Facture>of("Supprimer", Icons.DELETE, this::delete).when(f -> f.getPaiements().isEmpty()).danger());
        }
        table.rowActions(2, actions);
        content.getChildren().addAll(kpis, table);
    }

    @Override
    public void refresh() {
        Async.run(service::findFactures, list -> {
            String sel = periodeFilter.getValue();
            List<String> periodes = list.stream().map(Facture::getPeriode).distinct().sorted((a, b) -> b.compareTo(a)).toList();
            periodeFilter.getItems().setAll((String) null);
            periodeFilter.getItems().addAll(periodes);
            periodeFilter.setValue(periodes.contains(sel) ? sel : null);
            table.setItems(list);

            double t = list.stream().mapToDouble(Facture::getMontant).sum();
            double e = list.stream().mapToDouble(Facture::getMontantPaye).sum();
            long late = list.stream().filter(Facture::estEnRetard).count();
            double lateAmount = list.stream().filter(Facture::estEnRetard).mapToDouble(Facture::getResteAPayer).sum();
            double pending = Math.max(0, t - e - lateAmount);
            long open = list.stream().filter(f -> !f.estPayee()).count();
            rate.set(t == 0 ? 0 : e / t, t == 0 ? "—" : Math.round(100 * e / t) + "%");
            totalValue.setText(Fmt.moneyShort(t));
            totalSub.setText(list.size() + " facture(s) émise(s)");
            List<Viz.Part> parts = List.of(
                    new Viz.Part("Encaissé", e, "fill-success"),
                    new Viz.Part("En attente (non échu)", pending, "fill-warning"),
                    new Viz.Part("En retard", lateAmount, "fill-danger"));
            collection.getChildren().setAll(Viz.segmentBar(parts, Fmt::moneyShort),
                    Viz.segmentLegend(parts, p -> Fmt.moneyShort(p.value()), p -> switch (p.styleClass()) {
                        case "fill-success" -> list.stream().filter(Facture::estPayee).count() + " facture(s) soldée(s)";
                        case "fill-warning" -> (open - late) + " facture(s) à échoir";
                        default -> late + " facture(s) à relancer";
                    }));
            setSubtitle((Session.isClient() ?"Historique de vos factures mensuelles · " : "Factures mensuelles et suivi des encaissements · ")
                    + open + " non soldée(s)");
        });
    }

    private void generate() {
        YearMonth now = YearMonth.now();
        List<YearMonth> choices = new ArrayList<>();
        for (int i = -1; i <= 5; i++) {
            choices.add(now.minusMonths(i));
        }
        FormDialog f = new FormDialog(Icons.GENERATE, "Générer les factures",
                "Une facture est créée pour chaque abonnement actif couvrant la période. Les périodes déjà facturées sont ignorées (aucun doublon).",
                "Générer");
        ComboBox<YearMonth> periode = f.combo("Période", choices, now, Fmt::monthLong, true, true);
        FacturationService.Generation[] result = new FacturationService.Generation[1];
        f.show(() -> result[0] = service.genererFactures(periode.getValue()), () -> {
            FacturationService.Generation g = result[0];
            if (g.creees() == 0) {
                Toast.info("Aucune nouvelle facture : " + g.dejaFacturees() + " abonnement(s) déjà facturé(s) pour cette période.");
            } else {
                Toast.success(g.creees() + " facture(s) générée(s) pour " + Fmt.moneyShort(g.montantTotal())
                        + (g.dejaFacturees() > 0 ? " · " + g.dejaFacturees() + " déjà existante(s)" : ""));
            }
            refresh();
        });
    }

    private void delete(Facture f) {
        if (!Dialogs.confirm("Supprimer la facture", "Supprimer définitivement la facture " + f.getNumero() + " ?", "Supprimer", true)) {
            return;
        }
        Async.exec(() -> service.supprimerFacture(f), () -> {
            Toast.success("Facture supprimée.");
            refresh();
        });
    }

    /** Formulaire d'encaissement ; si {@code facture} est nul, l'utilisateur choisit parmi les factures non soldées. */
    public static void openPaiement(Facture facture, Runnable after) {
        if (facture != null) {
            showPaiement(facture, List.of(), after);
            return;
        }
        Async.run(() -> new FacturationService().findNonSoldees(), list -> {
            if (list.isEmpty()) {
                Toast.info("Toutes les factures sont soldées.");
                return;
            }
            showPaiement(null, list, after);
        });
    }

    private static void showPaiement(Facture fixed, List<Facture> choices, Runnable after) {
        FormDialog f = new FormDialog(Icons.PAIEMENTS, "Enregistrer un paiement",
                fixed == null ? "Sélectionnez la facture réglée par le client."
                        : fixed.getNumero() + " · " + fixed.getAbonnement().getClient().getNom() + " · reste "
                        + Fmt.money(fixed.getResteAPayer()), "Enregistrer le paiement");
        ComboBox<Facture> facture = null;
        if (fixed == null) {
            facture = f.combo("Facture", choices, null, x -> x.getNumero() + " — " + x.getAbonnement().getClient().getNom()
                    + " — reste " + Fmt.money(x.getResteAPayer()), true, true);
        }
        TextField montant = f.text("Montant (DH)", fixed == null ? "" : String.format(Locale.FRANCE, "%.2f", fixed.getResteAPayer()),
                "0,00", true, false);
        ComboBox<ModePaiement> mode = f.combo("Mode de paiement", Arrays.asList(ModePaiement.values()), ModePaiement.CARTE,
                Fmt::label, true, false);
        DatePicker date = f.date("Date du paiement", LocalDate.now(), true, false);
        f.note("Un paiement partiel passe la facture au statut « Partielle » ; le solde la passe à « Payée ».");
        if (facture != null) {
            facture.valueProperty().addListener((o, a, b) -> {
                if (b != null) {
                    montant.setText(String.format(Locale.FRANCE, "%.2f", b.getResteAPayer()));
                }
            });
        }
        ComboBox<Facture> box = facture;
        f.show(() -> {
            Facture target = fixed != null ? fixed : box.getValue();
            if (target == null) {
                throw new com.isp.service.ValidationException("Choisissez une facture.");
            }
            new FacturationService().enregistrerPaiement(target.getId(), FormDialog.parseDouble(montant.getText(), "Montant"),
                    mode.getValue(), date.getValue());
        }, () -> {
            Toast.success("Paiement enregistré.");
            App.refreshNavBadges();
            after.run();
        });
    }

    /** Aperçu de la facture façon document. */
    public static void showDetail(Facture f) {
        Dialog<ButtonType> d = Dialogs.base(new Dialog<>());
        javafx.scene.layout.Pane logo = BrandMark.of(42);
        Label company = new Label(App.NAME);
        company.getStyleClass().add("invoice-company");
        Label tag = new Label("Fournisseur d'accès à Internet");
        tag.getStyleClass().add("muted-small");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label title = new Label("FACTURE");
        title.getStyleClass().add("invoice-title");
        Label num = new Label(f.getNumero());
        num.getStyleClass().add("muted");
        VBox right = new VBox(2, title, num, Badge.of(f.getStatut()));
        right.setAlignment(Pos.TOP_RIGHT);
        HBox head = new HBox(12, logo, new VBox(2, company, tag), sp, right);
        head.setAlignment(Pos.TOP_LEFT);

        HBox parties = new HBox(16,
                block("Facturé à", f.getAbonnement().getClient().getNom() + "\n" + Fmt.orDash(f.getAbonnement().getClient().getEmail())),
                block("Période", Fmt.periode(f.getPeriode())),
                block("Émise le", Fmt.date(f.getDateEmission())),
                block("Échéance", Fmt.date(f.getDateEcheance()) + (f.estEnRetard() ? "\nEn retard" : "")));

        GridPane lines = new GridPane();
        lines.getStyleClass().add("invoice-lines");
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setHgrow(Priority.ALWAYS);
        lines.getColumnConstraints().addAll(c1, new ColumnConstraints(110), new ColumnConstraints(130));
        lines.addRow(0, head("Désignation"), head("Qté"), head("Montant"));
        lines.addRow(1, cell("Abonnement " + f.getAbonnement().getOffre().getNom() + " — " + Fmt.periode(f.getPeriode())),
                cell("1 mois"), cell(Fmt.money(f.getMontant())));

        VBox totals = new VBox(6,
                totalRow("Total", Fmt.money(f.getMontant()), false),
                totalRow("Déjà réglé", Fmt.money(f.getMontantPaye()), false),
                totalRow("Reste à payer", Fmt.money(f.getResteAPayer()), true));
        totals.setMaxWidth(300);
        HBox totalsBox = new HBox(totals);
        totalsBox.setAlignment(Pos.CENTER_RIGHT);

        VBox pays = new VBox(8);
        Label pt = new Label("Paiements reçus");
        pt.getStyleClass().add("section-label");
        pays.getChildren().add(pt);
        if (f.getPaiements().isEmpty()) {
            pays.getChildren().add(DashboardPage.emptyNote("Aucun paiement enregistré."));
        }
        for (Paiement p : f.getPaiements()) {
            Region s2 = new Region();
            HBox.setHgrow(s2, Priority.ALWAYS);
            Label amount = new Label(Fmt.money(p.getMontant()));
            amount.getStyleClass().add("metric-value");
            HBox row = new HBox(10, Badge.of(p.getMode()), new Label(Fmt.date(p.getDate())), s2, amount);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("activity-row");
            pays.getChildren().add(row);
        }

        VBox doc = new VBox(22, head, parties, lines, totalsBox, pays);
        doc.getStyleClass().add("invoice-doc");
        doc.setPrefWidth(720);
        d.getDialogPane().setContent(doc);
        ButtonType close = new ButtonType("Fermer", ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().add(close);
        d.getDialogPane().lookupButton(close).getStyleClass().add("btn-secondary");
        d.show();
    }

    private static VBox block(String label, String value) {
        Label l = new Label(label.toUpperCase(Fmt.FR));
        l.getStyleClass().add("info-label");
        Label v = new Label(value);
        v.getStyleClass().add("info-value");
        VBox b = new VBox(4, l, v);
        b.getStyleClass().add("info-tile");
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setPrefWidth(160);
        return b;
    }

    private static Label head(String t) {
        Label l = new Label(t);
        l.getStyleClass().add("values-head");
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    private static Label cell(String t) {
        Label l = new Label(t);
        l.getStyleClass().add("values-cell");
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    private static HBox totalRow(String label, String value, boolean strong) {
        Label l = new Label(label);
        Label v = new Label(value);
        Region s = new Region();
        HBox.setHgrow(s, Priority.ALWAYS);
        HBox h = new HBox(l, s, v);
        h.getStyleClass().add(strong ? "total-row-strong" : "total-row");
        return h;
    }
}

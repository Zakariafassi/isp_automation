package com.isp.ui.pages;

import com.isp.model.JournalActivite;
import com.isp.service.JournalService;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.DataTable;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.MetricStrip;
import com.isp.ui.components.Viz;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Journal d'activité : traçabilité des actions sensibles, avec un aperçu du volume d'activité. */
public class JournalPage extends Page {

    private final JournalService service = new JournalService();
    private final DataTable<JournalActivite> table = new DataTable<>();
    private final MetricStrip strip = new MetricStrip();
    private final MetricStrip.Metric today = strip.add("Aujourd'hui", "primary");
    private final MetricStrip.Metric week = strip.add("7 derniers jours", "info");
    private final MetricStrip.Metric users = strip.add("Utilisateurs actifs (7 j)", "success");
    private final MetricStrip.Metric trend = strip.add("Activité sur 14 jours", "neutral");
    private final Viz.Sparkline spark = new Viz.Sparkline(200, 40);

    public JournalPage() {
        super("Journal d'activité", "Traçabilité : qui a fait quoi, et quand.");
        table.searchPrompt("Action, utilisateur...")
                .searchBy(j -> j.getAction() + " " + name(j))
                .exportName("journal-activite");
        table.nodeColumn("Date", JournalActivite::getDate, j -> {
            Label rel = new Label(Fmt.relative(j.getDate()));
            rel.getStyleClass().add("cell-title");
            Label abs = new Label(Fmt.dateTime(j.getDate()));
            abs.getStyleClass().add("cell-sub");
            return new VBox(1, rel, abs);
        }, j -> Fmt.dateTime(j.getDate()), 150);
        table.titleColumn("Utilisateur", this::name, j -> j.getUtilisateur() == null ? null : Fmt.label(j.getUtilisateur().getRole()), true, 230);
        table.textColumn("Action", JournalActivite::getAction, 520);
        table.addFilter("Toute la période", List.of(1, 7, 30), d -> d == 1 ? "Aujourd'hui" : d + " derniers jours",
                (j, d) -> j.getDate() != null && !j.getDate().toLocalDate().isBefore(LocalDate.now().minusDays(d - 1L)));
        table.enableExport();
        trend.value("").extra(spark);
        Tooltip.install(spark, new Tooltip("Nombre d'actions par jour sur les 14 derniers jours"));
        content.getChildren().addAll(strip, table);
    }

    private String name(JournalActivite j) {
        return j.getUtilisateur() == null ? "Système" : j.getUtilisateur().getNom();
    }

    @Override
    public void refresh() {
        Async.run(service::findAll, list -> {
            table.setItems(list);
            LocalDate now = LocalDate.now();
            long t = list.stream().filter(j -> j.getDate() != null && j.getDate().toLocalDate().equals(now)).count();
            List<JournalActivite> last7 = list.stream()
                    .filter(j -> j.getDate() != null && !j.getDate().toLocalDate().isBefore(now.minusDays(6))).toList();
            long distinct = last7.stream().map(j -> j.getUtilisateur() == null ? null : j.getUtilisateur().getId())
                    .filter(Objects::nonNull).distinct().count();
            today.value(String.valueOf(t)).caption("action(s) enregistrée(s)");
            week.value(String.valueOf(last7.size())).caption("soit " + Math.round(last7.size() / 7.0) + " par jour en moyenne");
            users.value(String.valueOf(distinct)).caption("compte(s) ayant agi");
            Map<LocalDate, Double> perDay = new LinkedHashMap<>();
            for (int i = 13; i >= 0; i--) {
                perDay.put(now.minusDays(i), 0.0);
            }
            list.forEach(j -> {
                if (j.getDate() != null) perDay.computeIfPresent(j.getDate().toLocalDate(), (k, v) -> v + 1);
            });
            spark.setData(new ArrayList<>(perDay.values()));
            setSubtitle(list.size() + " action(s) enregistrée(s) · traçabilité de toutes les opérations sensibles.");
        });
    }
}

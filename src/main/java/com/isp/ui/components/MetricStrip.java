package com.isp.ui.components;

import com.isp.ui.App;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.function.DoubleFunction;

/**
 * Bandeau d'indicateurs : plusieurs mesures dans un seul panneau, séparées par des filets
 * (plutôt qu'une rangée de cartes identiques).
 */
public class MetricStrip extends HBox {

    public MetricStrip() {
        getStyleClass().add("metric-strip");
        setAlignment(Pos.CENTER_LEFT);
    }

    public Metric add(String label, String tone) {
        if (!getChildren().isEmpty()) {
            Region d = new Region();
            d.getStyleClass().add("metric-divider");
            d.setMaxHeight(Double.MAX_VALUE);
            HBox.setMargin(d, new javafx.geometry.Insets(14, 0, 14, 0));
            getChildren().add(d);
        }
        Metric m = new Metric(label, tone);
        HBox.setHgrow(m, Priority.ALWAYS);
        getChildren().add(m);
        return m;
    }

    /** Une mesure du bandeau. */
    public static class Metric extends VBox {

        private final Label value = new Label("—");
        private final Label unit = new Label();
        private final Label caption = new Label();
        private final HBox footer = new HBox(6);
        private final HBox head;

        Metric(String label, String tone) {
            getStyleClass().add("metric");
            Region dot = new Region();
            dot.getStyleClass().addAll("metric-dot", "dot-" + tone);
            Label l = new Label(label);
            l.getStyleClass().add("metric-label");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            FontIcon go = Icons.of(Icons.NEXT, 16, "metric-go");
            head = new HBox(8, dot, l, sp, go);
            head.setAlignment(Pos.CENTER_LEFT);
            go.setVisible(false);
            value.getStyleClass().add("metric-value");
            unit.getStyleClass().add("metric-unit");
            unit.setManaged(false);
            HBox valueRow = new HBox(6, value, unit);
            valueRow.setAlignment(Pos.BASELINE_LEFT);
            caption.getStyleClass().add("metric-caption");
            caption.setWrapText(true);
            footer.setAlignment(Pos.CENTER_LEFT);
            footer.getChildren().add(caption);
            setSpacing(6);
            getChildren().addAll(head, valueRow, footer);
            setMinWidth(150);
            setMaxWidth(Double.MAX_VALUE);
        }

        /** Rend la mesure cliquable : ouvre une page de l'application. */
        public Metric navigate(String pageKey) {
            if (App.stage() != null) {
                getStyleClass().add("clickable");
                head.getChildren().get(head.getChildren().size() - 1).setVisible(true);
                setOnMouseClicked(e -> App.navigate(pageKey));
            }
            return this;
        }

        public Metric onClick(Runnable r) {
            getStyleClass().add("clickable");
            setOnMouseClicked(e -> r.run());
            return this;
        }

        public Metric value(String v) {
            value.setText(v);
            boolean show = v != null && !v.isEmpty();
            value.getParent().setVisible(show);
            value.getParent().setManaged(show);
            return this;
        }

        public Metric unit(String u) {
            unit.setText(u);
            unit.setManaged(u != null && !u.isEmpty());
            return this;
        }

        public Metric animate(double target, DoubleFunction<String> format) {
            SimpleDoubleProperty p = new SimpleDoubleProperty(0);
            p.addListener((o, a, b) -> value.setText(format.apply(b.doubleValue())));
            value.setText(format.apply(0));
            new Timeline(new KeyFrame(Duration.millis(650), new KeyValue(p, target, Interpolator.EASE_OUT))).play();
            return this;
        }

        public Metric caption(String text) {
            caption.setText(text);
            return this;
        }

        /** Variation avec flèche et texte (jamais la couleur seule). */
        public Metric trend(double ratio, String suffix) {
            footer.getChildren().removeIf(n -> n.getStyleClass().contains("trend"));
            caption.setText(suffix);
            if (Double.isNaN(ratio) || Double.isInfinite(ratio)) {
                return this;
            }
            boolean up = ratio >= 0;
            Label l = new Label((up ? "+" : "") + Fmt.percent(ratio), Icons.of(up ? Icons.TREND_UP : Icons.TREND_DOWN, 13));
            l.getStyleClass().addAll("trend", up ? "trend-up" : "trend-down");
            l.setMinWidth(Region.USE_PREF_SIZE);
            footer.getChildren().add(0, l);
            return this;
        }

        public Metric extra(Node n) {
            getChildren().add(n);
            return this;
        }
    }
}

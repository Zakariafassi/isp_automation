package com.isp.ui.components;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Petites visualisations dessinées : jauge circulaire, courbe miniature, anneau, barre segmentée, signal. */
public final class Viz {

    private Viz() {
    }

    // ---- jauge circulaire ----------------------------------------------------------

    /** Jauge en anneau (ex. disponibilité du réseau), avec valeur et légende au centre. */
    public static class RingGauge extends StackPane {
        private final Arc value;
        private final Label figure = new Label("—");
        private final Label caption = new Label();

        public RingGauge(double size, double stroke, String captionText) {
            double r = (size - stroke) / 2;
            Arc track = new Arc(size / 2, size / 2, r, r, 90, -360);
            track.setType(ArcType.OPEN);
            track.setFill(null);
            track.setStrokeWidth(stroke);
            track.getStyleClass().add("gauge-track");
            value = new Arc(size / 2, size / 2, r, r, 90, 0);
            value.setType(ArcType.OPEN);
            value.setFill(null);
            value.setStrokeWidth(stroke);
            value.setStrokeLineCap(StrokeLineCap.ROUND);
            value.getStyleClass().add("gauge-value");
            Pane arcs = new Pane(track, value);
            arcs.setMinSize(size, size);
            arcs.setPrefSize(size, size);
            arcs.setMaxSize(size, size);
            figure.getStyleClass().add("gauge-figure");
            caption.setText(captionText);
            caption.getStyleClass().add("gauge-caption");
            VBox center = new VBox(0, figure, caption);
            center.setAlignment(Pos.CENTER);
            getChildren().addAll(arcs, center);
            setMinSize(size, size);
            setMaxSize(size, size);
        }

        /** {@code ratio} entre 0 et 1 ; l'état visuel suit les seuils (jamais la couleur seule : le chiffre est affiché). */
        public RingGauge set(double ratio, String text) {
            double clamped = Math.max(0, Math.min(1, ratio));
            figure.setText(text);
            value.getStyleClass().removeAll("warn", "bad");
            if (clamped < 0.75) {
                value.getStyleClass().add("bad");
            } else if (clamped < 0.95) {
                value.getStyleClass().add("warn");
            }
            new Timeline(new KeyFrame(Duration.millis(750),
                    new KeyValue(value.lengthProperty(), -360 * clamped, Interpolator.EASE_OUT))).play();
            return this;
        }

        public RingGauge figureStyle(String styleClass) {
            figure.getStyleClass().setAll(styleClass);
            return this;
        }
    }

    // ---- courbe miniature ---------------------------------------------------------

    /** Courbe miniature sans axes : tendance d'une série (le détail reste disponible ailleurs). */
    public static class Sparkline extends Pane {
        private List<Double> data = List.of();
        private final Polyline line = new Polyline();
        private final Polygon area = new Polygon();
        private final Circle dot = new Circle(3.5);

        public Sparkline(double prefW, double prefH) {
            line.getStyleClass().add("spark-line");
            line.setStrokeLineJoin(StrokeLineJoin.ROUND);
            line.setStrokeLineCap(StrokeLineCap.ROUND);
            area.getStyleClass().add("spark-area");
            dot.getStyleClass().add("spark-dot");
            getChildren().addAll(area, line, dot);
            setPrefSize(prefW, prefH);
            setMinHeight(prefH);
            widthProperty().addListener((o, a, b) -> draw());
            heightProperty().addListener((o, a, b) -> draw());
        }

        public void setData(List<Double> values) {
            this.data = new ArrayList<>(values);
            draw();
        }

        private void draw() {
            line.getPoints().clear();
            area.getPoints().clear();
            double w = getWidth();
            double h = getHeight();
            if (data.size() < 2 || w <= 0 || h <= 0) {
                dot.setVisible(false);
                return;
            }
            double max = data.stream().mapToDouble(Double::doubleValue).max().orElse(1);
            double min = Math.min(0, data.stream().mapToDouble(Double::doubleValue).min().orElse(0));
            double span = max - min == 0 ? 1 : max - min;
            double pad = 5;
            double x = 0;
            double y = 0;
            area.getPoints().addAll(0.0, h);
            for (int i = 0; i < data.size(); i++) {
                x = pad + (w - 2 * pad) * i / (data.size() - 1);
                y = pad + (h - 2 * pad) * (1 - (data.get(i) - min) / span);
                line.getPoints().addAll(x, y);
                area.getPoints().addAll(x, y);
            }
            area.getPoints().addAll(x, h);
            dot.setCenterX(x);
            dot.setCenterY(y);
            dot.setVisible(true);
        }
    }

    // ---- anneau de répartition --------------------------------------------------------

    /** Une part d'un anneau ou d'une barre segmentée. */
    public record Part(String name, double value, String styleClass) {
    }

    /**
     * Anneau de répartition, couleurs catégorielles en ordre fixe, avec légende nommée
     * (valeur + part) : l'identité ne repose jamais sur la couleur seule.
     */
    public static javafx.scene.layout.Pane donut(List<Part> parts, double size, String centerLabel, Function<Double, String> fmt) {
        return donut(parts, size, centerLabel, fmt, false);
    }

    /** {@code vertical} : anneau au-dessus de la légende (colonnes étroites). */
    public static javafx.scene.layout.Pane donut(List<Part> parts, double size, String centerLabel, Function<Double, String> fmt,
                                                 boolean vertical) {
        double total = parts.stream().mapToDouble(Part::value).sum();
        Pane rings = new Pane();
        rings.setMinSize(size, size);
        rings.setPrefSize(size, size);
        rings.setMaxSize(size, size);
        double c = size / 2;
        double start = 90;
        for (Part p : parts) {
            double extent = total == 0 ? 0 : -360 * p.value() / total;
            Arc a = new Arc(c, c, c - 1, c - 1, start, extent);
            a.setType(ArcType.ROUND);
            a.getStyleClass().addAll("donut-slice", p.styleClass());
            Tooltip t = new Tooltip(p.name() + "\n" + fmt.apply(p.value()) + " · " + Fmt.percent(total == 0 ? 0 : p.value() / total));
            t.setShowDelay(Duration.millis(60));
            Tooltip.install(a, t);
            rings.getChildren().add(a);
            start += extent;
        }
        Circle hole = new Circle(c, c, size * 0.31);
        hole.getStyleClass().add("donut-hole");
        hole.setMouseTransparent(true);
        rings.getChildren().add(hole);
        Label v = new Label(fmt.apply(total));
        v.getStyleClass().add("donut-center-value");
        Label l = new Label(centerLabel);
        l.getStyleClass().add("donut-center-label");
        VBox center = new VBox(0, v, l);
        center.setAlignment(Pos.CENTER);
        center.setMouseTransparent(true);
        StackPane ring = new StackPane(rings, center);
        ring.setMinSize(size, size);
        ring.setMaxSize(size, size);

        VBox legend = new VBox(2);
        for (Part p : parts) {
            Region sw = new Region();
            sw.getStyleClass().addAll("legend-swatch", p.styleClass());
            Label n = new Label(p.name());
            n.getStyleClass().add("legend-name");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label val = new Label(fmt.apply(p.value()));
            val.getStyleClass().add("legend-value");
            Label share = new Label(Fmt.percent(total == 0 ? 0 : p.value() / total));
            share.getStyleClass().add("legend-share");
            HBox row = new HBox(10, sw, n, sp, val, share);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("legend-row");
            legend.getChildren().add(row);
        }
        legend.setAlignment(Pos.CENTER_LEFT);
        if (vertical) {
            legend.setMaxWidth(Double.MAX_VALUE);
            VBox box = new VBox(16, ring, legend);
            box.setAlignment(Pos.TOP_CENTER);
            return box;
        }
        HBox.setHgrow(legend, Priority.ALWAYS);
        legend.setMinWidth(0);
        HBox box = new HBox(24, ring, legend);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    // ---- barre segmentée ----------------------------------------------------------

    /** Barre horizontale proportionnelle, 2 px d'écart entre les parts. */
    public static HBox segmentBar(List<Part> parts, Function<Double, String> fmt) {
        double total = parts.stream().mapToDouble(Part::value).sum();
        HBox bar = new HBox(2);
        bar.getStyleClass().add("segment-bar");
        if (total <= 0) {
            Region empty = new Region();
            empty.getStyleClass().addAll("segment-part", "fill-track");
            HBox.setHgrow(empty, Priority.ALWAYS);
            bar.getChildren().add(empty);
            return bar;
        }
        for (Part p : parts) {
            if (p.value() <= 0) {
                continue;
            }
            Region seg = new Region();
            seg.getStyleClass().addAll("segment-part", p.styleClass());
            seg.setMinWidth(4);
            HBox.setHgrow(seg, Priority.ALWAYS);
            seg.prefWidthProperty().bind(bar.widthProperty().multiply(p.value() / total));
            Tooltip t = new Tooltip(p.name() + " : " + fmt.apply(p.value()) + " · " + Fmt.percent(p.value() / total));
            t.setShowDelay(Duration.millis(60));
            Tooltip.install(seg, t);
            bar.getChildren().add(seg);
        }
        return bar;
    }

    /** Légende en colonnes pour une barre segmentée : pastille, libellé, valeur, sous-texte. */
    public static GridPane segmentLegend(List<Part> parts, Function<Part, String> value, Function<Part, String> sub) {
        GridPane g = new GridPane();
        g.setHgap(28);
        int c = 0;
        for (Part p : parts) {
            Region sw = new Region();
            sw.getStyleClass().addAll("legend-swatch", p.styleClass());
            Label l = new Label(p.name());
            l.getStyleClass().add("seg-legend-label");
            HBox head = new HBox(7, sw, l);
            head.setAlignment(Pos.CENTER_LEFT);
            Label v = new Label(value.apply(p));
            v.getStyleClass().add("seg-legend-value");
            VBox col = new VBox(3, head, v);
            String s = sub == null ? null : sub.apply(p);
            if (s != null) {
                Label sl = new Label(s);
                sl.getStyleClass().add("seg-legend-sub");
                col.getChildren().add(sl);
            }
            g.add(col, c++, 0);
        }
        return g;
    }

    // ---- compteur de débit ----------------------------------------------------------

    /** Cinq barres de « signal » proportionnelles au débit (échelle logarithmique de 10 Mb/s à 1 Gb/s). */
    public static HBox signal(int mbps, double height) {
        int level = mbps <= 0 ? 0 : (int) Math.max(1, Math.min(5, Math.round(Math.log10(Math.max(mbps, 1)) / 3.0 * 5)));
        HBox h = new HBox(3);
        h.setAlignment(Pos.BOTTOM_LEFT);
        for (int i = 1; i <= 5; i++) {
            Region b = new Region();
            b.getStyleClass().add("signal-bar");
            if (i <= level) {
                b.getStyleClass().add("on");
            }
            double bh = height * (0.3 + 0.7 * i / 5.0);
            b.setMinHeight(bh);
            b.setPrefHeight(bh);
            b.setMaxHeight(bh);
            h.getChildren().add(b);
        }
        Tooltip.install(h, new Tooltip("Débit : " + mbps + " Mb/s"));
        return h;
    }

    /** Pastille de couleur seule, accompagnant toujours un libellé. */
    public static Node dot(String tone) {
        Region d = new Region();
        d.getStyleClass().addAll("metric-dot", "dot-" + tone);
        return d;
    }
}

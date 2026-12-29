package com.isp.ui.components;

import com.isp.model.Equipement;
import com.isp.model.EtatEquipement;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Carte topologique du réseau : le cœur au centre, chaque équipement supervisé en orbite,
 * relié au cœur. L'état est porté par la couleur ET par l'icône, la ligne (pointillée si hors ligne)
 * et l'infobulle. Des paquets circulent sur les liens actifs.
 */
public class NetworkMap extends Pane {

    private List<Equipement> items = List.of();
    private final List<Animation> animations = new ArrayList<>();
    private Consumer<Equipement> onSelect;
    private final String coreLabel;

    public NetworkMap(String coreLabel) {
        this.coreLabel = coreLabel;
        getStyleClass().add("topology");
        setMinHeight(300);
        // taille préférée indépendante des enfants : sinon chaque reconstruction relance la mise en page
        setPrefWidth(600);
        setMinWidth(300);
        widthProperty().addListener((o, a, b) -> rebuildIfResized());
        heightProperty().addListener((o, a, b) -> rebuildIfResized());
        sceneProperty().addListener((o, a, b) -> {
            if (b == null) {
                stopAnimations();
            } else {
                rebuild();
            }
        });
    }

    public void onSelect(Consumer<Equipement> handler) {
        this.onSelect = handler;
    }

    public void setItems(List<Equipement> list) {
        this.items = new ArrayList<>(list);
        rebuild();
    }

    private void stopAnimations() {
        animations.forEach(Animation::stop);
        animations.clear();
    }

    private static String state(EtatEquipement e) {
        if (e == null) return "ok";
        return switch (e) {
            case EN_LIGNE -> "ok";
            case SURCHARGE -> "warn";
            case HORS_LIGNE -> "down";
            case MAINTENANCE -> "maint";
        };
    }

    private double builtW;
    private double builtH;

    private void rebuildIfResized() {
        if (Math.abs(getWidth() - builtW) > 0.5 || Math.abs(getHeight() - builtH) > 0.5) {
            // différé : jamais de modification de l'arbre pendant la passe de mise en page
            javafx.application.Platform.runLater(this::rebuild);
        }
    }

    private void rebuild() {
        stopAnimations();
        getChildren().clear();
        double w = getWidth();
        double h = getHeight();
        builtW = w;
        builtH = h;
        if (w < 50 || h < 50) {
            return;
        }
        double cx = w / 2;
        double cy = h / 2;
        double rx = Math.max(60, w / 2 - 90);
        double ry = Math.max(50, h / 2 - 52);

        // orbites décoratives
        for (double f : new double[]{0.45, 1.0}) {
            Ellipse orbit = new Ellipse(cx, cy, rx * f, ry * f);
            orbit.getStyleClass().add("topo-ring");
            orbit.setMouseTransparent(true);
            getChildren().add(orbit);
        }

        int n = items.size();
        double[][] pos = new double[n][2];
        for (int i = 0; i < n; i++) {
            double angle = -Math.PI / 2 + 2 * Math.PI * i / Math.max(1, n);
            pos[i][0] = cx + rx * Math.cos(angle);
            pos[i][1] = cy + ry * Math.sin(angle);
        }

        // liens et paquets
        Random rnd = new Random(7);
        for (int i = 0; i < n; i++) {
            String st = state(items.get(i).getEtat());
            Line l = new Line(cx, cy, pos[i][0], pos[i][1]);
            l.getStyleClass().add("topo-link");
            if (!st.equals("ok")) {
                l.getStyleClass().add(st.equals("maint") ? "warn" : st);
            }
            l.setMouseTransparent(true);
            getChildren().add(l);
            if (st.equals("ok") || st.equals("warn")) {
                Circle packet = new Circle(2.4);
                packet.getStyleClass().add("packet");
                packet.setMouseTransparent(true);
                getChildren().add(packet);
                boolean outbound = rnd.nextBoolean();
                double x0 = outbound ? cx : pos[i][0];
                double y0 = outbound ? cy : pos[i][1];
                double x1 = outbound ? pos[i][0] : cx;
                double y1 = outbound ? pos[i][1] : cy;
                packet.setCenterX(x0);
                packet.setCenterY(y0);
                packet.setOpacity(0);
                Timeline t = new Timeline(
                        new KeyFrame(Duration.ZERO, new KeyValue(packet.centerXProperty(), x0), new KeyValue(packet.centerYProperty(), y0),
                                new KeyValue(packet.opacityProperty(), 0)),
                        new KeyFrame(Duration.millis(250), new KeyValue(packet.opacityProperty(), 1)),
                        new KeyFrame(Duration.millis(1500), new KeyValue(packet.opacityProperty(), 1)),
                        new KeyFrame(Duration.millis(1800), new KeyValue(packet.centerXProperty(), x1, Interpolator.EASE_BOTH),
                                new KeyValue(packet.centerYProperty(), y1, Interpolator.EASE_BOTH), new KeyValue(packet.opacityProperty(), 0)));
                t.setCycleCount(Animation.INDEFINITE);
                t.setDelay(Duration.millis(rnd.nextInt(1800)));
                animations.add(t);
            }
        }

        // cœur
        Circle core = new Circle(cx, cy, 26);
        core.getStyleClass().add("topo-core");
        Circle corePulse = new Circle(cx, cy, 26);
        corePulse.getStyleClass().add("topo-pulse");
        corePulse.setMouseTransparent(true);
        animations.add(pulse(corePulse, 2.1, 2400));
        FontIcon coreIcon = Icons.of(Icons.LOGO, 24, "topo-core-icon");
        coreIcon.setMouseTransparent(true);
        coreIcon.relocate(cx - 12, cy - 13);
        Label coreText = new Label(coreLabel);
        coreText.getStyleClass().add("topo-label");
        coreText.setMouseTransparent(true);
        coreText.layoutXProperty().bind(coreText.widthProperty().divide(-2).add(cx));
        coreText.setLayoutY(cy + 30);
        getChildren().addAll(corePulse, core, coreIcon, coreText);

        // équipements
        for (int i = 0; i < n; i++) {
            Equipement e = items.get(i);
            String st = state(e.getEtat());
            double x = pos[i][0];
            double y = pos[i][1];
            if (st.equals("down")) {
                Circle p = new Circle(x, y, 18);
                p.getStyleClass().addAll("topo-pulse", "down");
                p.setMouseTransparent(true);
                getChildren().add(p);
                animations.add(pulse(p, 2.0, 1600));
            }
            Circle node = new Circle(x, y, 18);
            node.getStyleClass().addAll("topo-node", st);
            FontIcon ic = Icons.of(Icons.forEquipement(e.getType()), 17, "topo-icon");
            ic.getStyleClass().add(st);
            ic.setMouseTransparent(true);
            ic.relocate(x - 8.5, y - 9.5);
            Tooltip tip = new Tooltip(e.getNom() + "\n" + Fmt.label(e.getType()) + " · " + e.getAdresseIP()
                    + "\nÉtat : " + Fmt.label(e.getEtat()) + " · charge " + e.getChargePourcent() + " %"
                    + (e.getLocalisation() == null ? "" : "\n" + e.getLocalisation()));
            tip.setShowDelay(Duration.millis(60));
            Tooltip.install(node, tip);
            node.setOnMouseClicked(ev -> {
                if (onSelect != null) {
                    onSelect.accept(e);
                }
            });

            Label name = new Label(e.getNom());
            name.getStyleClass().add("topo-label");
            Label ip = new Label(e.getAdresseIP());
            ip.getStyleClass().add("topo-label-ip");
            VBox lbl = new VBox(0, name, ip);
            lbl.setMouseTransparent(true);
            boolean below = y >= cy - 4;
            boolean left = x < cx - 20;
            boolean right = x > cx + 20;
            lbl.setAlignment(left ? Pos.CENTER_RIGHT : right ? Pos.CENTER_LEFT : Pos.CENTER);
            getChildren().addAll(node, ic, lbl);
            lbl.applyCss();
            double lw = lbl.prefWidth(-1);
            double lh = lbl.prefHeight(-1);
            // pas la place sur le côté : étiquette centrée sous (ou sur) le nœud
            boolean noRoom = (right && x + 24 + lw > w - 4) || (left && x - 24 - lw < 4);
            if (noRoom) {
                lbl.setAlignment(Pos.CENTER);
            }
            boolean vertical = noRoom || Math.abs(x - cx) < 30;
            double lx = vertical ? x - lw / 2 : left ? x - 24 - lw : x + 24;
            double ly = vertical ? (below ? y + 22 : y - 22 - lh) : y - lh / 2;
            lbl.relocate(Math.max(4, Math.min(w - lw - 4, lx)), Math.max(4, Math.min(h - lh - 4, ly)));
        }
        if (getScene() != null) {
            animations.forEach(Animation::play);
        }
    }

    private static Animation pulse(Circle c, double scale, int millis) {
        ScaleTransition s = new ScaleTransition(Duration.millis(millis), c);
        s.setFromX(1);
        s.setFromY(1);
        s.setToX(scale);
        s.setToY(scale);
        FadeTransition f = new FadeTransition(Duration.millis(millis), c);
        f.setFromValue(0.8);
        f.setToValue(0);
        ParallelTransition p = new ParallelTransition(s, f);
        p.setCycleCount(Animation.INDEFINITE);
        return p;
    }
}

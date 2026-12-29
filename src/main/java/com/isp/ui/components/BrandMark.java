package com.isp.ui.components;

import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.transform.Rotate;

/**
 * Logo de l'application, dessiné : un globe (méridien et parallèles) entouré d'une orbite
 * sur laquelle circule un nœud lumineux, pour l'accès Internet.
 * Identique en thème clair et sombre (posé sur l'encre de la barre latérale ou de l'écran de connexion).
 */
public final class BrandMark {

    private static final Color GLOW = Color.web("#2EE6C5");
    private static final Color LIGHT = Color.web("#EAF5F3");

    private BrandMark() {
    }

    public static Pane of(double s) {
        Rectangle bg = new Rectangle(s, s);
        bg.setArcWidth(s * 0.56);
        bg.setArcHeight(s * 0.56);
        bg.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#123A3B")), new Stop(1, Color.web("#0A1C20"))));
        bg.setStroke(Color.web("#2EE6C5", 0.35));
        bg.setStrokeWidth(Math.max(1, s / 40));

        double cx = s / 2;
        double cy = s / 2;
        double r = s * 0.27;
        double w = s * 0.05;

        // Globe : contour, méridien central, équateur.
        Circle globe = stroke(new Circle(cx, cy, r), GLOW, w);
        Ellipse meridian = stroke(new Ellipse(cx, cy, r * 0.45, r), GLOW.deriveColor(0, 1, 1, 0.55), w * 0.8);
        Line equator = stroke(new Line(cx - r, cy, cx + r, cy), GLOW.deriveColor(0, 1, 1, 0.55), w * 0.8);

        // Orbite inclinée qui dépasse du globe, avec un nœud lumineux.
        Arc orbit = stroke(new Arc(cx, cy, r * 1.45, r * 0.5, 200, 300), LIGHT.deriveColor(0, 1, 1, 0.8), w * 0.75);
        orbit.setType(ArcType.OPEN);
        orbit.getTransforms().add(new Rotate(-25, cx, cy));
        double a = Math.toRadians(-25);
        double ox = cx + r * 1.45 * Math.cos(Math.toRadians(160));
        double oy = cy - r * 0.5 * Math.sin(Math.toRadians(160));
        // Applique la même rotation que l'orbite au point de départ du nœud.
        double nx = cx + (ox - cx) * Math.cos(a) - (oy - cy) * Math.sin(a);
        double ny = cy + (ox - cx) * Math.sin(a) + (oy - cy) * Math.cos(a);
        Circle node = new Circle(nx, ny, s * 0.07, LIGHT);

        Pane p = new Pane(bg, globe, meridian, equator, orbit, node);
        p.setMinSize(s, s);
        p.setPrefSize(s, s);
        p.setMaxSize(s, s);
        p.getStyleClass().add("brand-mark");
        return p;
    }

    private static <T extends Shape> T stroke(T shape, Color color, double width) {
        shape.setFill(null);
        shape.setStroke(color);
        shape.setStrokeWidth(width);
        shape.setStrokeLineCap(StrokeLineCap.ROUND);
        return shape;
    }
}

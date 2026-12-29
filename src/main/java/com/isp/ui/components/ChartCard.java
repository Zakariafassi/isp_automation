package com.isp.ui.components;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.function.Supplier;

/**
 * Carte contenant un graphique, avec bascule « Graphique / Tableau »
 * pour consulter les valeurs exactes (accessibilité).
 */
public class ChartCard extends VBox {

    private final StackPane body = new StackPane();
    private final HBox headerRight = new HBox(8);
    private Node chart;
    private Supplier<Node> tableView;

    public ChartCard(String title, String subtitle) {
        getStyleClass().addAll("card", "chart-card");
        Label t = new Label(title);
        t.getStyleClass().add("card-title");
        VBox titles = new VBox(2, t);
        if (subtitle != null) {
            Label s = new Label(subtitle);
            s.getStyleClass().add("card-subtitle");
            titles.getChildren().add(s);
        }
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        headerRight.setAlignment(Pos.CENTER_RIGHT);
        HBox header = new HBox(12, titles, spacer, headerRight);
        header.setAlignment(Pos.TOP_LEFT);
        VBox.setVgrow(body, Priority.ALWAYS);
        setSpacing(14);
        getChildren().addAll(header, body);
    }

    public ChartCard content(Node chart, Supplier<Node> tableView) {
        this.chart = chart;
        this.tableView = tableView;
        body.getChildren().setAll(chart);
        headerRight.getChildren().clear();
        if (tableView != null) {
            ToggleGroup g = new ToggleGroup();
            ToggleButton graph = toggle(Icons.CHART, "Graphique", g);
            ToggleButton table = toggle(Icons.TABLE, "Tableau des valeurs", g);
            graph.setSelected(true);
            g.selectedToggleProperty().addListener((o, a, b) -> {
                if (b == null) {
                    a.setSelected(true);
                    return;
                }
                body.getChildren().setAll(b == graph ? this.chart : this.tableView.get());
            });
            HBox seg = new HBox(graph, table);
            seg.getStyleClass().add("segmented");
            headerRight.getChildren().add(seg);
        }
        return this;
    }

    public void addHeaderNode(Node n) {
        headerRight.getChildren().add(0, n);
    }

    private ToggleButton toggle(org.kordamp.ikonli.Ikon icon, String tip, ToggleGroup g) {
        ToggleButton b = new ToggleButton();
        b.setGraphic(Icons.of(icon, 16));
        b.setTooltip(new Tooltip(tip));
        b.setToggleGroup(g);
        b.getStyleClass().add("segment");
        return b;
    }

    public ChartCard bodyHeight(double h) {
        body.setMinHeight(h);
        body.setPrefHeight(h);
        return this;
    }
}

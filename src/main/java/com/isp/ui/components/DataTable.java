package com.isp.ui.components;

import com.isp.ui.App;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import org.kordamp.ikonli.Ikon;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Tableau de données complet : recherche, filtres, tri sur l'ensemble des données,
 * pagination, actions par ligne et export CSV.
 *
 * @param <T> type des lignes
 */
public class DataTable<T> extends VBox {

    /** Action disponible sur une ligne. */
    public record RowAction<T>(String label, Ikon icon, String tone, Predicate<T> visible, Consumer<T> handler) {
        public static <T> RowAction<T> of(String label, Ikon icon, Consumer<T> handler) {
            return new RowAction<>(label, icon, "default", t -> true, handler);
        }

        public RowAction<T> when(Predicate<T> p) {
            return new RowAction<>(label, icon, tone, p, handler);
        }

        public RowAction<T> danger() {
            return new RowAction<>(label, icon, "danger", visible, handler);
        }
    }

    private final TableView<T> table = new TableView<>();
    private final TextField search = new TextField();
    private final HBox toolbar = new HBox(10);
    private final HBox filterBox = new HBox(10);
    private final HBox actionsBox = new HBox(10);
    private final Label info = new Label();
    private final HBox pager = new HBox(4);
    private final ComboBox<Integer> pageSize = new ComboBox<>(FXCollections.observableArrayList(10, 15, 25, 50, 100));

    private final List<Predicate<T>> filters = new ArrayList<>();
    private final List<TableColumn<T, ?>> exportColumns = new ArrayList<>();
    private final List<Function<T, String>> exportValues = new ArrayList<>();
    private final List<RowAction<T>> rowActions = new ArrayList<>();
    private Function<T, String> searchText = Objects::toString;
    private List<T> all = new ArrayList<>();
    private List<T> filtered = new ArrayList<>();
    private int page;
    private boolean sorting;
    private int primaryActions = 2;
    private String exportName = "export";
    private final Label emptyTitle = new Label("Aucune donnée");
    private final Label emptyText = new Label("Aucun élément ne correspond à vos critères.");

    public DataTable() {
        getStyleClass().add("data-table");
        setSpacing(0);

        search.setPromptText("Rechercher...");
        search.getStyleClass().add("search-field");
        search.setPrefWidth(280);
        HBox searchBox = new HBox(search);
        searchBox.getStyleClass().add("search-box");
        searchBox.setAlignment(Pos.CENTER_LEFT);
        Node searchIcon = Icons.of(Icons.SEARCH, 18, "search-icon");
        searchBox.getChildren().add(0, searchIcon);
        search.textProperty().addListener((o, a, b) -> applyFilters());

        filterBox.setAlignment(Pos.CENTER_LEFT);
        actionsBox.setAlignment(Pos.CENTER_RIGHT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        toolbar.getChildren().addAll(searchBox, filterBox, spacer, actionsBox);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.getStyleClass().add("table-toolbar");

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        // le tableau ne doit jamais élargir la page (qui ne défile pas horizontalement) :
        // s'il manque de place, les colonnes se resserrent, puis une barre de défilement interne apparaît
        table.setMinWidth(0);
        table.setFixedCellSize(54);
        VBox.setVgrow(table, Priority.ALWAYS);
        emptyTitle.getStyleClass().add("empty-title");
        emptyText.getStyleClass().add("empty-text");
        VBox empty = new VBox(6, Icons.of(Icons.EMPTY, 40, "empty-icon"), emptyTitle, emptyText);
        empty.setAlignment(Pos.CENTER);
        table.setPlaceholder(empty);
        table.setSortPolicy(t -> {
            sortAll();
            return true;
        });
        table.setRowFactory(tv -> {
            TableRow<T> r = new TableRow<>();
            r.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !r.isEmpty() && onOpen != null) {
                    onOpen.accept(r.getItem());
                }
            });
            return r;
        });

        pageSize.getSelectionModel().select(Integer.valueOf(10));
        pageSize.valueProperty().addListener((o, a, b) -> {
            page = 0;
            render();
        });
        pageSize.getStyleClass().add("page-size");
        Label perPage = new Label("Lignes par page");
        perPage.getStyleClass().add("muted");
        Region fSpacer = new Region();
        HBox.setHgrow(fSpacer, Priority.ALWAYS);
        info.getStyleClass().add("muted");
        pager.setAlignment(Pos.CENTER_RIGHT);
        HBox footer = new HBox(12, info, fSpacer, perPage, pageSize, pager);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.getStyleClass().add("table-footer");

        getChildren().addAll(toolbar, table, footer);
    }

    private Consumer<T> onOpen;

    // ---- configuration ------------------------------------------------------------

    public DataTable<T> searchBy(Function<T, String> f) {
        this.searchText = f;
        return this;
    }

    public DataTable<T> searchPrompt(String prompt) {
        search.setPromptText(prompt);
        return this;
    }

    /** Applique un texte de recherche (ex. depuis un clic sur un élément d'une autre vue). */
    public void search(String text) {
        search.setText(text == null ? "" : text);
    }

    public DataTable<T> exportName(String name) {
        this.exportName = name;
        return this;
    }

    public DataTable<T> emptyMessage(String title, String text) {
        emptyTitle.setText(title);
        emptyText.setText(text);
        return this;
    }

    public DataTable<T> onOpen(Consumer<T> handler) {
        this.onOpen = handler;
        return this;
    }

    public TableView<T> table() {
        return table;
    }

    /** Colonne texte simple (triée sur la valeur brute). */
    public <V extends Comparable<? super V>> TableColumn<T, V> column(String title, Function<T, V> value,
                                                                      Function<V, String> format, double width) {
        TableColumn<T, V> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(value.apply(cd.getValue())));
        c.setComparator(Comparator.nullsFirst(Comparator.naturalOrder()));
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(V item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item == null ? "—" : format.apply(item));
                setGraphic(null);
            }
        });
        c.setPrefWidth(width);
        c.setMinWidth(Math.round(width * 0.65)); // texte : peut se réduire (points de suspension)
        table.getColumns().add(c);
        exportColumns.add(c);
        exportValues.add(t -> {
            V v = value.apply(t);
            return v == null ? "" : format.apply(v);
        });
        return c;
    }

    public TableColumn<T, String> textColumn(String title, Function<T, String> value, double width) {
        return column(title, value, s -> s, width);
    }

    /** Colonne affichant un nœud graphique (badge, avatar, barre...) ; tri et export sur {@code sortValue}. */
    public <V extends Comparable<? super V>> TableColumn<T, V> nodeColumn(String title, Function<T, V> sortValue,
                                                                          Function<T, Node> node,
                                                                          Function<T, String> exportText,
                                                                          double width) {
        TableColumn<T, V> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(sortValue.apply(cd.getValue())));
        c.setComparator(Comparator.nullsFirst(Comparator.naturalOrder()));
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(V item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                T row = empty || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(row == null ? null : node.apply(row));
            }
        });
        c.setPrefWidth(width);
        c.setMinWidth(Math.round(width * 0.9));
        table.getColumns().add(c);
        exportColumns.add(c);
        exportValues.add(exportText);
        return c;
    }

    /** Colonne « pastille » pour une énumération. */
    public <E extends Enum<E>> TableColumn<T, E> badgeColumn(String title, Function<T, E> value, double width) {
        return nodeColumn(title, value, t -> Badge.of(value.apply(t)), t -> Fmt.label(value.apply(t)), width);
    }

    /** Colonne principale : titre + sous-titre (+ avatar facultatif). */
    public TableColumn<T, String> titleColumn(String title, Function<T, String> main, Function<T, String> sub,
                                              boolean avatar, double width) {
        TableColumn<T, String> c = nodeColumn(title, t -> main.apply(t) == null ? "" : main.apply(t).toLowerCase(Fmt.FR), t -> {
            Label m = new Label(main.apply(t));
            m.getStyleClass().add("cell-title");
            VBox texts = new VBox(1, m);
            String s = sub == null ? null : sub.apply(t);
            if (s != null && !s.isBlank()) {
                Label sl = new Label(s);
                sl.getStyleClass().add("cell-sub");
                texts.getChildren().add(sl);
            }
            texts.setAlignment(Pos.CENTER_LEFT);
            if (!avatar) {
                return texts;
            }
            HBox h = new HBox(12, Avatar.of(main.apply(t), 34), texts);
            h.setAlignment(Pos.CENTER_LEFT);
            return h;
        }, main::apply, width);
        shrinkable(c);
        return c;
    }

    /** Autorise une colonne de texte long (titre, sujet...) à se réduire davantage quand la place manque. */
    public static void shrinkable(TableColumn<?, ?> c) {
        c.setMinWidth(Math.round(c.getPrefWidth() * 0.6));
    }

    public DataTable<T> rowActions(int visibleCount, List<RowAction<T>> actions) {
        this.primaryActions = visibleCount;
        this.rowActions.clear();
        this.rowActions.addAll(actions);
        if (actions.isEmpty()) {
            return this;
        }
        TableColumn<T, Void> c = new TableColumn<>("");
        c.setSortable(false);
        c.setReorderable(false);
        c.setResizable(false);
        double w = Math.min(visibleCount, actions.size()) * 36 + (actions.size() > visibleCount ? 36 : 0) + 24;
        c.setPrefWidth(w);
        c.setMinWidth(w);
        c.setMaxWidth(w);
        c.getStyleClass().add("actions-column");
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                T row = empty || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(row == null ? null : actionsFor(row));
                setText(null);
            }
        });
        table.getColumns().add(c);
        return this;
    }

    private Node actionsFor(T row) {
        List<RowAction<T>> visible = rowActions.stream().filter(a -> a.visible().test(row)).toList();
        HBox box = new HBox(4);
        box.setAlignment(Pos.CENTER_RIGHT);
        int shown = visible.size() <= primaryActions + 1 ? visible.size() : primaryActions;
        for (int i = 0; i < shown; i++) {
            RowAction<T> a = visible.get(i);
            Button b = new Button();
            b.setGraphic(Icons.of(a.icon(), 17));
            b.getStyleClass().addAll("icon-button", "row-action", "tone-" + a.tone());
            b.setTooltip(new Tooltip(a.label()));
            b.setOnAction(e -> a.handler().accept(row));
            box.getChildren().add(b);
        }
        if (visible.size() > shown) {
            Button more = new Button();
            more.setGraphic(Icons.of(Icons.MORE, 17));
            more.getStyleClass().addAll("icon-button", "row-action");
            more.setTooltip(new Tooltip("Plus d'actions"));
            ContextMenu menu = new ContextMenu();
            menu.getStyleClass().add("app-menu");
            for (int i = shown; i < visible.size(); i++) {
                RowAction<T> a = visible.get(i);
                MenuItem mi = new MenuItem(a.label(), Icons.of(a.icon(), 16));
                mi.getStyleClass().add("tone-" + a.tone());
                mi.setOnAction(e -> a.handler().accept(row));
                menu.getItems().add(mi);
            }
            more.setOnAction(e -> menu.show(more, Side.BOTTOM, -150, 4));
            box.getChildren().add(more);
        }
        return box;
    }

    /** Filtre par liste déroulante ; la première option (« Tous ») désactive le filtre. */
    public <F> ComboBox<F> addFilter(String allLabel, List<F> options, Function<F, String> toText,
                                     BiPredicate<T, F> matches) {
        ComboBox<F> cb = new ComboBox<>();
        cb.getItems().add(null);
        cb.getItems().addAll(options);
        cb.setConverter(FormDialog.converter(toText));
        cb.setButtonCell(new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(F item, boolean empty) {
                super.updateItem(item, empty);
                setText(item == null ? allLabel : toText.apply(item));
            }
        });
        cb.setCellFactory(lv -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(F item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item == null ? allLabel : toText.apply(item));
            }
        });
        cb.getSelectionModel().selectFirst();
        cb.getStyleClass().add("filter-combo");
        filters.add(t -> cb.getValue() == null || matches.test(t, cb.getValue()));
        cb.valueProperty().addListener((o, a, b) -> applyFilters());
        filterBox.getChildren().add(cb);
        return cb;
    }

    /** Filtre programmatique supplémentaire (ex. case « Mes tickets »). */
    public void addPredicate(Predicate<T> p) {
        filters.add(p);
    }

    public void addToolbarNode(Node n) {
        filterBox.getChildren().add(n);
    }

    public Button addAction(String text, Ikon icon, boolean primary, Runnable handler) {
        Button b = new Button(text, Icons.of(icon, 18));
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.getStyleClass().add(primary ? "btn-primary" : "btn-secondary");
        b.setOnAction(e -> handler.run());
        actionsBox.getChildren().add(b);
        return b;
    }

    public void enableExport() {
        Button b = new Button();
        b.setGraphic(Icons.of(Icons.EXPORT, 18));
        b.getStyleClass().addAll("btn-secondary", "btn-icon-only");
        b.setTooltip(new Tooltip("Exporter en CSV (lignes filtrées)"));
        b.setOnAction(e -> exportCsv());
        actionsBox.getChildren().add(0, b);
    }

    // ---- données ----------------------------------------------------------------

    public void setItems(List<T> items) {
        this.all = new ArrayList<>(items);
        applyFilters();
    }

    public List<T> items() {
        return all;
    }

    public List<T> filteredItems() {
        return filtered;
    }

    public void refilter() {
        applyFilters();
    }

    private void applyFilters() {
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase(Fmt.FR);
        filtered = new ArrayList<>();
        for (T t : all) {
            if (!q.isEmpty()) {
                String hay = searchText.apply(t);
                if (hay == null || !hay.toLowerCase(Fmt.FR).contains(q)) {
                    continue;
                }
            }
            if (filters.stream().allMatch(p -> p.test(t))) {
                filtered.add(t);
            }
        }
        page = 0;
        sortAll();
    }

    private void sortAll() {
        if (sorting) {
            return;
        }
        Comparator<T> cmp = table.getComparator();
        if (cmp != null && !table.getSortOrder().isEmpty()) {
            filtered.sort(cmp);
        }
        render();
    }

    private void render() {
        sorting = true;
        try {
            int size = pageSize.getValue() == null ? 10 : pageSize.getValue();
            int pages = Math.max(1, (int) Math.ceil(filtered.size() / (double) size));
            page = Math.min(page, pages - 1);
            int from = page * size;
            int to = Math.min(filtered.size(), from + size);
            table.getItems().setAll(filtered.subList(from, to));
            info.setText(filtered.isEmpty() ? "0 résultat"
                    : "Affichage de " + (from + 1) + " à " + to + " sur " + Fmt.number(filtered.size())
                    + (filtered.size() != all.size() ? " (filtré sur " + Fmt.number(all.size()) + ")" : ""));
            int rows = Math.max(to - from, 3);
            double h = table.getFixedCellSize() * rows + 52;
            table.setPrefHeight(h);
            table.setMinHeight(h);
            buildPager(pages);
        } finally {
            sorting = false;
        }
    }

    private void buildPager(int pages) {
        pager.getChildren().clear();
        Button prev = pagerButton(null, Icons.PREV, page > 0, () -> page--);
        pager.getChildren().add(prev);
        int start = Math.max(0, Math.min(page - 2, pages - 5));
        int end = Math.min(pages, start + 5);
        for (int i = start; i < end; i++) {
            final int target = i;
            Button b = pagerButton(String.valueOf(i + 1), null, true, () -> page = target);
            if (i == page) {
                b.getStyleClass().add("current");
            }
            pager.getChildren().add(b);
        }
        pager.getChildren().add(pagerButton(null, Icons.NEXT, page < pages - 1, () -> page++));
    }

    private Button pagerButton(String text, Ikon icon, boolean enabled, Runnable move) {
        Button b = new Button(text);
        if (icon != null) {
            b.setGraphic(Icons.of(icon, 16));
        }
        b.getStyleClass().add("pager-button");
        b.setDisable(!enabled);
        b.setOnAction(e -> {
            move.run();
            render();
        });
        return b;
    }

    private void exportCsv() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Exporter en CSV");
        fc.setInitialFileName(exportName + "-" + java.time.LocalDate.now() + ".csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fichier CSV", "*.csv"));
        File f = fc.showSaveDialog(App.stage());
        if (f == null) {
            return;
        }
        StringBuilder sb = new StringBuilder("\uFEFF"); // BOM pour Excel
        List<String> header = new ArrayList<>();
        exportColumns.forEach(c -> header.add(csv(c.getText())));
        sb.append(String.join(";", header)).append("\r\n");
        for (T t : filtered) {
            List<String> cells = new ArrayList<>();
            exportValues.forEach(v -> cells.add(csv(v.apply(t))));
            sb.append(String.join(";", cells)).append("\r\n");
        }
        try {
            Files.writeString(f.toPath(), sb.toString(), StandardCharsets.UTF_8);
            Toast.success(filtered.size() + " ligne(s) exportée(s) vers " + f.getName());
        } catch (IOException e) {
            Toast.error("Export impossible : " + e.getMessage());
        }
    }

    private static String csv(String v) {
        String s = v == null ? "" : v.replace("\u202f", " ").replace("\u00a0", " ");
        if (s.contains(";") || s.contains("\"") || s.contains("\n")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}

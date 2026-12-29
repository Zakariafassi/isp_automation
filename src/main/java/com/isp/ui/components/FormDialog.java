package com.isp.ui.components;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.kordamp.ikonli.Ikon;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.function.Function;

/**
 * Formulaire modal réutilisable : champs sur deux colonnes, validation,
 * enregistrement asynchrone et affichage de l'erreur dans le dialogue.
 */
public class FormDialog {

    @FunctionalInterface
    public interface Submit {
        void run() throws Exception;
    }

    private final Dialog<ButtonType> dialog;
    private final GridPane grid = new GridPane();
    private final Label error = new Label();
    private final ButtonType saveType;
    private final ProgressIndicator spinner = new ProgressIndicator();
    private int row;
    private int col;

    public FormDialog(Ikon icon, String title, String subtitle, String saveLabel) {
        dialog = Dialogs.base(new Dialog<>());
        DialogPane pane = dialog.getDialogPane();

        grid.setHgap(16);
        grid.setVgap(14);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(50);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(50);
        grid.getColumnConstraints().addAll(c1, c2);

        error.getStyleClass().add("form-error");
        error.setWrapText(true);
        error.setManaged(false);
        error.setVisible(false);
        error.setGraphic(Icons.of(Icons.ERROR, 16));

        VBox content = new VBox(20, Dialogs.header(icon, title, subtitle, "primary"), grid, error);
        content.setPrefWidth(560);
        pane.setContent(content);

        saveType = new ButtonType(saveLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
        pane.getButtonTypes().addAll(cancel, saveType);
        Button save = (Button) pane.lookupButton(saveType);
        save.getStyleClass().add("btn-primary");
        save.setDefaultButton(true);
        ((Button) pane.lookupButton(cancel)).getStyleClass().add("btn-ghost");
        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("button-spinner");
    }

    public FormDialog width(double w) {
        ((VBox) dialog.getDialogPane().getContent()).setPrefWidth(w);
        return this;
    }

    // ---- champs ----------------------------------------------------------------

    /** Ajoute un champ ; {@code full} = sur toute la largeur. */
    public <N extends Node> N field(String label, N control, boolean required, boolean full) {
        Label l = new Label(label + (required ? " *" : ""));
        l.getStyleClass().add("form-label");
        VBox box = new VBox(6, l, control);
        if (control instanceof javafx.scene.layout.Region r) {
            r.setMaxWidth(Double.MAX_VALUE);
        }
        if (full) {
            if (col != 0) {
                row++;
                col = 0;
            }
            grid.add(box, 0, row, 2, 1);
            row++;
        } else {
            grid.add(box, col, row);
            col++;
            if (col > 1) {
                col = 0;
                row++;
            }
        }
        return control;
    }

    /** Texte d'aide sur toute la largeur. */
    public void note(String text) {
        if (col != 0) {
            row++;
            col = 0;
        }
        Label l = new Label(text);
        l.setWrapText(true);
        l.getStyleClass().add("form-note");
        l.setGraphic(Icons.of(Icons.INFO, 14));
        grid.add(l, 0, row, 2, 1);
        row++;
    }

    public TextField text(String label, String value, String prompt, boolean required, boolean full) {
        TextField tf = new TextField(value == null ? "" : value);
        tf.setPromptText(prompt);
        return field(label, tf, required, full);
    }

    public PasswordField password(String label, String prompt, boolean required, boolean full) {
        PasswordField pf = new PasswordField();
        pf.setPromptText(prompt);
        return field(label, pf, required, full);
    }

    public TextArea area(String label, String value, String prompt) {
        TextArea ta = new TextArea(value == null ? "" : value);
        ta.setPromptText(prompt);
        ta.setWrapText(true);
        ta.setPrefRowCount(4);
        return field(label, ta, false, true);
    }

    public <T> ComboBox<T> combo(String label, Collection<T> items, T selected, Function<T, String> toText,
                                 boolean required, boolean full) {
        ComboBox<T> cb = new ComboBox<>(FXCollections.observableArrayList(items));
        cb.setConverter(converter(toText));
        if (selected != null) {
            cb.getSelectionModel().select(selected);
        }
        cb.setVisibleRowCount(10);
        return field(label, cb, required, full);
    }

    /**
     * Liste déroulante avec recherche : la saisie filtre les éléments (sans tenir compte des
     * accents ni de la casse, mots dans n'importe quel ordre). Entrée choisit le premier résultat.
     */
    public <T> ComboBox<T> searchCombo(String label, Collection<T> items, Function<T, String> toText,
                                       Function<T, String> searchText, String prompt, boolean required, boolean full) {
        FilteredList<T> filtered = new FilteredList<>(FXCollections.observableArrayList(items));
        ComboBox<T> cb = new ComboBox<>(filtered);
        cb.setEditable(true);
        cb.setPromptText(prompt);
        cb.setVisibleRowCount(8);
        Label empty = new Label("Aucun résultat");
        empty.getStyleClass().add("form-note");
        cb.setPlaceholder(empty);
        cb.setConverter(new StringConverter<>() {
            @Override
            public String toString(T t) {
                return t == null ? "" : toText.apply(t);
            }

            @Override
            public T fromString(String s) {
                // conserve la sélection courante si deux éléments ont le même libellé
                T current = cb.getValue();
                if (current != null && toText.apply(current).equals(s)) {
                    return current;
                }
                return items.stream().filter(i -> toText.apply(i).equals(s)).findFirst().orElse(null);
            }
        });

        TextField editor = cb.getEditor();
        boolean[] updating = {false};
        editor.textProperty().addListener((o, a, b) -> {
            if (updating[0] || !cb.isFocused()) {
                return;
            }
            // différé : on ne modifie pas le champ pendant sa propre notification
            Platform.runLater(() -> {
                String text = editor.getText() == null ? "" : editor.getText();
                T value = cb.getValue();
                if (value != null && toText.apply(value).equals(text)) {
                    return; // le texte vient d'une sélection, pas d'une saisie
                }
                int caret = editor.getCaretPosition();
                String[] words = normalize(text).trim().split("\\s+");
                updating[0] = true;
                try {
                    cb.hide();
                    cb.setValue(null);
                    filtered.setPredicate(i -> {
                        String target = normalize(searchText.apply(i));
                        return Arrays.stream(words).allMatch(target::contains);
                    });
                    editor.setText(text);
                    editor.positionCaret(caret);
                    if (cb.isFocused()) {
                        cb.show(); // réouverture : la hauteur suit le nombre de résultats
                    }
                } finally {
                    updating[0] = false;
                }
            });
        });
        cb.valueProperty().addListener((o, a, b) -> {
            if (b != null) {
                Platform.runLater(editor::end);
            }
        });
        // la liste ouverte reçoit les touches avant le champ
        cb.skinProperty().addListener((o, a, skin) -> {
            if (skin instanceof ComboBoxListViewSkin<?> s) {
                s.getPopupContent().addEventFilter(KeyEvent.KEY_PRESSED, e -> {
                    if (e.getCode() == KeyCode.SPACE) {
                        e.consume(); // espace = caractère saisi, pas une sélection
                    } else if (e.getCode() == KeyCode.DOWN && cb.getValue() == null && !filtered.isEmpty()) {
                        e.consume();
                        cb.getSelectionModel().select(0);
                    }
                });
            }
        });
        // après un choix, rouvrir la liste propose de nouveau tous les éléments
        cb.setOnShowing(e -> {
            T value = cb.getValue();
            if (value != null && !updating[0]) {
                filtered.setPredicate(null);
                if (cb.getValue() != value) {
                    cb.setValue(value);
                }
            }
        });
        cb.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER && cb.getValue() == null
                    && !editor.getText().isBlank() && !filtered.isEmpty()) {
                e.consume();
                cb.setValue(filtered.get(0));
                cb.hide();
                editor.end();
            }
        });
        return field(label, cb, required, full);
    }

    private static String normalize(String s) {
        return s == null ? "" : Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    public DatePicker date(String label, LocalDate value, boolean required, boolean full) {
        DatePicker dp = new DatePicker(value);
        dp.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate d) {
                return d == null ? "" : Fmt.date(d);
            }

            @Override
            public LocalDate fromString(String s) {
                try {
                    return s == null || s.isBlank() ? null
                            : LocalDate.parse(s, java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                } catch (Exception e) {
                    return null;
                }
            }
        });
        return field(label, dp, required, full);
    }

    public Spinner<Integer> integer(String label, int min, int max, int value, boolean full) {
        Spinner<Integer> sp = new Spinner<>(min, max, value);
        sp.setEditable(true);
        // valide la saisie clavier à la perte du focus
        sp.focusedProperty().addListener((o, was, is) -> {
            if (!is) {
                try {
                    sp.getValueFactory().setValue(Integer.parseInt(sp.getEditor().getText().trim()));
                } catch (NumberFormatException e) {
                    sp.getEditor().setText(String.valueOf(sp.getValue()));
                }
            }
        });
        return field(label, sp, true, full);
    }

    public static <T> StringConverter<T> converter(Function<T, String> toText) {
        return new StringConverter<>() {
            @Override
            public String toString(T t) {
                return t == null ? "" : toText.apply(t);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    /** Lit un nombre décimal saisi au format français ou anglais. */
    public static double parseDouble(String s, String field) {
        try {
            return Double.parseDouble(s.trim().replace(" ", "").replace("\u00a0", "").replace(",", "."));
        } catch (Exception e) {
            throw new com.isp.service.ValidationException("« " + field + " » doit être un nombre.");
        }
    }

    // ---- affichage / soumission ---------------------------------------------------

    public void showError(String message) {
        error.setText(message);
        error.setManaged(true);
        error.setVisible(true);
    }

    /**
     * Affiche le formulaire. À la validation, {@code submit} est exécuté en tâche de fond ;
     * le dialogue ne se ferme qu'en cas de succès, sinon l'erreur s'affiche dans le formulaire.
     */
    public void show(Submit submit, Runnable onSuccess) {
        Button save = (Button) dialog.getDialogPane().lookupButton(saveType);
        save.addEventFilter(ActionEvent.ACTION, e -> {
            e.consume();
            error.setVisible(false);
            error.setManaged(false);
            save.setDisable(true);
            Node graphic = save.getGraphic();
            save.setGraphic(spinner);
            Async.exec(submit::run, () -> {
                save.setGraphic(graphic);
                save.setDisable(false);
                dialog.setResult(saveType);
                dialog.close();
                onSuccess.run();
            }, t -> {
                save.setGraphic(graphic);
                save.setDisable(false);
                showError(Async.message(t));
            });
        });
        dialog.show();
        // focus sur le premier champ
        grid.getChildren().stream().findFirst()
                .filter(n -> n instanceof VBox v && v.getChildren().size() > 1)
                .map(n -> ((VBox) n).getChildren().get(1))
                .ifPresent(Node::requestFocus);
    }

    /** Ligne horizontale de contrôles (ex. champ + bouton). */
    public static HBox row(Node... nodes) {
        HBox h = new HBox(8, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        for (Node n : nodes) {
            if (n instanceof TextField) {
                HBox.setHgrow(n, Priority.ALWAYS);
            }
        }
        return h;
    }
}

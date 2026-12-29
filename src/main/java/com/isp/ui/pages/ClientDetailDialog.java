package com.isp.ui.pages;

import com.isp.model.Abonnement;
import com.isp.model.Client;
import com.isp.model.Facture;
import com.isp.model.Ticket;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.ClientService;
import com.isp.service.FacturationService;
import com.isp.ui.components.Async;
import com.isp.ui.components.Avatar;
import com.isp.ui.components.Badge;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.Icons;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Function;

/** Fiche détaillée d'un client : coordonnées, abonnements, factures et tickets. */
public final class ClientDetailDialog {

    private ClientDetailDialog() {
    }

    public static void show(int clientId) {
        boolean factures = Session.has(Permission.FACTURES_VIEW);
        Async.run(() -> {
            Client c = new ClientService().findDetails(clientId);
            List<Facture> f = factures ? new FacturationService().findFacturesClient(clientId) : List.of();
            return new Object[]{c, f};
        }, r -> {
            @SuppressWarnings("unchecked")
            List<Facture> f = (List<Facture>) r[1];
            open((Client) r[0], f, factures);
        });
    }

    private static void open(Client c, List<Facture> factures, boolean showFactures) {
        Dialog<ButtonType> d = Dialogs.base(new Dialog<>());
        Label name = new Label(c.getNom());
        name.getStyleClass().add("dialog-title");
        Label mail = new Label(c.getEmail());
        mail.getStyleClass().add("dialog-subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox head = new HBox(16, Avatar.of(c.getNom(), 56), new VBox(4, name, mail), spacer,
                Badge.of(c.isActif() ? "Compte actif" : "Compte inactif", c.isActif() ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL));
        head.setAlignment(Pos.CENTER_LEFT);

        double du = factures.stream().filter(f -> !f.estPayee()).mapToDouble(Facture::getResteAPayer).sum();
        HBox infos = new HBox(12,
                info(Icons.PHONE, "Téléphone", Fmt.orDash(c.getTelephone())),
                info(Icons.MAP, "Adresse", Fmt.orDash(c.getAdresse())),
                info(Icons.CALENDAR, "Client depuis", Fmt.date(c.getDateInscription())),
                info(Icons.PENDING, "Solde dû", showFactures ? Fmt.money(du) : "—"));

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add("app-tabs");
        tabs.getTabs().add(new Tab("Abonnements (" + c.getAbonnements().size() + ")", table(c.getAbonnements(), List.of(
                col("Offre", (Abonnement a) -> a.getOffre().getNom()),
                col("Début", (Abonnement a) -> Fmt.date(a.getDateDebut())),
                col("Fin", (Abonnement a) -> Fmt.date(a.getDateFin())),
                col("Mensualité", (Abonnement a) -> Fmt.money(a.getOffre().getPrixMensuel())),
                badge("Statut", Abonnement::getStatut)))));
        if (showFactures) {
            tabs.getTabs().add(new Tab("Factures (" + factures.size() + ")", table(factures, List.of(
                    col("N°", Facture::getNumero),
                    col("Période", (Facture f) -> Fmt.periode(f.getPeriode())),
                    col("Montant", (Facture f) -> Fmt.money(f.getMontant())),
                    col("Reste", (Facture f) -> Fmt.money(f.getResteAPayer())),
                    badge("Statut", Facture::getStatut)))));
        }
        tabs.getTabs().add(new Tab("Tickets (" + c.getTickets().size() + ")", table(c.getTickets(), List.of(
                col("Sujet", Ticket::getSujet),
                col("Ouverture", (Ticket t) -> Fmt.dateTime(t.getDateOuverture())),
                badge("Priorité", Ticket::getPriorite),
                badge("Statut", Ticket::getStatut)))));

        VBox content = new VBox(20, head, infos, tabs);
        content.setPrefWidth(820);
        d.getDialogPane().setContent(content);
        ButtonType close = new ButtonType("Fermer", ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().add(close);
        d.getDialogPane().lookupButton(close).getStyleClass().add("btn-secondary");
        d.show();
    }

    private static VBox info(org.kordamp.ikonli.Ikon icon, String label, String value) {
        Label l = new Label(label, Icons.of(icon, 14));
        l.getStyleClass().add("info-label");
        Label v = new Label(value);
        v.getStyleClass().add("info-value");
        v.setWrapText(true);
        VBox b = new VBox(4, l, v);
        b.getStyleClass().add("info-tile");
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setPrefWidth(200);
        return b;
    }

    private static <T> TableView<T> table(List<T> items, List<TableColumn<T, ?>> cols) {
        TableView<T> t = new TableView<>();
        t.getItems().setAll(items);
        t.getColumns().setAll(cols);
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        t.setPrefHeight(260);
        t.setFixedCellSize(44);
        Label empty = new Label("Aucun élément");
        empty.getStyleClass().add("muted");
        t.setPlaceholder(empty);
        t.getStyleClass().add("compact-table");
        return t;
    }

    private static <T> TableColumn<T, ?> col(String title, Function<T, String> f) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(f.apply(cd.getValue())));
        return c;
    }

    private static <T, E extends Enum<E>> TableColumn<T, ?> badge(String title, Function<T, E> f) {
        TableColumn<T, E> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(f.apply(cd.getValue())));
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(E item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                setGraphic(empty || item == null ? null : (Node) Badge.of(item));
            }
        });
        return c;
    }
}

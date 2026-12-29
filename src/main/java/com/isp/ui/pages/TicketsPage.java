package com.isp.ui.pages;

import com.isp.model.Client;
import com.isp.model.PrioriteTicket;
import com.isp.model.Role;
import com.isp.model.StatutTicket;
import com.isp.model.Technicien;
import com.isp.model.Ticket;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.ClientService;
import com.isp.service.ReseauService;
import com.isp.service.TicketService;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.Avatar;
import com.isp.ui.components.Badge;
import com.isp.ui.components.DataTable;
import com.isp.ui.components.DataTable.RowAction;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.FormDialog;
import com.isp.ui.components.Icons;
import com.isp.ui.components.Toast;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Support client : chaîne de traitement (Ouvert → Assigné → En cours → Clôturé), vue liste
 * (recherche, filtres, export) ou vue tableau par statut, assignation et suivi jusqu'à la clôture.
 */
public class TicketsPage extends Page {

    private final TicketService service = new TicketService();
    private final DataTable<Ticket> table = new DataTable<>();
    private final ComboBox<StatutTicket> statutFilter;
    private final Map<StatutTicket, VBox> stages = new EnumMap<>(StatutTicket.class);
    private final Map<StatutTicket, Label> stageValues = new EnumMap<>(StatutTicket.class);
    private final Map<StatutTicket, Label> stageSubs = new EnumMap<>(StatutTicket.class);
    private final HBox board = new HBox(14);
    private final StackPane body = new StackPane();
    private final ToggleButton listToggle = new ToggleButton("Liste", Icons.of(Icons.LIST, 15));
    private final ToggleButton boardToggle = new ToggleButton("Tableau", Icons.of(Icons.BOARD, 15));

    public TicketsPage() {
        super(Session.isClient() ? "Assistance" : "Tickets support",
                Session.isClient() ? "Signalez un problème et suivez le traitement de vos demandes."
                        : "Demandes des clients, assignation et suivi des interventions.");
        boolean client = Session.isClient();
        if (Session.has(Permission.TICKETS_CREATE)) {
            headerAction(client ? "Nouvelle demande" : "Nouveau ticket", Icons.ADD, true, () -> openForm(null));
        }
        table.searchPrompt(client ? "Rechercher une demande..." : "Sujet, client, technicien, n°...")
                .searchBy(t -> "#" + t.getId() + " " + t.getSujet() + " " + t.getClient().getNom() + " "
                        + (t.getTechnicien() == null ? "" : t.getTechnicien().getNom()))
                .exportName("tickets")
                .emptyMessage("Aucun ticket", client ? "Vous n'avez ouvert aucune demande." : "Aucun ticket ne correspond à vos critères.")
                .onOpen(TicketsPage::showDetail);
        table.nodeColumn("N°", Ticket::getId, t -> idTag(t.getId()), t -> "#" + t.getId(), 70);
        DataTable.shrinkable(table.nodeColumn("Sujet", t -> t.getSujet().toLowerCase(Fmt.FR), t -> {
            Region strip = new Region();
            strip.getStyleClass().addAll("prio-strip", "fill-" + Badge.tone(t.getPriorite()).name().toLowerCase());
            strip.setMinHeight(30);
            Label s = new Label(t.getSujet());
            s.getStyleClass().add("cell-title");
            VBox texts = new VBox(1, s);
            if (!client) {
                Label c = new Label(t.getClient().getNom());
                c.getStyleClass().add("cell-sub");
                texts.getChildren().add(c);
            }
            HBox h = new HBox(10, strip, texts);
            h.setAlignment(Pos.CENTER_LEFT);
            return h;
        }, Ticket::getSujet, 260));
        table.badgeColumn("Priorité", Ticket::getPriorite, 110);
        table.badgeColumn("Statut", Ticket::getStatut, 110);
        DataTable.shrinkable(table.nodeColumn("Technicien", t -> t.getTechnicien() == null ? "" : t.getTechnicien().getNom(), t -> {
            if (t.getTechnicien() == null) {
                Label l = new Label("Non assigné");
                l.getStyleClass().add("cell-sub");
                return l;
            }
            Label n = new Label(t.getTechnicien().getNom());
            HBox h = new HBox(8, Avatar.of(t.getTechnicien().getNom(), 24), n);
            h.setAlignment(Pos.CENTER_LEFT);
            return h;
        }, t -> t.getTechnicien() == null ? "" : t.getTechnicien().getNom(), 160));
        table.column("Ouverture", Ticket::getDateOuverture, Fmt::dateTime, 140);
        table.column("Clôture", Ticket::getDateCloture, Fmt::dateTime, 140);

        statutFilter = table.addFilter("Tous les statuts", Arrays.asList(StatutTicket.values()), Fmt::label, (t, s) -> t.getStatut() == s);
        table.addFilter("Toutes les priorités", Arrays.asList(PrioriteTicket.values()), Fmt::label, (t, p) -> t.getPriorite() == p);
        if (Session.user().getRole() == Role.TECHNICIEN) {
            ComboBox<String> mine = table.addFilter("Tous les tickets", List.of("moi", "libres"),
                    s -> s.equals("moi") ? "Assignés à moi" : "Non assignés",
                    (t, s) -> s.equals("moi") ? t.getTechnicien() != null && t.getTechnicien().getId() == Session.userId()
                            : t.getTechnicien() == null);
            mine.setValue("moi");
        }
        table.enableExport();

        List<RowAction<Ticket>> actions = new ArrayList<>();
        actions.add(RowAction.of("Détail", Icons.VIEW, TicketsPage::showDetail));
        if (Session.has(Permission.TICKETS_MANAGE)) {
            actions.add(RowAction.<Ticket>of("Assigner", Icons.ASSIGN, this::assign).when(this::open));
            actions.add(RowAction.<Ticket>of("Démarrer l'intervention", Icons.PLAY,
                    t -> act(t, service::demarrer, "Intervention démarrée.")).when(t -> t.getStatut() == StatutTicket.ASSIGNE));
            actions.add(RowAction.<Ticket>of("Clôturer", Icons.CHECK, this::close).when(this::open));
        }
        if (!client && (Session.has(Permission.TICKETS_CREATE) || Session.has(Permission.TICKETS_MANAGE))) {
            actions.add(RowAction.<Ticket>of("Modifier", Icons.EDIT, this::openForm).when(this::open));
        }
        if (Session.has(Permission.TICKETS_DELETE)) {
            actions.add(RowAction.<Ticket>of("Supprimer", Icons.DELETE, t -> {
                if (Dialogs.confirm("Supprimer le ticket", "Supprimer définitivement le ticket #" + t.getId() + " ?", "Supprimer", true)) {
                    act(t, service::delete, "Ticket supprimé.");
                }
            }).danger());
        }
        table.rowActions(2, actions);

        // bascule liste / tableau
        ToggleGroup g = new ToggleGroup();
        listToggle.setToggleGroup(g);
        boardToggle.setToggleGroup(g);
        listToggle.getStyleClass().add("segment");
        boardToggle.getStyleClass().add("segment");
        listToggle.setSelected(true);
        g.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null) {
                a.setSelected(true);
                return;
            }
            body.getChildren().setAll(b == listToggle ? table : board);
        });
        HBox seg = new HBox(listToggle, boardToggle);
        seg.getStyleClass().add("segmented");
        seg.setMinWidth(Region.USE_PREF_SIZE);
        headerNode(seg);

        statutFilter.valueProperty().addListener((o, a, b) -> highlightStage(b));
        body.getChildren().setAll(table);
        content.getChildren().addAll(buildPipeline(), body);
    }

    private static Node idTag(int id) {
        Label l = new Label("#" + id);
        l.getStyleClass().add("id-tag");
        return l;
    }

    // ---- chaîne de traitement ---------------------------------------------------------

    private HBox buildPipeline() {
        HBox p = new HBox();
        p.getStyleClass().add("pipeline");
        StatutTicket[] order = StatutTicket.values();
        for (int i = 0; i < order.length; i++) {
            StatutTicket s = order[i];
            Region bar = new Region();
            bar.getStyleClass().addAll("stage-bar", "fill-" + Badge.tone(s).name().toLowerCase());
            bar.setMaxWidth(36);
            Label label = new Label(Fmt.label(s));
            label.getStyleClass().add("stage-label");
            Label value = new Label("—");
            value.getStyleClass().add("stage-value");
            Label sub = new Label();
            sub.getStyleClass().add("stage-sub");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            HBox top = new HBox(8, label, sp);
            if (i < order.length - 1) {
                top.getChildren().add(Icons.of(Icons.ARROW_RIGHT, 16, "stage-arrow"));
            }
            top.setAlignment(Pos.CENTER_LEFT);
            VBox stage = new VBox(6, bar, top, value, sub);
            stage.getStyleClass().add("stage");
            if (i == 0) stage.getStyleClass().add("first");
            if (i == order.length - 1) stage.getStyleClass().add("last");
            HBox.setHgrow(stage, Priority.ALWAYS);
            stage.setMaxWidth(Double.MAX_VALUE);
            stage.setOnMouseClicked(e -> statutFilter.setValue(statutFilter.getValue() == s ? null : s));
            javafx.scene.control.Tooltip.install(stage, new javafx.scene.control.Tooltip("Filtrer la liste sur « " + Fmt.label(s) + " »"));
            stages.put(s, stage);
            stageValues.put(s, value);
            stageSubs.put(s, sub);
            p.getChildren().add(stage);
        }
        return p;
    }

    private void highlightStage(StatutTicket s) {
        stages.forEach((k, v) -> v.getStyleClass().remove("selected"));
        if (s != null && stages.containsKey(s)) {
            stages.get(s).getStyleClass().add("selected");
        }
    }

    private boolean open(Ticket t) {
        return t.getStatut() != StatutTicket.CLOTURE;
    }

    @Override
    public void refresh() {
        Async.run(service::findAll, list -> {
            table.setItems(list);
            for (StatutTicket s : StatutTicket.values()) {
                List<Ticket> in = list.stream().filter(t -> t.getStatut() == s).toList();
                stageValues.get(s).setText(String.valueOf(in.size()));
                long urg = in.stream().filter(t -> t.getPriorite() == PrioriteTicket.URGENTE).count();
                stageSubs.get(s).setText(switch (s) {
                    case OUVERT -> urg > 0 ? urg + " urgent(s) en attente" : "en attente d'assignation";
                    case ASSIGNE -> "technicien désigné";
                    case EN_COURS -> urg > 0 ? urg + " urgent(s) en intervention" : "intervention en cours";
                    case CLOTURE -> list.isEmpty() ? "—" : Fmt.percent(in.size() / (double) list.size()) + " des tickets résolus";
                });
            }
            long urgents = list.stream().filter(t -> open(t) && t.getPriorite() == PrioriteTicket.URGENTE).count();
            setSubtitle(list.size() + " ticket(s) · " + list.stream().filter(this::open).count() + " en cours de traitement · "
                    + urgents + " urgent(s) à traiter en priorité");
            renderBoard(list);
        });
    }

    // ---- vue tableau ----------------------------------------------------------------

    private void renderBoard(List<Ticket> list) {
        board.getChildren().clear();
        for (StatutTicket s : StatutTicket.values()) {
            List<Ticket> in = list.stream().filter(t -> t.getStatut() == s)
                    .sorted(Comparator.comparing((Ticket t) -> t.getPriorite().ordinal()).reversed()
                            .thenComparing(Ticket::getDateOuverture, Comparator.reverseOrder()))
                    .toList();
            Label title = new Label(Fmt.label(s));
            title.getStyleClass().add("board-title");
            Label count = new Label(String.valueOf(in.size()));
            count.getStyleClass().add("board-count");
            Region dot = new Region();
            dot.getStyleClass().addAll("metric-dot", "dot-" + Badge.tone(s).name().toLowerCase().replace("primary", "primary"));
            HBox head = new HBox(8, dot, title, count);
            head.setAlignment(Pos.CENTER_LEFT);
            head.getStyleClass().add("board-head");
            VBox col = new VBox(8, head);
            col.getStyleClass().add("board-column");
            HBox.setHgrow(col, Priority.ALWAYS);
            col.setMaxWidth(Double.MAX_VALUE);
            col.setPrefWidth(240);
            col.setMinWidth(180);
            int shown = 0;
            for (Ticket t : in) {
                if (shown++ == 12) {
                    Label more = new Label("+ " + (in.size() - 12) + " autre(s) — voir la vue liste");
                    more.getStyleClass().add("muted-small");
                    col.getChildren().add(more);
                    break;
                }
                col.getChildren().add(boardCard(t));
            }
            if (in.isEmpty()) {
                Label none = new Label("Aucun ticket");
                none.getStyleClass().add("muted-small");
                none.setStyle("-fx-padding: 8 4;");
                col.getChildren().add(none);
            }
            board.getChildren().add(col);
        }
    }

    private Node boardCard(Ticket t) {
        Label subject = new Label(t.getSujet());
        subject.getStyleClass().add("board-card-title");
        subject.setWrapText(true);
        Label client = new Label(t.getClient().getNom());
        client.getStyleClass().add("board-card-meta");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox top = new HBox(8, idTag(t.getId()), sp, Badge.of(t.getPriorite()));
        top.setAlignment(Pos.CENTER_LEFT);
        Label when = new Label(Fmt.relative(t.getDateOuverture()), Icons.of(Icons.PENDING, 13));
        when.getStyleClass().add("board-card-meta");
        Region sp2 = new Region();
        HBox.setHgrow(sp2, Priority.ALWAYS);
        HBox foot = new HBox(8, when, sp2);
        foot.setAlignment(Pos.CENTER_LEFT);
        if (t.getTechnicien() != null) {
            StackPane av = Avatar.of(t.getTechnicien().getNom(), 22);
            javafx.scene.control.Tooltip.install(av, new javafx.scene.control.Tooltip(t.getTechnicien().getNom()));
            foot.getChildren().add(av);
        }
        VBox card = new VBox(7, top, subject, client, foot);
        card.getStyleClass().add("board-card");
        card.setOnMouseClicked(e -> showDetail(t));
        return card;
    }

    // ---- actions --------------------------------------------------------------------

    private void close(Ticket t) {
        if (Dialogs.confirm("Clôturer le ticket", "Confirmez la résolution du ticket #" + t.getId() + " « " + t.getSujet() + " ».",
                "Clôturer", false)) {
            act(t, service::cloturer, "Ticket clôturé.");
        }
    }

    private void act(Ticket t, Consumer<Ticket> action, String done) {
        Async.exec(() -> action.accept(t), () -> {
            Toast.success(done);
            refresh();
        }, err -> {
            Toast.error(Async.message(err));
            refresh();
        });
    }

    private void assign(Ticket t) {
        Async.run(() -> new ReseauService().findTechniciens(), techs -> {
            FormDialog f = new FormDialog(Icons.ASSIGN, "Assigner le ticket #" + t.getId(), t.getSujet(), "Assigner");
            Technicien current = t.getTechnicien() == null ? null
                    : techs.stream().filter(x -> x.getId() == t.getTechnicien().getId()).findFirst().orElse(null);
            ComboBox<Technicien> tech = f.combo("Technicien", techs, current, x -> x.getNom() + " — " + Fmt.orDash(x.getSpecialite()), true, true);
            f.show(() -> service.assigner(t, tech.getValue()), () -> {
                Toast.success("Ticket assigné à " + tech.getValue().getNom() + ".");
                refresh();
            });
        });
    }

    private void openForm(Ticket existing) {
        boolean client = Session.isClient();
        if (existing == null && !client) {
            Async.run(() -> new ClientService().findActifs(), clients -> showForm(null, clients));
        } else {
            showForm(existing, List.of());
        }
    }

    private void showForm(Ticket existing, List<Client> clients) {
        boolean edit = existing != null;
        boolean client = Session.isClient();
        FormDialog f = new FormDialog(Icons.TICKETS, edit ? "Modifier le ticket #" + existing.getId() : client ? "Nouvelle demande" : "Nouveau ticket",
                edit ? existing.getClient().getNom() : client ? "Décrivez votre problème : un technicien vous répondra rapidement."
                        : "Enregistrez la demande d'un client.", edit ? "Enregistrer" : "Envoyer");
        ComboBox<Client> clientBox = null;
        if (!edit && !client) {
            clientBox = f.searchCombo("Client", clients, c -> c.getNom() + " — " + c.getEmail(),
                    c -> c.getNom() + " " + c.getEmail() + " " + c.getTelephone(),
                    "Rechercher par nom, email ou téléphone...", true, true);
        }
        TextField sujet = f.text("Sujet", edit ? existing.getSujet() : "", "Ex. Pas de connexion internet", true, true);
        ComboBox<PrioriteTicket> prio = f.combo("Priorité", Arrays.asList(PrioriteTicket.values()),
                edit ? existing.getPriorite() : PrioriteTicket.NORMALE, Fmt::label, true, true);
        TextArea desc = f.area("Description", edit ? existing.getDescription() : "", "Détaillez le problème rencontré...");
        ComboBox<Client> cb = clientBox;
        f.show(() -> {
            if (edit) {
                service.update(existing, sujet.getText(), desc.getText(), prio.getValue());
            } else {
                service.create(cb == null ? null : cb.getValue(), sujet.getText(), desc.getText(), prio.getValue());
            }
        }, () -> {
            Toast.success(edit ? "Ticket mis à jour." : client ? "Votre demande a été envoyée." : "Ticket créé.");
            refresh();
        });
    }

    public static void showDetail(Ticket t) {
        Dialog<ButtonType> d = Dialogs.base(new Dialog<>());
        HBox head = Dialogs.header(Icons.TICKETS, "#" + t.getId() + " · " + t.getSujet(), t.getClient().getNom(), "primary");
        HBox badges = new HBox(8, Badge.of(t.getStatut()), Badge.of(t.getPriorite()));
        badges.setAlignment(Pos.CENTER_LEFT);
        Label desc = new Label(t.getDescription() == null || t.getDescription().isBlank() ? "Aucune description." : t.getDescription());
        desc.setWrapText(true);
        desc.getStyleClass().add("ticket-description");
        desc.setMaxWidth(Double.MAX_VALUE);
        HBox infos = new HBox(12,
                tile("Ouvert le", Fmt.dateTime(t.getDateOuverture())),
                tile("Technicien", t.getTechnicien() == null ? "Non assigné" : t.getTechnicien().getNom()),
                tile("Clôturé le", Fmt.dateTime(t.getDateCloture())));
        VBox content = new VBox(18, head, badges, desc, infos);
        content.setPrefWidth(600);
        d.getDialogPane().setContent(content);
        ButtonType close = new ButtonType("Fermer", ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().add(close);
        d.getDialogPane().lookupButton(close).getStyleClass().add("btn-secondary");
        d.show();
    }

    private static VBox tile(String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("info-label");
        Label v = new Label(value);
        v.getStyleClass().add("info-value");
        VBox b = new VBox(4, l, v);
        b.getStyleClass().add("info-tile");
        HBox.setHgrow(b, Priority.ALWAYS);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setPrefWidth(180);
        return b;
    }
}

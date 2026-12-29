package com.isp.ui;

import com.isp.dao.AlerteDao;
import com.isp.dao.EquipementDao;
import com.isp.model.Equipement;
import com.isp.model.EtatEquipement;
import com.isp.model.StatutTicket;
import com.isp.model.Utilisateur;
import com.isp.security.Permission;
import com.isp.security.Session;
import com.isp.service.AuthService;
import com.isp.service.TicketService;
import com.isp.ui.components.Async;
import com.isp.ui.components.Avatar;
import com.isp.ui.components.BrandMark;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.Icons;
import com.isp.ui.pages.AbonnementsPage;
import com.isp.ui.pages.ClientDashboardPage;
import com.isp.ui.pages.ClientsPage;
import com.isp.ui.pages.DashboardPage;
import com.isp.ui.pages.FacturesPage;
import com.isp.ui.pages.JournalPage;
import com.isp.ui.pages.OffresPage;
import com.isp.ui.pages.PaiementsPage;
import com.isp.ui.pages.ProfilPage;
import com.isp.ui.pages.ReseauPage;
import com.isp.ui.pages.TicketsPage;
import com.isp.ui.pages.UtilisateursPage;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.Popup;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Structure principale : barre latérale « encre » repliable (marque, état du réseau en direct, navigation),
 * barre de commande (fil d'Ariane, palette de navigation Ctrl+K, horloge, actions) et zone de contenu.
 */
public class MainLayout extends BorderPane {

    private record Entry(String key, String section, String label, Ikon icon, Permission permission, Supplier<Page> factory) {
    }

    private static final double SIDEBAR_W = 244;
    private static final double SIDEBAR_COLLAPSED_W = 72;

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<String, Page> pages = new LinkedHashMap<>();
    private final Map<String, ToggleButton> navButtons = new LinkedHashMap<>();
    private final Map<String, Label> navCounters = new LinkedHashMap<>();
    private final List<Node> expandedOnly = new ArrayList<>();
    private final List<Node> collapsedOnly = new ArrayList<>();
    private final ToggleGroup navGroup = new ToggleGroup();
    private final StackPane pageHolder = new StackPane();
    private final Label breadcrumb = new Label();
    private final Label crumbSection = new Label();
    private final Label bellCount = new Label();
    private final Button themeButton = new Button();
    private final Button collapseButton = new Button();
    private final Label netValue = new Label("—");
    private final Label netSub = new Label("Chargement...");
    private final Region netFill = new Region();
    private final Circle netDot = new Circle(4);
    private final Label clockTime = new Label();
    private final Label clockDate = new Label();
    private VBox sidebar;
    private boolean collapsed;
    private String current;

    public MainLayout() {
        getStyleClass().add("main-layout");
        boolean client = Session.isClient();
        register(new Entry("dashboard", null, client ? "Mon espace" : "Tableau de bord", Icons.DASHBOARD,
                Permission.DASHBOARD_VIEW, client ? ClientDashboardPage::new : DashboardPage::new));
        register(new Entry("clients", "Commercial", "Clients", Icons.CLIENTS, Permission.CLIENTS_VIEW, ClientsPage::new));
        register(new Entry("offres", client ? "Mes services" : "Commercial", client ? "Nos offres" : "Offres",
                Icons.OFFRES, Permission.OFFRES_VIEW, OffresPage::new));
        register(new Entry("abonnements", client ? "Mes services" : "Commercial", client ? "Mes abonnements" : "Abonnements",
                Icons.ABONNEMENTS, Permission.ABONNEMENTS_VIEW, AbonnementsPage::new));
        register(new Entry("factures", client ? "Mes services" : "Finance", client ? "Mes factures" : "Factures",
                Icons.FACTURES, Permission.FACTURES_VIEW, FacturesPage::new));
        register(new Entry("paiements", client ? "Mes services" : "Finance", client ? "Mes paiements" : "Paiements",
                Icons.PAIEMENTS, Permission.PAIEMENTS_VIEW, PaiementsPage::new));
        register(new Entry("reseau", "Technique", "Supervision réseau", Icons.RESEAU, Permission.RESEAU_VIEW, ReseauPage::new));
        register(new Entry("tickets", client ? "Mes services" : "Technique", client ? "Assistance" : "Tickets support",
                Icons.TICKETS, Permission.TICKETS_VIEW, TicketsPage::new));
        register(new Entry("utilisateurs", "Administration", "Utilisateurs", Icons.USERS, Permission.USERS_MANAGE, UtilisateursPage::new));
        register(new Entry("journal", "Administration", "Journal d'activité", Icons.JOURNAL, Permission.JOURNAL_VIEW, JournalPage::new));
        register(new Entry("profil", "Compte", "Mon profil", Icons.PROFIL, Permission.DASHBOARD_VIEW, ProfilPage::new));

        sidebar = buildSidebar();
        setLeft(sidebar);
        BorderPane center = new BorderPane(pageHolder);
        center.setTop(buildTopbar());
        center.getStyleClass().add("main-center");
        setCenter(center);
        startClock();
        sceneProperty().addListener((o, a, s) -> {
            if (s != null) {
                s.getAccelerators().put(new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN), this::openPalette);
                s.getAccelerators().put(new KeyCodeCombination(KeyCode.B, KeyCombination.SHORTCUT_DOWN), this::toggleSidebar);
            }
        });
        navigate("dashboard");
    }

    private void register(Entry e) {
        if (Session.has(e.permission())) {
            entries.put(e.key(), e);
        }
    }

    // ---- barre latérale ------------------------------------------------------------

    private VBox buildSidebar() {
        Label w1 = new Label("ISP");
        w1.getStyleClass().add("brand-word-accent");
        Label w2 = new Label("Automation");
        w2.getStyleClass().add("brand-word");
        HBox word = new HBox(5, w1, w2);
        Label tag = new Label(Session.isClient() ? "Espace abonné" : "Opérations FAI");
        tag.getStyleClass().add("brand-tag");
        VBox texts = new VBox(0, word, tag);
        expandedOnly.add(texts);
        javafx.scene.layout.Pane mark = BrandMark.of(36);
        mark.setOnMouseClicked(e -> navigate("dashboard"));
        HBox brand = new HBox(11, mark, texts);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.getStyleClass().add("brand");

        VBox nav = new VBox(2);
        nav.getStyleClass().add("nav");
        if (entries.containsKey("reseau")) {
            Node status = networkStatus();
            VBox.setMargin(status, new javafx.geometry.Insets(2, 0, 4, 0));
            nav.getChildren().add(status);
        }
        String section = "";
        for (Entry e : entries.values()) {
            String s = e.section() == null ? "" : e.section();
            if (!s.equals(section) && !s.isEmpty()) {
                Label sl = new Label(s.toUpperCase(Fmt.FR));
                sl.getStyleClass().add("nav-section");
                expandedOnly.add(sl);
                Region line = new Region();
                line.getStyleClass().add("nav-section-line");
                VBox.setMargin(line, new javafx.geometry.Insets(12, 14, 8, 14));
                collapsedOnly.add(line);
                nav.getChildren().addAll(sl, line);
            }
            section = s;
            nav.getChildren().add(navButton(e));
        }
        ScrollPane navScroll = new ScrollPane(nav);
        navScroll.setFitToWidth(true);
        navScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        navScroll.getStyleClass().add("nav-scroll");
        VBox.setVgrow(navScroll, Priority.ALWAYS);

        Utilisateur u = Session.user();
        Label un = new Label(u.getNom());
        un.getStyleClass().add("user-name");
        Label ur = new Label(Fmt.label(u.getRole()));
        ur.getStyleClass().add("user-role");
        VBox userTexts = new VBox(1, un, ur);
        HBox.setHgrow(userTexts, Priority.ALWAYS);
        expandedOnly.add(userTexts);
        Button logout = new Button();
        logout.setGraphic(Icons.of(Icons.LOGOUT, 18));
        logout.getStyleClass().addAll("icon-button", "logout-button");
        logout.setTooltip(new Tooltip("Se déconnecter"));
        logout.setOnAction(e -> logout());
        expandedOnly.add(logout);
        StackPane avatar = Avatar.of(u.getNom(), 34);
        avatar.setCursor(javafx.scene.Cursor.HAND);
        avatar.setOnMouseClicked(e -> navigate("profil"));
        Tooltip.install(avatar, new Tooltip(u.getNom() + " — " + Fmt.label(u.getRole())));
        HBox userCard = new HBox(10, avatar, userTexts, logout);
        userCard.setAlignment(Pos.CENTER_LEFT);
        userCard.getStyleClass().add("user-card");

        VBox sb = new VBox(brand, navScroll, userCard);
        sb.getStyleClass().add("sidebar");
        sb.setPrefWidth(SIDEBAR_W);
        sb.setMinWidth(SIDEBAR_W);
        sb.setMaxWidth(SIDEBAR_W);
        collapsedOnly.forEach(n -> {
            n.setVisible(false);
            n.setManaged(false);
        });
        return sb;
    }

    /** Module « état du réseau » : disponibilité en direct, cliquable vers la supervision. */
    private Node networkStatus() {
        netDot.setStyle("-fx-fill: #2EE6C5;");
        Circle halo = new Circle(4);
        halo.setStyle("-fx-fill: transparent; -fx-stroke: #2EE6C5; -fx-stroke-width: 1.4;");
        javafx.animation.ScaleTransition st = new javafx.animation.ScaleTransition(Duration.millis(1800), halo);
        st.setFromX(1);
        st.setFromY(1);
        st.setToX(2.6);
        st.setToY(2.6);
        FadeTransition ft = new FadeTransition(Duration.millis(1800), halo);
        ft.setFromValue(0.9);
        ft.setToValue(0);
        ParallelTransition pulse = new ParallelTransition(st, ft);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();
        StackPane live = new StackPane(halo, netDot);
        live.setMinSize(12, 12);
        live.setMaxSize(12, 12);

        Label title = new Label("Réseau");
        title.getStyleClass().add("net-status-title");
        netValue.getStyleClass().add("net-status-value");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox top = new HBox(8, live, title, sp, netValue);
        top.setAlignment(Pos.CENTER_LEFT);
        netSub.getStyleClass().add("net-status-sub");
        Region track = new Region();
        track.getStyleClass().add("net-track");
        netFill.getStyleClass().add("net-fill");
        netFill.setMaxWidth(0);
        StackPane bar = new StackPane(track, netFill);
        StackPane.setAlignment(netFill, Pos.CENTER_LEFT);
        VBox box = new VBox(7, top, bar, netSub);
        box.getStyleClass().add("net-status");
        box.setOnMouseClicked(e -> navigate("reseau"));
        Tooltip.install(box, new Tooltip("Ouvrir la supervision réseau"));
        expandedOnly.add(box);
        return box;
    }

    private ToggleButton navButton(Entry e) {
        Label text = new Label(e.label());
        text.getStyleClass().add("nav-text");
        expandedOnly.add(text);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        expandedOnly.add(spacer);
        Label counter = new Label();
        counter.getStyleClass().add("nav-counter");
        counter.setVisible(false);
        counter.setManaged(false);
        FontIcon icon = Icons.of(e.icon(), 19, "nav-icon");
        Region indicator = new Region();
        indicator.getStyleClass().add("nav-indicator");
        HBox box = new HBox(12, indicator, icon, text, spacer, counter);
        box.setAlignment(Pos.CENTER_LEFT);
        ToggleButton b = new ToggleButton();
        b.setGraphic(box);
        b.setMaxWidth(Double.MAX_VALUE);
        b.getStyleClass().add("nav-button");
        b.setToggleGroup(navGroup);
        b.setTooltip(new Tooltip(e.label()));
        b.setOnAction(ev -> {
            if (!b.isSelected()) {
                b.setSelected(true);
            }
            navigate(e.key());
        });
        navButtons.put(e.key(), b);
        navCounters.put(e.key(), counter);
        return b;
    }

    private void toggleSidebar() {
        collapsed = !collapsed;
        expandedOnly.forEach(n -> {
            n.setVisible(!collapsed);
            n.setManaged(!collapsed);
        });
        collapsedOnly.forEach(n -> {
            n.setVisible(collapsed);
            n.setManaged(collapsed);
        });
        // les compteurs restent visibles (pastille) quand ils ont une valeur
        navCounters.values().forEach(c -> c.setManaged(c.isVisible()));
        if (collapsed) {
            sidebar.getStyleClass().add("collapsed");
        } else {
            sidebar.getStyleClass().remove("collapsed");
        }
        double w = collapsed ? SIDEBAR_COLLAPSED_W : SIDEBAR_W;
        Timeline t = new Timeline(new KeyFrame(Duration.millis(180),
                new javafx.animation.KeyValue(sidebar.prefWidthProperty(), w),
                new javafx.animation.KeyValue(sidebar.minWidthProperty(), w),
                new javafx.animation.KeyValue(sidebar.maxWidthProperty(), w)));
        t.play();
        collapseButton.setGraphic(Icons.of(collapsed ? Icons.EXPAND : Icons.COLLAPSE, 18));
        collapseButton.setTooltip(new Tooltip(collapsed ? "Déplier le menu (Ctrl+B)" : "Replier le menu (Ctrl+B)"));
    }

    // ---- barre de commande ------------------------------------------------------------

    private HBox buildTopbar() {
        collapseButton.setGraphic(Icons.of(Icons.COLLAPSE, 18));
        collapseButton.getStyleClass().addAll("icon-button", "topbar-button", "plain");
        collapseButton.setTooltip(new Tooltip("Replier le menu (Ctrl+B)"));
        collapseButton.setOnAction(e -> toggleSidebar());

        crumbSection.getStyleClass().add("crumb-section");
        breadcrumb.getStyleClass().add("breadcrumb");
        HBox crumbs = new HBox(6, crumbSection, Icons.of(Icons.NEXT, 14, "crumb-sep"), breadcrumb);
        crumbs.setAlignment(Pos.CENTER_LEFT);
        crumbs.setMinWidth(Region.USE_PREF_SIZE);

        Label cmdText = new Label("Aller à une page...");
        cmdText.getStyleClass().add("command-text");
        Region cs = new Region();
        HBox.setHgrow(cs, Priority.ALWAYS);
        Label kbd = new Label("Ctrl K");
        kbd.getStyleClass().add("kbd");
        HBox cmdBox = new HBox(10, Icons.of(Icons.SEARCH, 17, "search-icon"), cmdText, cs, kbd);
        cmdBox.setAlignment(Pos.CENTER_LEFT);
        Button command = new Button();
        command.setGraphic(cmdBox);
        command.getStyleClass().add("command-button");
        command.setOnAction(e -> openPalette());
        cmdBox.prefWidthProperty().bind(command.widthProperty().subtract(24));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        clockTime.getStyleClass().add("clock-time");
        clockDate.getStyleClass().add("clock-date");
        HBox clock = new HBox(8, clockTime, clockDate);
        clock.setAlignment(Pos.BASELINE_LEFT);
        clock.getStyleClass().add("clock-chip");
        clock.setMinWidth(Region.USE_PREF_SIZE);

        Button refresh = topButton(Icons.REFRESH, "Actualiser les données");
        refresh.setOnAction(e -> refreshCurrent());

        updateThemeIcon();
        themeButton.getStyleClass().addAll("icon-button", "topbar-button");
        themeButton.setOnAction(e -> {
            App.toggleTheme();
            updateThemeIcon();
        });

        HBox right = new HBox(8, clock, refresh, themeButton);
        right.setAlignment(Pos.CENTER_RIGHT);

        if (entries.containsKey("reseau")) {
            Button bell = topButton(Icons.ALERTES, "Alertes réseau non traitées");
            bellCount.getStyleClass().add("bell-count");
            bellCount.setVisible(false);
            StackPane bellWrap = new StackPane(bell, bellCount);
            StackPane.setAlignment(bellCount, Pos.TOP_RIGHT);
            bellCount.setMouseTransparent(true);
            bell.setOnAction(e -> {
                navigate("reseau");
                if (pages.get("reseau") instanceof ReseauPage rp) {
                    rp.showAlertes();
                }
            });
            right.getChildren().add(bellWrap);
        }

        Utilisateur u = Session.user();
        Button profile = new Button(null, Avatar.of(u.getNom(), 34));
        profile.getStyleClass().add("profile-chip");
        profile.setTooltip(new Tooltip(u.getNom() + " — mon profil"));
        profile.setOnAction(e -> navigate("profil"));
        right.getChildren().add(profile);

        HBox bar = new HBox(14, collapseButton, crumbs, command, spacer, right);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("topbar");
        return bar;
    }

    private Button topButton(Ikon icon, String tip) {
        Button b = new Button();
        b.setGraphic(Icons.of(icon, 18));
        b.getStyleClass().addAll("icon-button", "topbar-button");
        b.setTooltip(new Tooltip(tip));
        return b;
    }

    private void updateThemeIcon() {
        themeButton.setGraphic(Icons.of(Theme.isDark() ? Icons.SUN : Icons.MOON, 18));
        themeButton.setTooltip(new Tooltip(Theme.isDark() ? "Passer en thème clair" : "Passer en thème sombre"));
    }

    private void startClock() {
        DateTimeFormatter hm = DateTimeFormatter.ofPattern("HH:mm");
        DateTimeFormatter day = DateTimeFormatter.ofPattern("EEE d MMM", Fmt.FR);
        Runnable tick = () -> {
            clockTime.setText(LocalTime.now().format(hm));
            clockDate.setText(Fmt.capitalize(LocalDate.now().format(day)));
        };
        tick.run();
        Timeline t = new Timeline(new KeyFrame(Duration.seconds(15), e -> tick.run()));
        t.setCycleCount(Animation.INDEFINITE);
        t.play();
        sceneProperty().addListener((o, a, s) -> {
            if (s == null) {
                t.stop();
            }
        });
    }

    // ---- palette de navigation (Ctrl+K) ------------------------------------------------

    private void openPalette() {
        if (getScene() == null) {
            return;
        }
        Popup popup = new Popup();
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);

        TextField q = new TextField();
        q.setPromptText("Rechercher une page, une rubrique...");
        HBox.setHgrow(q, Priority.ALWAYS);
        HBox search = new HBox(10, Icons.of(Icons.SEARCH, 20, "search-icon"), q);
        search.setAlignment(Pos.CENTER_LEFT);
        search.getStyleClass().add("palette-search");

        VBox list = new VBox(2);
        list.getStyleClass().add("palette-list");
        List<Entry> shown = new ArrayList<>();
        int[] active = {0};

        Runnable render = () -> {
            String s = q.getText() == null ? "" : q.getText().trim().toLowerCase(Fmt.FR);
            list.getChildren().clear();
            shown.clear();
            for (Entry e : entries.values()) {
                String hay = (e.label() + " " + (e.section() == null ? "vue d'ensemble" : e.section())).toLowerCase(Fmt.FR);
                if (s.isEmpty() || hay.contains(s)) {
                    shown.add(e);
                }
            }
            active[0] = Math.min(active[0], Math.max(0, shown.size() - 1));
            for (int i = 0; i < shown.size(); i++) {
                Entry e = shown.get(i);
                StackPane ic = new StackPane(Icons.of(e.icon(), 16));
                ic.getStyleClass().add("panel-icon");
                Label t = new Label(e.label());
                t.getStyleClass().add("palette-item-title");
                Label sub = new Label(e.section() == null ? "Vue d'ensemble" : e.section());
                sub.getStyleClass().add("palette-item-sub");
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                HBox row = new HBox(12, ic, new VBox(0, t, sub), sp);
                if (e.key().equals(current)) {
                    Label here = new Label("Page actuelle");
                    here.getStyleClass().add("palette-item-sub");
                    row.getChildren().add(here);
                }
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("palette-item");
                if (i == active[0]) {
                    row.getStyleClass().add("active");
                }
                row.setOnMouseClicked(ev -> {
                    popup.hide();
                    navigate(e.key());
                });
                list.getChildren().add(row);
            }
            if (shown.isEmpty()) {
                Label none = new Label("Aucune page ne correspond.");
                none.getStyleClass().add("muted");
                none.setStyle("-fx-padding: 14;");
                list.getChildren().add(none);
            }
        };
        q.textProperty().addListener((o, a, b) -> {
            active[0] = 0;
            render.run();
        });
        q.setOnKeyPressed(ev -> {
            if (ev.getCode() == KeyCode.DOWN && !shown.isEmpty()) {
                active[0] = (active[0] + 1) % shown.size();
                render.run();
                ev.consume();
            } else if (ev.getCode() == KeyCode.UP && !shown.isEmpty()) {
                active[0] = (active[0] - 1 + shown.size()) % shown.size();
                render.run();
                ev.consume();
            } else if (ev.getCode() == KeyCode.ENTER && !shown.isEmpty()) {
                Entry target = shown.get(active[0]);
                popup.hide();
                navigate(target.key());
            }
        });
        render.run();

        Label hint = new Label("↑ ↓ pour choisir · Entrée pour ouvrir · Échap pour fermer");
        hint.getStyleClass().add("muted-small");
        HBox foot = new HBox(hint);
        foot.getStyleClass().add("palette-foot");

        ScrollPane sc = new ScrollPane(list);
        sc.setFitToWidth(true);
        sc.getStyleClass().add("transparent-scroll");
        sc.setMaxHeight(380);
        sc.setPrefViewportHeight(Math.min(380, entries.size() * 52.0));
        VBox box = new VBox(search, sc, foot);
        box.getStyleClass().add("palette");
        box.setPrefWidth(540);
        box.getStylesheets().setAll(Theme.stylesheets());
        popup.getContent().add(box);

        Bounds b = localToScreen(getBoundsInLocal());
        popup.show(getScene().getWindow(), b.getMinX() + (b.getWidth() - 540) / 2, b.getMinY() + 90);
        q.requestFocus();
    }

    // ---- navigation ------------------------------------------------------------

    public void navigate(String key) {
        Entry e = entries.get(key);
        if (e == null) {
            return;
        }
        ToggleButton b = navButtons.get(key);
        if (b != null) {
            b.setSelected(true);
        }
        breadcrumb.setText(e.label());
        crumbSection.setText(e.section() == null ? (Session.isClient() ? "Espace client" : "Vue d'ensemble") : e.section());
        Page page = pages.computeIfAbsent(key, k -> {
            Page p = e.factory().get();
            p.setEyebrow(e.section() == null ? null : e.section());
            return p;
        });
        boolean changed = !key.equals(current);
        current = key;
        if (changed) {
            page.setOpacity(0);
            page.setTranslateY(10);
            pageHolder.getChildren().setAll(page);
            FadeTransition f = new FadeTransition(Duration.millis(240), page);
            f.setToValue(1);
            TranslateTransition t = new TranslateTransition(Duration.millis(240), page);
            t.setToY(0);
            new ParallelTransition(f, t).play();
        }
        page.refresh();
        refreshBadges();
    }

    private void refreshCurrent() {
        if (current != null && pages.containsKey(current)) {
            pages.get(current).refresh();
            refreshBadges();
        }
    }

    /** Compteurs de la navigation (alertes, tickets ouverts) et module d'état du réseau. */
    public void refreshBadges() {
        boolean reseau = entries.containsKey("reseau");
        boolean tickets = entries.containsKey("tickets");
        Async.run(() -> {
            long alertes = reseau ? new AlerteDao().countNonTraitees() : 0;
            long ouverts = tickets ? new TicketService().findAll().stream()
                    .filter(t -> t.getStatut() != StatutTicket.CLOTURE).count() : 0;
            List<Equipement> eqs = reseau ? new EquipementDao().findAll() : List.of();
            return new Object[]{alertes, ouverts, eqs};
        }, r -> {
            long alertes = (Long) r[0];
            setCounter("reseau", alertes);
            setCounter("tickets", (Long) r[1]);
            bellCount.setText(alertes > 99 ? "99+" : String.valueOf(alertes));
            bellCount.setVisible(alertes > 0);
            @SuppressWarnings("unchecked")
            List<Equipement> eqs = (List<Equipement>) r[2];
            updateNetwork(eqs);
        }, err -> { /* compteurs non essentiels */ });
    }

    private void updateNetwork(List<Equipement> eqs) {
        if (eqs.isEmpty()) {
            netValue.setText("—");
            netSub.setText("Aucun équipement supervisé");
            netFill.setMaxWidth(0);
            return;
        }
        long on = eqs.stream().filter(e -> e.getEtat() == EtatEquipement.EN_LIGNE).count();
        long off = eqs.stream().filter(e -> e.getEtat() == EtatEquipement.HORS_LIGNE).count();
        double ratio = on / (double) eqs.size();
        netValue.setText(Math.round(ratio * 100) + " %");
        netSub.setText(on + "/" + eqs.size() + " en ligne" + (off > 0 ? " · " + off + " hors ligne" : ""));
        netFill.getStyleClass().removeAll("warn", "bad");
        String color = "#2EE6C5";
        if (ratio < 0.75) {
            netFill.getStyleClass().add("bad");
            color = "#EC4647";
        } else if (ratio < 0.95) {
            netFill.getStyleClass().add("warn");
            color = "#FBB315";
        }
        netDot.setStyle("-fx-fill: " + color + ";");
        double width = 196 * ratio;
        new Timeline(new KeyFrame(Duration.millis(600),
                new javafx.animation.KeyValue(netFill.maxWidthProperty(), width))).play();
    }

    private void setCounter(String key, long n) {
        Label l = navCounters.get(key);
        if (l != null) {
            l.setText(String.valueOf(n));
            l.setVisible(n > 0);
            l.setManaged(n > 0);
        }
    }

    private void logout() {
        if (Dialogs.confirm("Se déconnecter", "Voulez-vous vraiment fermer votre session ?", "Se déconnecter", false)) {
            Async.exec(() -> new AuthService().logout(), () -> App.showLogin(null));
        }
    }
}

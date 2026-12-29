package com.isp.ui.pages;

import com.isp.model.Role;
import com.isp.model.Technicien;
import com.isp.model.Utilisateur;
import com.isp.security.Session;
import com.isp.service.UtilisateurService;
import com.isp.service.Validators;
import com.isp.ui.Page;
import com.isp.ui.components.Async;
import com.isp.ui.components.Badge;
import com.isp.ui.components.DataTable;
import com.isp.ui.components.DataTable.RowAction;
import com.isp.ui.components.Dialogs;
import com.isp.ui.components.Fmt;
import com.isp.ui.components.FormDialog;
import com.isp.ui.components.Icons;
import com.isp.ui.components.Toast;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import com.isp.ui.components.Avatar;
import com.isp.ui.components.MetricStrip;
import javafx.scene.layout.HBox;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Administration des comptes du personnel et rappel de la matrice des droits. */
public class UtilisateursPage extends Page {

    private static final List<Role> STAFF_ROLES = List.of(Role.ADMIN, Role.TECHNICIEN);
    private final UtilisateurService service = new UtilisateurService();
    private final DataTable<Utilisateur> table = new DataTable<>();
    private final MetricStrip team = new MetricStrip();
    private final Map<Role, MetricStrip.Metric> roleMetrics = new EnumMap<>(Role.class);
    private final Map<Role, HBox> roleStacks = new EnumMap<>(Role.class);
    private final ComboBox<Role> roleFilter;

    public UtilisateursPage() {
        super("Utilisateurs", "Comptes du personnel et rôles d'accès.");
        headerAction("Nouvel utilisateur", Icons.ADD, true, () -> openForm(null));
        table.searchPrompt("Nom, e-mail...")
                .searchBy(u -> u.getNom() + " " + u.getEmail())
                .exportName("utilisateurs");
        table.titleColumn("Utilisateur", Utilisateur::getNom, Utilisateur::getEmail, true, 260);
        table.badgeColumn("Rôle", Utilisateur::getRole, 160);
        table.column("Spécialité", u -> u instanceof Technicien t ? t.getSpecialite() : null, s -> s, 170);
        table.column("Créé le", u -> u.getDateCreation() == null ? null : u.getDateCreation().toLocalDate(), Fmt::date, 110);
        table.nodeColumn("Statut", Utilisateur::isActif,
                u -> Badge.of(u.isActif() ? "Actif" : "Désactivé", u.isActif() ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL),
                u -> u.isActif() ? "Actif" : "Désactivé", 110);
        roleFilter = table.addFilter("Tous les rôles", STAFF_ROLES, Fmt::label, (u, r) -> u.getRole() == r);
        table.enableExport();
        int me = Session.userId();
        table.rowActions(2, List.of(
                RowAction.of("Modifier", Icons.EDIT, this::openForm),
                RowAction.of("Réinitialiser le mot de passe", Icons.KEY, this::resetPassword),
                RowAction.<Utilisateur>of("Désactiver", Icons.ACCOUNT_OFF, u -> toggle(u, false)).when(u -> u.isActif() && u.getId() != me),
                RowAction.<Utilisateur>of("Réactiver", Icons.ACCOUNT_ON, u -> toggle(u, true)).when(u -> !u.isActif()),
                RowAction.<Utilisateur>of("Supprimer", Icons.DELETE, this::delete).when(u -> u.getId() != me).danger()));
        for (Role r : STAFF_ROLES) {
            String plural = switch (r) {
                case ADMIN -> "Administrateurs";
                case TECHNICIEN -> "Techniciens";
                default -> Fmt.label(r);
            };
            MetricStrip.Metric m = team.add(plural, switch (r) {
                case ADMIN -> "primary";
                case TECHNICIEN -> "warning";
                default -> "success";
            });
            HBox stack = new HBox();
            m.extra(stack);
            m.onClick(() -> roleFilter.setValue(r));
            roleMetrics.put(r, m);
            roleStacks.put(r, stack);
        }
        content.getChildren().addAll(team, table);
    }

    @Override
    public void refresh() {
        Async.run(service::findStaff, list -> {
            table.setItems(list);
            for (Role r : STAFF_ROLES) {
                List<Utilisateur> in = list.stream().filter(u -> u.getRole() == r).toList();
                long off = in.stream().filter(u -> !u.isActif()).count();
                roleMetrics.get(r).value(String.valueOf(in.size()))
                        .caption(off > 0 ? off + " compte(s) désactivé(s)" : "tous actifs");
                roleStacks.get(r).getChildren().setAll(Avatar.stack(in.stream().map(Utilisateur::getNom).toList(), 26, 4));
            }
            setSubtitle(list.size() + " compte(s) du personnel · les clients se connectent avec leur propre compte.");
        });
    }

    private void openForm(Utilisateur existing) {
        boolean edit = existing != null;
        FormDialog f = new FormDialog(Icons.USERS, edit ? "Modifier l'utilisateur" : "Nouvel utilisateur",
                edit ? existing.getEmail() : "Compte d'accès pour un membre du personnel.", edit ? "Enregistrer" : "Créer le compte");
        TextField nom = f.text("Nom complet", edit ? existing.getNom() : "", "Prénom Nom", true, true);
        TextField email = f.text("E-mail", edit ? existing.getEmail() : "", "prenom.nom@isp.ma", true, true);
        ComboBox<Role> role = f.combo("Rôle", STAFF_ROLES, edit ? existing.getRole() : Role.TECHNICIEN, Fmt::label, true, false);
        TextField spec = f.text("Spécialité (technicien)", edit && existing instanceof Technicien t ? t.getSpecialite() : "",
                "Ex. Réseau fibre", false, false);
        spec.disableProperty().bind(role.valueProperty().isNotEqualTo(Role.TECHNICIEN));
        PasswordField pwd = edit ? null : f.password("Mot de passe initial", "Au moins " + Validators.MIN_PASSWORD + " caractères", true, true);
        f.show(() -> {
            if (edit) {
                service.update(existing, nom.getText(), email.getText(), role.getValue(), spec.getText());
            } else {
                service.create(nom.getText(), email.getText(), role.getValue(), spec.getText(), pwd.getText());
            }
        }, () -> {
            Toast.success(edit ? "Utilisateur mis à jour." : "Compte créé.");
            refresh();
        });
    }

    private void resetPassword(Utilisateur u) {
        FormDialog f = new FormDialog(Icons.KEY, "Réinitialiser le mot de passe", u.getNom() + " — " + u.getEmail(), "Réinitialiser");
        PasswordField p = f.password("Nouveau mot de passe", "Au moins " + Validators.MIN_PASSWORD + " caractères", true, true);
        f.show(() -> service.resetPassword(u, p.getText()), () -> Toast.success("Mot de passe réinitialisé."));
    }

    private void toggle(Utilisateur u, boolean actif) {
        Async.exec(() -> service.setActif(u, actif), () -> {
            Toast.success(actif ? "Compte réactivé." : "Compte désactivé.");
            refresh();
        });
    }

    private void delete(Utilisateur u) {
        if (!Dialogs.confirm("Supprimer l'utilisateur", "Supprimer le compte de « " + u.getNom()
                + " » ? Son historique dans le journal est conservé sans nom.", "Supprimer", true)) {
            return;
        }
        Async.exec(() -> service.delete(u), () -> {
            Toast.success("Compte supprimé.");
            refresh();
        });
    }
}

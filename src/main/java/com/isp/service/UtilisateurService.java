package com.isp.service;

import com.isp.dao.UtilisateurDao;
import com.isp.model.Role;
import com.isp.model.Technicien;
import com.isp.model.Utilisateur;
import com.isp.security.PasswordHasher;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.util.List;

/** Administration des comptes du personnel. */
public class UtilisateurService {

    private final UtilisateurDao dao = new UtilisateurDao();

    public List<Utilisateur> findStaff() {
        Session.require(Permission.USERS_MANAGE);
        return dao.findStaff();
    }

    public Utilisateur create(String nom, String email, Role role, String specialite, String password) {
        Session.require(Permission.USERS_MANAGE);
        Utilisateur u = role == Role.TECHNICIEN ? new Technicien() : new Utilisateur();
        apply(u, nom, email, role, specialite, 0);
        u.setMotDePasseHache(PasswordHasher.hash(Validators.password(password)));
        u.setActif(true);
        dao.insert(u);
        JournalService.log("Création du compte " + u.getEmail() + " (" + role + ")");
        return u;
    }

    public Utilisateur update(Utilisateur u, String nom, String email, Role role, String specialite) {
        Session.require(Permission.USERS_MANAGE);
        if (u.getId() == Session.userId() && role != Role.ADMIN) {
            throw new ValidationException("Vous ne pouvez pas retirer votre propre rôle d'administrateur.");
        }
        if (u.getRole() == Role.ADMIN && role != Role.ADMIN && u.isActif() && dao.countActiveAdmins() <= 1) {
            throw new ValidationException("Il doit rester au moins un administrateur actif.");
        }
        Utilisateur target = u;
        if ((role == Role.TECHNICIEN) != (u instanceof Technicien)) {
            target = role == Role.TECHNICIEN ? new Technicien() : new Utilisateur();
            target.setId(u.getId());
            target.setActif(u.isActif());
            target.setDateCreation(u.getDateCreation());
        }
        apply(target, nom, email, role, specialite, u.getId());
        dao.update(target);
        JournalService.log("Modification du compte " + target.getEmail());
        return target;
    }

    public void setActif(Utilisateur u, boolean actif) {
        Session.require(Permission.USERS_MANAGE);
        if (!actif && u.getId() == Session.userId()) {
            throw new ValidationException("Vous ne pouvez pas désactiver votre propre compte.");
        }
        if (!actif && u.getRole() == Role.ADMIN && dao.countActiveAdmins() <= 1) {
            throw new ValidationException("Il doit rester au moins un administrateur actif.");
        }
        dao.setActif(u.getId(), actif);
        u.setActif(actif);
        JournalService.log((actif ? "Activation" : "Désactivation") + " du compte " + u.getEmail());
    }

    public void resetPassword(Utilisateur u, String password) {
        Session.require(Permission.USERS_MANAGE);
        dao.updatePassword(u.getId(), PasswordHasher.hash(Validators.password(password)));
        JournalService.log("Réinitialisation du mot de passe de " + u.getEmail());
    }

    public void delete(Utilisateur u) {
        Session.require(Permission.USERS_MANAGE);
        if (u.getId() == Session.userId()) {
            throw new ValidationException("Vous ne pouvez pas supprimer votre propre compte.");
        }
        if (u.getRole() == Role.ADMIN && u.isActif() && dao.countActiveAdmins() <= 1) {
            throw new ValidationException("Il doit rester au moins un administrateur actif.");
        }
        dao.delete(u.getId());
        JournalService.log("Suppression du compte " + u.getEmail());
    }

    private void apply(Utilisateur u, String nom, String email, Role role, String specialite, int excludeId) {
        if (role == null || role == Role.CLIENT) {
            throw new ValidationException("Choisissez un rôle du personnel.");
        }
        String e = Validators.email(email);
        if (dao.emailExists(e, excludeId)) {
            throw new ValidationException("Cette adresse e-mail est déjà utilisée.");
        }
        u.setNom(Validators.maxLength(Validators.required(nom, "Nom complet"), 120, "Nom complet"));
        u.setEmail(e);
        u.setRole(role);
        if (u instanceof Technicien t) {
            t.setSpecialite(Validators.maxLength(Validators.required(specialite, "Spécialité"), 120, "Spécialité"));
        }
    }
}

package com.isp.service;

import com.isp.dao.ClientDao;
import com.isp.dao.UtilisateurDao;
import com.isp.model.Role;
import com.isp.model.Utilisateur;
import com.isp.security.PasswordHasher;
import com.isp.security.Session;

import java.util.Optional;

/** Authentification et gestion du mot de passe de l'utilisateur connecté. */
public class AuthService {

    public static final String DEFAULT_ADMIN_EMAIL = "admin@isp.ma";
    public static final String DEFAULT_ADMIN_PASSWORD = "Admin@123";

    private final UtilisateurDao utilisateurDao = new UtilisateurDao();
    private final ClientDao clientDao = new ClientDao();

    public Utilisateur login(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isEmpty()) {
            throw new ValidationException("Saisissez votre e-mail et votre mot de passe.");
        }
        Optional<Utilisateur> found = utilisateurDao.findByEmail(email);
        if (found.isEmpty() || !PasswordHasher.verify(password, found.get().getMotDePasseHache())) {
            throw new ValidationException("E-mail ou mot de passe incorrect.");
        }
        Utilisateur u = found.get();
        if (!u.isActif()) {
            throw new ValidationException("Ce compte est désactivé. Contactez l'administrateur.");
        }
        if (u.getRole() == Role.CLIENT) {
            u = clientDao.findById(u.getId()).orElseThrow(() -> new ValidationException("Fiche client introuvable."));
        }
        Session.open(u);
        JournalService.log("Connexion au système");
        return u;
    }

    public void logout() {
        if (Session.isLoggedIn()) {
            JournalService.log("Déconnexion");
        }
        Session.close();
    }

    public void changePassword(String current, String next, String confirm) {
        Utilisateur u = Session.user();
        if (u == null) {
            throw new ValidationException("Aucun utilisateur connecté.");
        }
        Utilisateur fresh = utilisateurDao.findById(u.getId()).orElseThrow();
        if (!PasswordHasher.verify(current, fresh.getMotDePasseHache())) {
            throw new ValidationException("Le mot de passe actuel est incorrect.");
        }
        Validators.password(next);
        if (!next.equals(confirm)) {
            throw new ValidationException("Les deux nouveaux mots de passe ne correspondent pas.");
        }
        String hash = PasswordHasher.hash(next);
        utilisateurDao.updatePassword(u.getId(), hash);
        u.setMotDePasseHache(hash);
        JournalService.log("Modification de son mot de passe");
    }

    /** Crée le compte administrateur initial si la base ne contient aucun utilisateur. */
    public boolean ensureDefaultAdmin() {
        if (utilisateurDao.countAll() > 0) {
            return false;
        }
        Utilisateur admin = new Utilisateur(0, "Administrateur", DEFAULT_ADMIN_EMAIL,
                PasswordHasher.hash(DEFAULT_ADMIN_PASSWORD), Role.ADMIN);
        utilisateurDao.insert(admin);
        return true;
    }
}

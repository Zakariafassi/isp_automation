package com.isp.dao;

import com.isp.db.Jdbc;
import com.isp.model.Role;
import com.isp.model.Technicien;
import com.isp.model.Utilisateur;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Accès aux comptes utilisateurs (personnel et identifiants des clients). */
public class UtilisateurDao {

    static Utilisateur map(ResultSet rs) throws SQLException {
        Role role = Jdbc.enumValue(rs, "role", Role.class);
        Utilisateur u;
        if (role == Role.TECHNICIEN) {
            Technicien t = new Technicien();
            t.setSpecialite(rs.getString("specialite"));
            u = t;
        } else {
            u = new Utilisateur();
        }
        u.setId(rs.getInt("id"));
        u.setNom(rs.getString("nom"));
        u.setEmail(rs.getString("email"));
        u.setMotDePasseHache(rs.getString("mot_de_passe"));
        u.setRole(role);
        u.setActif(rs.getBoolean("actif"));
        u.setDateCreation(Jdbc.dateTime(rs, "date_creation"));
        return u;
    }

    public Optional<Utilisateur> findByEmail(String email) {
        return Jdbc.one("SELECT * FROM utilisateurs WHERE LOWER(email) = LOWER(?)", UtilisateurDao::map, email.trim());
    }

    public Optional<Utilisateur> findById(int id) {
        return Jdbc.one("SELECT * FROM utilisateurs WHERE id = ?", UtilisateurDao::map, id);
    }

    /** Comptes du personnel (tous sauf les clients). */
    public List<Utilisateur> findStaff() {
        return Jdbc.list("SELECT * FROM utilisateurs WHERE role <> 'CLIENT' ORDER BY nom", UtilisateurDao::map);
    }

    public List<Technicien> findTechniciensActifs() {
        return Jdbc.list("SELECT * FROM utilisateurs WHERE role = 'TECHNICIEN' AND actif = TRUE ORDER BY nom",
                rs -> (Technicien) map(rs));
    }

    public int insert(Utilisateur u) {
        if (u.getDateCreation() == null) {
            u.setDateCreation(LocalDateTime.now());
        }
        int id = Jdbc.insert("INSERT INTO utilisateurs (nom, email, mot_de_passe, role, specialite, actif, date_creation) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                u.getNom(), u.getEmail(), u.getMotDePasseHache(), u.getRole(), specialite(u), u.isActif(), u.getDateCreation());
        u.setId(id);
        return id;
    }

    public void update(Utilisateur u) {
        Jdbc.update("UPDATE utilisateurs SET nom = ?, email = ?, role = ?, specialite = ?, actif = ? WHERE id = ?",
                u.getNom(), u.getEmail(), u.getRole(), specialite(u), u.isActif(), u.getId());
    }

    public void updatePassword(int id, String hash) {
        Jdbc.update("UPDATE utilisateurs SET mot_de_passe = ? WHERE id = ?", hash, id);
    }

    public void setActif(int id, boolean actif) {
        Jdbc.update("UPDATE utilisateurs SET actif = ? WHERE id = ?", actif, id);
    }

    public void delete(int id) {
        Jdbc.update("DELETE FROM utilisateurs WHERE id = ?", id);
    }

    public boolean emailExists(String email, int excludeId) {
        return Jdbc.count("SELECT COUNT(*) FROM utilisateurs WHERE LOWER(email) = LOWER(?) AND id <> ?",
                email.trim(), excludeId) > 0;
    }

    public long countActiveAdmins() {
        return Jdbc.count("SELECT COUNT(*) FROM utilisateurs WHERE role = 'ADMIN' AND actif = TRUE");
    }

    public long countAll() {
        return Jdbc.count("SELECT COUNT(*) FROM utilisateurs");
    }

    private static String specialite(Utilisateur u) {
        return u instanceof Technicien t ? t.getSpecialite() : null;
    }
}

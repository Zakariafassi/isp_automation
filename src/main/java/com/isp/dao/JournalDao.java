package com.isp.dao;

import com.isp.db.Jdbc;
import com.isp.model.JournalActivite;
import com.isp.model.Role;
import com.isp.model.Utilisateur;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/** Accès au journal d'activité. */
public class JournalDao {

    private static final String SELECT = "SELECT j.id, j.action, j.date_action, j.utilisateur_id, u.nom, u.email, u.role "
            + "FROM journal_activite j LEFT JOIN utilisateurs u ON u.id = j.utilisateur_id ";

    private static JournalActivite map(ResultSet rs) throws SQLException {
        JournalActivite j = new JournalActivite();
        j.setId(rs.getInt("id"));
        j.setAction(rs.getString("action"));
        j.setDate(Jdbc.dateTime(rs, "date_action"));
        Integer uid = Jdbc.nullableInt(rs, "utilisateur_id");
        if (uid != null) {
            Utilisateur u = new Utilisateur();
            u.setId(uid);
            u.setNom(rs.getString("nom"));
            u.setEmail(rs.getString("email"));
            u.setRole(Jdbc.enumValue(rs, "role", Role.class));
            j.setUtilisateur(u);
        }
        return j;
    }

    public void insert(Integer utilisateurId, String action, LocalDateTime date) {
        String text = action.length() > 500 ? action.substring(0, 497) + "..." : action;
        Jdbc.insert("INSERT INTO journal_activite (utilisateur_id, action, date_action) VALUES (?, ?, ?)",
                utilisateurId, text, date);
    }

    public List<JournalActivite> findRecent(int limit) {
        return Jdbc.list(SELECT + "ORDER BY j.date_action DESC, j.id DESC LIMIT ?", JournalDao::map, limit);
    }
}

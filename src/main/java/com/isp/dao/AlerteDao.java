package com.isp.dao;

import com.isp.db.Jdbc;
import com.isp.model.Alerte;
import com.isp.model.NiveauAlerte;
import com.isp.model.Role;
import com.isp.model.Technicien;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Accès aux alertes de supervision. */
public class AlerteDao {

    private static final String SELECT = "SELECT al.id, al.niveau, al.message, al.date_alerte, al.traitee, al.technicien_id, "
            + "e.id AS e_id, e.nom AS e_nom, e.type AS e_type, e.adresse_ip AS e_adresse_ip, "
            + "e.localisation AS e_localisation, e.etat AS e_etat, e.charge_pourcent AS e_charge_pourcent, "
            + "e.derniere_verification AS e_derniere_verification, "
            + "t.nom AS tech_nom, t.email AS tech_email, t.specialite AS tech_specialite "
            + "FROM alertes al JOIN equipements e ON e.id = al.equipement_id "
            + "LEFT JOIN utilisateurs t ON t.id = al.technicien_id ";

    private static Alerte map(ResultSet rs) throws SQLException {
        Alerte a = new Alerte();
        a.setId(rs.getInt("id"));
        a.setNiveau(Jdbc.enumValue(rs, "niveau", NiveauAlerte.class));
        a.setMessage(rs.getString("message"));
        a.setDate(Jdbc.dateTime(rs, "date_alerte"));
        a.setTraitee(rs.getBoolean("traitee"));
        a.setEquipement(EquipementDao.map(rs, "e_"));
        Integer techId = Jdbc.nullableInt(rs, "technicien_id");
        if (techId != null) {
            Technicien t = new Technicien();
            t.setId(techId);
            t.setNom(rs.getString("tech_nom"));
            t.setEmail(rs.getString("tech_email"));
            t.setSpecialite(rs.getString("tech_specialite"));
            t.setRole(Role.TECHNICIEN);
            a.setTechnicien(t);
        }
        return a;
    }

    public List<Alerte> findAll() {
        return Jdbc.list(SELECT + "ORDER BY al.traitee, al.date_alerte DESC", AlerteDao::map);
    }

    public List<Alerte> findNonTraitees(int limit) {
        return Jdbc.list(SELECT + "WHERE al.traitee = FALSE ORDER BY al.date_alerte DESC LIMIT ?", AlerteDao::map, limit);
    }

    public Optional<Alerte> findById(int id) {
        return Jdbc.one(SELECT + "WHERE al.id = ?", AlerteDao::map, id);
    }

    public int insert(Alerte a) {
        if (a.getDate() == null) {
            a.setDate(LocalDateTime.now());
        }
        int id = Jdbc.insert("INSERT INTO alertes (equipement_id, niveau, message, date_alerte, traitee, technicien_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                a.getEquipement().getId(), a.getNiveau(), a.getMessage(), a.getDate(), a.isTraitee(),
                a.getTechnicien() == null ? null : a.getTechnicien().getId());
        a.setId(id);
        return id;
    }

    public void update(Alerte a) {
        Jdbc.update("UPDATE alertes SET traitee = ?, technicien_id = ? WHERE id = ?",
                a.isTraitee(), a.getTechnicien() == null ? null : a.getTechnicien().getId(), a.getId());
    }

    public long countNonTraitees() {
        return Jdbc.count("SELECT COUNT(*) FROM alertes WHERE traitee = FALSE");
    }
}

package com.isp.dao;

import com.isp.db.Jdbc;
import com.isp.model.Equipement;
import com.isp.model.EtatEquipement;
import com.isp.model.TypeEquipement;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Accès aux équipements réseau. */
public class EquipementDao {

    static Equipement map(ResultSet rs, String prefix) throws SQLException {
        Equipement e = new Equipement();
        e.setId(rs.getInt(prefix + "id"));
        e.setNom(rs.getString(prefix + "nom"));
        e.setType(Jdbc.enumValue(rs, prefix + "type", TypeEquipement.class));
        e.setAdresseIP(rs.getString(prefix + "adresse_ip"));
        e.setLocalisation(rs.getString(prefix + "localisation"));
        e.setEtat(Jdbc.enumValue(rs, prefix + "etat", EtatEquipement.class));
        e.setChargePourcent(rs.getInt(prefix + "charge_pourcent"));
        e.setDerniereVerification(Jdbc.dateTime(rs, prefix + "derniere_verification"));
        return e;
    }

    public List<Equipement> findAll() {
        return Jdbc.list("SELECT * FROM equipements ORDER BY nom", rs -> map(rs, ""));
    }

    public Optional<Equipement> findById(int id) {
        return Jdbc.one("SELECT * FROM equipements WHERE id = ?", rs -> map(rs, ""), id);
    }

    public int insert(Equipement e) {
        int id = Jdbc.insert("INSERT INTO equipements (nom, type, adresse_ip, localisation, etat, charge_pourcent, derniere_verification) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                e.getNom(), e.getType(), e.getAdresseIP(), e.getLocalisation(), e.getEtat(), e.getChargePourcent(),
                e.getDerniereVerification());
        e.setId(id);
        return id;
    }

    public void update(Equipement e) {
        Jdbc.update("UPDATE equipements SET nom = ?, type = ?, adresse_ip = ?, localisation = ?, etat = ?, "
                        + "charge_pourcent = ?, derniere_verification = ? WHERE id = ?",
                e.getNom(), e.getType(), e.getAdresseIP(), e.getLocalisation(), e.getEtat(), e.getChargePourcent(),
                e.getDerniereVerification(), e.getId());
    }

    public void delete(int id) {
        Jdbc.update("DELETE FROM equipements WHERE id = ?", id);
    }

    public boolean nameExists(String nom, int excludeId) {
        return Jdbc.count("SELECT COUNT(*) FROM equipements WHERE LOWER(nom) = LOWER(?) AND id <> ?", nom.trim(), excludeId) > 0;
    }
}

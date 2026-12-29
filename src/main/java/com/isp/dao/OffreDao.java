package com.isp.dao;

import com.isp.db.Jdbc;
import com.isp.model.Offre;
import com.isp.model.TypeConnexion;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Accès au catalogue des offres. */
public class OffreDao {

    static Offre map(ResultSet rs, String prefix) throws SQLException {
        Offre o = new Offre();
        o.setId(rs.getInt(prefix.isEmpty() ? "id" : prefix + "id"));
        o.setNom(rs.getString(prefix + "nom"));
        o.setDebitMbps(rs.getInt(prefix + "debit_mbps"));
        o.setPrixMensuel(Jdbc.money(rs, prefix + "prix_mensuel"));
        o.setDureeMois(rs.getInt(prefix + "duree_mois"));
        o.setTypeConnexion(Jdbc.enumValue(rs, prefix + "type_connexion", TypeConnexion.class));
        o.setActive(rs.getBoolean(prefix + "active"));
        return o;
    }

    public List<Offre> findAll() {
        return Jdbc.list("SELECT * FROM offres ORDER BY active DESC, prix_mensuel", rs -> map(rs, ""));
    }

    public Optional<Offre> findById(int id) {
        return Jdbc.one("SELECT * FROM offres WHERE id = ?", rs -> map(rs, ""), id);
    }

    public int insert(Offre o) {
        int id = Jdbc.insert("INSERT INTO offres (nom, debit_mbps, prix_mensuel, duree_mois, type_connexion, active) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                o.getNom(), o.getDebitMbps(), o.getPrixMensuel(), o.getDureeMois(), o.getTypeConnexion(), o.isActive());
        o.setId(id);
        return id;
    }

    public void update(Offre o) {
        Jdbc.update("UPDATE offres SET nom = ?, debit_mbps = ?, prix_mensuel = ?, duree_mois = ?, type_connexion = ?, "
                        + "active = ? WHERE id = ?",
                o.getNom(), o.getDebitMbps(), o.getPrixMensuel(), o.getDureeMois(), o.getTypeConnexion(),
                o.isActive(), o.getId());
    }

    public void delete(int id) {
        Jdbc.update("DELETE FROM offres WHERE id = ?", id);
    }

    public boolean nameExists(String nom, int excludeId) {
        return Jdbc.count("SELECT COUNT(*) FROM offres WHERE LOWER(nom) = LOWER(?) AND id <> ?", nom.trim(), excludeId) > 0;
    }

    public long countAbonnements(int offreId) {
        return Jdbc.count("SELECT COUNT(*) FROM abonnements WHERE offre_id = ?", offreId);
    }

    /** Nombre d'abonnements actifs par identifiant d'offre. */
    public Map<Integer, Long> countActifsParOffre() {
        Map<Integer, Long> out = new HashMap<>();
        Jdbc.list("SELECT offre_id, COUNT(*) AS n FROM abonnements WHERE statut = 'ACTIF' GROUP BY offre_id",
                rs -> out.put(rs.getInt("offre_id"), rs.getLong("n")));
        return out;
    }
}

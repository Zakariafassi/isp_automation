package com.isp.dao;

import com.isp.db.Jdbc;
import com.isp.model.Abonnement;
import com.isp.model.Client;
import com.isp.model.Role;
import com.isp.model.StatutAbonnement;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Accès aux abonnements (avec client et offre associés). */
public class AbonnementDao {

    static final String SELECT = "SELECT a.id, a.client_id, a.offre_id, a.date_debut, a.date_fin, a.statut, "
            + "u.nom AS client_nom, u.email AS client_email, u.actif AS client_actif, cl.telephone AS client_tel, "
            + "o.id AS o_id, o.nom AS o_nom, o.debit_mbps AS o_debit_mbps, o.prix_mensuel AS o_prix_mensuel, "
            + "o.duree_mois AS o_duree_mois, o.type_connexion AS o_type_connexion, o.active AS o_active "
            + "FROM abonnements a "
            + "JOIN clients cl ON cl.id = a.client_id "
            + "JOIN utilisateurs u ON u.id = cl.id "
            + "JOIN offres o ON o.id = a.offre_id ";

    static Abonnement map(ResultSet rs) throws SQLException {
        Client c = new Client();
        c.setId(rs.getInt("client_id"));
        c.setNom(rs.getString("client_nom"));
        c.setEmail(rs.getString("client_email"));
        c.setActif(rs.getBoolean("client_actif"));
        c.setTelephone(rs.getString("client_tel"));
        c.setRole(Role.CLIENT);

        Abonnement a = new Abonnement();
        a.setId(rs.getInt("id"));
        a.setClient(c);
        a.setOffre(OffreDao.map(rs, "o_"));
        a.setDateDebut(Jdbc.date(rs, "date_debut"));
        a.setDateFin(Jdbc.date(rs, "date_fin"));
        a.setStatut(Jdbc.enumValue(rs, "statut", StatutAbonnement.class));
        return a;
    }

    public List<Abonnement> findAll() {
        return Jdbc.list(SELECT + "ORDER BY a.id DESC", AbonnementDao::map);
    }

    public List<Abonnement> findByClient(int clientId) {
        return Jdbc.list(SELECT + "WHERE a.client_id = ? ORDER BY a.id DESC", AbonnementDao::map, clientId);
    }

    public List<Abonnement> findActifs() {
        return Jdbc.list(SELECT + "WHERE a.statut = 'ACTIF' ORDER BY a.id", AbonnementDao::map);
    }

    public Optional<Abonnement> findById(int id) {
        return Jdbc.one(SELECT + "WHERE a.id = ?", AbonnementDao::map, id);
    }

    public int insert(Abonnement a) {
        int id = Jdbc.insert("INSERT INTO abonnements (client_id, offre_id, date_debut, date_fin, statut) VALUES (?, ?, ?, ?, ?)",
                a.getClient().getId(), a.getOffre().getId(), a.getDateDebut(), a.getDateFin(), a.getStatut());
        a.setId(id);
        return id;
    }

    public void update(Abonnement a) {
        Jdbc.update("UPDATE abonnements SET offre_id = ?, date_debut = ?, date_fin = ?, statut = ? WHERE id = ?",
                a.getOffre().getId(), a.getDateDebut(), a.getDateFin(), a.getStatut(), a.getId());
    }

    public void delete(int id) {
        Jdbc.update("DELETE FROM abonnements WHERE id = ?", id);
    }

    public long countByStatut(StatutAbonnement statut) {
        return Jdbc.count("SELECT COUNT(*) FROM abonnements WHERE statut = ?", statut);
    }
}

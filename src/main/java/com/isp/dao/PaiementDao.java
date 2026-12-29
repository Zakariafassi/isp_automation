package com.isp.dao;

import com.isp.db.Jdbc;
import com.isp.model.Abonnement;
import com.isp.model.Client;
import com.isp.model.Facture;
import com.isp.model.ModePaiement;
import com.isp.model.Paiement;
import com.isp.model.StatutFacture;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Accès aux paiements. */
public class PaiementDao {

    private static final String SELECT = "SELECT p.id, p.facture_id, p.montant, p.date_paiement, p.mode_paiement, "
            + "f.numero, f.periode, f.montant AS facture_montant, f.statut AS facture_statut, "
            + "a.id AS abonnement_id, a.client_id, u.nom AS client_nom "
            + "FROM paiements p "
            + "JOIN factures f ON f.id = p.facture_id "
            + "JOIN abonnements a ON a.id = f.abonnement_id "
            + "JOIN utilisateurs u ON u.id = a.client_id ";

    static Paiement mapSimple(ResultSet rs) throws SQLException {
        Paiement p = new Paiement();
        p.setId(rs.getInt("id"));
        p.setMontant(Jdbc.money(rs, "montant"));
        p.setDate(Jdbc.date(rs, "date_paiement"));
        p.setMode(Jdbc.enumValue(rs, "mode_paiement", ModePaiement.class));
        return p;
    }

    /** Paiement avec sa facture et le client concerné (pour les listes). */
    static Paiement mapDetail(ResultSet rs) throws SQLException {
        Paiement p = mapSimple(rs);
        Client c = new Client();
        c.setId(rs.getInt("client_id"));
        c.setNom(rs.getString("client_nom"));
        Abonnement a = new Abonnement();
        a.setId(rs.getInt("abonnement_id"));
        a.setClient(c);
        Facture f = new Facture();
        f.setId(rs.getInt("facture_id"));
        f.setNumero(rs.getString("numero"));
        f.setPeriode(rs.getString("periode"));
        f.setMontant(Jdbc.money(rs, "facture_montant"));
        f.setStatut(Jdbc.enumValue(rs, "facture_statut", StatutFacture.class));
        f.setAbonnement(a);
        p.setFacture(f);
        return p;
    }

    public List<Paiement> findAll() {
        return Jdbc.list(SELECT + "ORDER BY p.date_paiement DESC, p.id DESC", PaiementDao::mapDetail);
    }

    public List<Paiement> findByClient(int clientId) {
        return Jdbc.list(SELECT + "WHERE a.client_id = ? ORDER BY p.date_paiement DESC, p.id DESC",
                PaiementDao::mapDetail, clientId);
    }

    public List<Paiement> findSince(LocalDate from) {
        return Jdbc.list(SELECT + "WHERE p.date_paiement >= ? ORDER BY p.date_paiement", PaiementDao::mapDetail, from);
    }

    /** Paiements regroupés par facture (clause WHERE facultative sur la table p). */
    public Map<Integer, List<Paiement>> groupByFacture(String where, Object... params) {
        Map<Integer, List<Paiement>> out = new HashMap<>();
        String sql = "SELECT p.* FROM paiements p "
                + "JOIN factures f ON f.id = p.facture_id JOIN abonnements a ON a.id = f.abonnement_id "
                + (where == null ? "" : "WHERE " + where + " ") + "ORDER BY p.date_paiement, p.id";
        Jdbc.list(sql, rs -> {
            out.computeIfAbsent(rs.getInt("facture_id"), k -> new ArrayList<>()).add(mapSimple(rs));
            return null;
        }, params);
        return out;
    }

    public int insert(Paiement p, int factureId) {
        int id = Jdbc.insert("INSERT INTO paiements (facture_id, montant, date_paiement, mode_paiement) VALUES (?, ?, ?, ?)",
                factureId, p.getMontant(), p.getDate(), p.getMode());
        p.setId(id);
        return id;
    }

    public void delete(int id) {
        Jdbc.update("DELETE FROM paiements WHERE id = ?", id);
    }

    public double totalEncaisse() {
        return Jdbc.sum("SELECT SUM(montant) FROM paiements");
    }

    public double totalEncaisseEntre(LocalDate from, LocalDate to) {
        return Jdbc.sum("SELECT SUM(montant) FROM paiements WHERE date_paiement >= ? AND date_paiement <= ?", from, to);
    }
}

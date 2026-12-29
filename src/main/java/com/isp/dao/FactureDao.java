package com.isp.dao;

import com.isp.db.Database;
import com.isp.db.Jdbc;
import com.isp.model.Abonnement;
import com.isp.model.Facture;
import com.isp.model.Paiement;
import com.isp.model.StatutFacture;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Accès aux factures ; chaque facture est chargée avec ses paiements. */
public class FactureDao {

    private static final String SELECT = "SELECT f.id AS f_id, f.numero, f.periode, f.date_emission, f.date_echeance, "
            + "f.montant AS f_montant, f.statut AS f_statut, ab.* FROM factures f "
            + "JOIN (" + AbonnementDao.SELECT + ") ab ON ab.id = f.abonnement_id ";

    private final PaiementDao paiementDao = new PaiementDao();

    private static Facture map(ResultSet rs) throws SQLException {
        Abonnement a = AbonnementDao.map(rs);
        Facture f = new Facture();
        f.setId(rs.getInt("f_id"));
        f.setNumero(rs.getString("numero"));
        f.setPeriode(rs.getString("periode"));
        f.setDateEmission(Jdbc.date(rs, "date_emission"));
        f.setDateEcheance(Jdbc.date(rs, "date_echeance"));
        f.setMontant(Jdbc.money(rs, "f_montant"));
        f.setStatut(Jdbc.enumValue(rs, "f_statut", StatutFacture.class));
        f.setAbonnement(a);
        return f;
    }

    private List<Facture> attachPaiements(List<Facture> factures, Map<Integer, List<Paiement>> paiements) {
        for (Facture f : factures) {
            List<Paiement> ps = paiements.getOrDefault(f.getId(), List.of());
            for (Paiement p : ps) {
                p.setFacture(f);
            }
            f.getPaiements().addAll(ps);
        }
        return factures;
    }

    public List<Facture> findAll() {
        List<Facture> list = Jdbc.list(SELECT + "ORDER BY f.periode DESC, f.id DESC", FactureDao::map);
        return attachPaiements(list, paiementDao.groupByFacture(null));
    }

    public List<Facture> findByClient(int clientId) {
        List<Facture> list = Jdbc.list(SELECT + "WHERE ab.client_id = ? ORDER BY f.periode DESC, f.id DESC",
                FactureDao::map, clientId);
        return attachPaiements(list, paiementDao.groupByFacture("a.client_id = ?", clientId));
    }

    /** Factures non soldées (impayées ou partielles). */
    public List<Facture> findNonSoldees() {
        List<Facture> list = Jdbc.list(SELECT + "WHERE f.statut <> 'PAYEE' ORDER BY f.date_echeance, f.id", FactureDao::map);
        return attachPaiements(list, paiementDao.groupByFacture("f.statut <> 'PAYEE'"));
    }

    public Optional<Facture> findById(int id) {
        Optional<Facture> f = Jdbc.one(SELECT + "WHERE f.id = ?", FactureDao::map, id);
        f.ifPresent(x -> attachPaiements(List.of(x), paiementDao.groupByFacture("p.facture_id = ?", id)));
        return f;
    }

    public Set<String> findPeriodes(int abonnementId) {
        return new HashSet<>(Jdbc.list("SELECT periode FROM factures WHERE abonnement_id = ?",
                rs -> rs.getString(1), abonnementId));
    }

    /** Insère la facture puis lui attribue un numéro définitif basé sur son identifiant. */
    public int insert(Facture f) {
        return Database.tx(c -> {
            String tmp = "TMP-" + System.nanoTime();
            int id = Jdbc.insert("INSERT INTO factures (numero, abonnement_id, periode, date_emission, date_echeance, montant, statut) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                    tmp, f.getAbonnement().getId(), f.getPeriode(), f.getDateEmission(), f.getDateEcheance(),
                    f.getMontant(), f.getStatut());
            String numero = String.format("FAC-%s-%05d", f.getPeriode().replace("-", ""), id);
            Jdbc.update("UPDATE factures SET numero = ? WHERE id = ?", numero, id);
            f.setId(id);
            f.setNumero(numero);
            return id;
        });
    }

    public void updateStatut(int id, StatutFacture statut) {
        Jdbc.update("UPDATE factures SET statut = ? WHERE id = ?", statut, id);
    }

    public void delete(int id) {
        Jdbc.update("DELETE FROM factures WHERE id = ?", id);
    }

    public long countByStatut(StatutFacture statut) {
        return Jdbc.count("SELECT COUNT(*) FROM factures WHERE statut = ?", statut);
    }
}

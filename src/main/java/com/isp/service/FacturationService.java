package com.isp.service;

import com.isp.dao.AbonnementDao;
import com.isp.dao.FactureDao;
import com.isp.dao.PaiementDao;
import com.isp.db.Database;
import com.isp.model.Abonnement;
import com.isp.model.Facture;
import com.isp.model.ModePaiement;
import com.isp.model.Paiement;
import com.isp.model.StatutFacture;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Facturation mensuelle et encaissements. */
public class FacturationService {

    /** Résultat d'une génération de factures. */
    public record Generation(int creees, int dejaFacturees, double montantTotal) {
    }

    private final FactureDao factureDao = new FactureDao();
    private final PaiementDao paiementDao = new PaiementDao();
    private final AbonnementDao abonnementDao = new AbonnementDao();

    public List<Facture> findFactures() {
        Session.require(Permission.FACTURES_VIEW);
        if (Session.isClient()) {
            return factureDao.findByClient(Session.userId());
        }
        return factureDao.findAll();
    }

    public List<Facture> findFacturesClient(int clientId) {
        if (!(Session.isClient() && Session.userId() == clientId)) {
            Session.require(Permission.FACTURES_VIEW);
        }
        return factureDao.findByClient(clientId);
    }

    public List<Facture> findNonSoldees() {
        Session.require(Permission.PAIEMENTS_EDIT);
        return factureDao.findNonSoldees();
    }

    public List<Paiement> findPaiements() {
        Session.require(Permission.PAIEMENTS_VIEW);
        if (Session.isClient()) {
            return paiementDao.findByClient(Session.userId());
        }
        return paiementDao.findAll();
    }

    /**
     * Génère les factures de la période pour tous les abonnements actifs qui la couvrent.
     * La règle « pas de doublon » du modèle ({@link Abonnement#genererFacture}) est appliquée.
     */
    public Generation genererFactures(YearMonth periode) {
        Session.require(Permission.FACTURES_EDIT);
        String p = periode.toString();
        LocalDate debutPeriode = periode.atDay(1);
        LocalDate finPeriode = periode.atEndOfMonth();
        Generation g = Database.tx(c -> {
            int creees = 0;
            int deja = 0;
            double total = 0;
            for (Abonnement a : abonnementDao.findActifs()) {
                if (a.getDateDebut().isAfter(finPeriode) || a.getDateFin().isBefore(debutPeriode)) {
                    continue; // l'abonnement ne couvre pas la période
                }
                for (String existante : factureDao.findPeriodes(a.getId())) {
                    Facture f = new Facture();
                    f.setPeriode(existante);
                    a.getFactures().add(f);
                }
                Facture f = a.genererFacture(0, p);
                if (f == null) {
                    deja++;
                    continue;
                }
                factureDao.insert(f);
                creees++;
                total += f.getMontant();
            }
            return new Generation(creees, deja, total);
        });
        JournalService.log("Génération des factures " + p + " : " + g.creees() + " créée(s)");
        return g;
    }

    public Paiement enregistrerPaiement(int factureId, double montant, ModePaiement mode, LocalDate date) {
        Session.require(Permission.PAIEMENTS_EDIT);
        if (mode == null) {
            throw new ValidationException("Choisissez un mode de paiement.");
        }
        if (date == null || date.isAfter(LocalDate.now())) {
            throw new ValidationException("La date du paiement ne peut pas être dans le futur.");
        }
        Facture f = factureDao.findById(factureId).orElseThrow(() -> new ValidationException("Facture introuvable."));
        if (f.estPayee()) {
            throw new ValidationException("Cette facture est déjà soldée.");
        }
        Paiement p = new Paiement(0, Math.round(montant * 100) / 100.0, mode);
        p.setDate(date);
        try {
            f.ajouterPaiement(p); // valide le montant et met à jour le statut
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
        Database.tx(() -> {
            paiementDao.insert(p, f.getId());
            factureDao.updateStatut(f.getId(), f.getStatut());
        });
        JournalService.log(String.format("Paiement de %.2f DH enregistré sur la facture %s", p.getMontant(), f.getNumero()));
        return p;
    }

    /** Annule un paiement saisi par erreur et recalcule le statut de la facture. */
    public void annulerPaiement(Paiement p) {
        Session.require(Permission.PAIEMENTS_EDIT);
        int factureId = p.getFacture().getId();
        Database.tx(() -> {
            paiementDao.delete(p.getId());
            Facture f = factureDao.findById(factureId).orElseThrow();
            double paye = f.getMontantPaye();
            StatutFacture statut = f.getResteAPayer() < 0.01 ? StatutFacture.PAYEE
                    : paye > 0 ? StatutFacture.PARTIELLE : StatutFacture.IMPAYEE;
            factureDao.updateStatut(factureId, statut);
        });
        JournalService.log(String.format("Annulation du paiement de %.2f DH (facture %s)", p.getMontant(), p.getFacture().getNumero()));
    }

    public void supprimerFacture(Facture f) {
        Session.require(Permission.FACTURES_EDIT);
        if (!f.getPaiements().isEmpty()) {
            throw new ValidationException("Cette facture a des paiements : annulez-les avant de la supprimer.");
        }
        factureDao.delete(f.getId());
        JournalService.log("Suppression de la facture " + f.getNumero());
    }
}

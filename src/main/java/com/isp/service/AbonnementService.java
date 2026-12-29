package com.isp.service;

import com.isp.dao.AbonnementDao;
import com.isp.model.Abonnement;
import com.isp.model.Client;
import com.isp.model.Offre;
import com.isp.model.StatutAbonnement;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.time.LocalDate;
import java.util.List;

/** Cycle de vie des abonnements : souscription, suspension, renouvellement, résiliation. */
public class AbonnementService {

    private final AbonnementDao dao = new AbonnementDao();

    public List<Abonnement> findAll() {
        Session.require(Permission.ABONNEMENTS_VIEW);
        if (Session.isClient()) {
            return dao.findByClient(Session.userId());
        }
        return dao.findAll();
    }

    public Abonnement create(Client client, Offre offre, LocalDate debut) {
        Session.require(Permission.ABONNEMENTS_EDIT);
        check(client, offre, debut);
        if (!client.isActif()) {
            throw new ValidationException("Ce client est désactivé : réactivez-le avant de lui ajouter un abonnement.");
        }
        Abonnement a = new Abonnement(0, client, offre, debut);
        dao.insert(a);
        JournalService.log("Nouvel abonnement « " + offre.getNom() + " » pour " + client.getNom());
        return a;
    }

    /** Change l'offre et/ou la date de début ; la date de fin est recalculée. */
    public void update(Abonnement a, Offre offre, LocalDate debut) {
        Session.require(Permission.ABONNEMENTS_EDIT);
        check(a.getClient(), offre, debut);
        if (a.getStatut() == StatutAbonnement.RESILIE) {
            throw new ValidationException("Un abonnement résilié ne peut plus être modifié.");
        }
        a.setOffre(offre);
        a.setDateDebut(debut);
        a.setDateFin(debut.plusMonths(offre.getDureeMois()));
        dao.update(a);
        JournalService.log("Modification de l'abonnement n°" + a.getId() + " (" + a.getClient().getNom() + ")");
    }

    public void suspendre(Abonnement a) {
        transition(a, a::suspendre, "Suspension");
    }

    public void reactiver(Abonnement a) {
        transition(a, a::reactiver, "Réactivation");
    }

    public void renouveler(Abonnement a) {
        if (a.getStatut() == StatutAbonnement.RESILIE) {
            throw new ValidationException("Un abonnement résilié ne peut pas être renouvelé.");
        }
        transition(a, a::renouveler, "Renouvellement");
    }

    public void resilier(Abonnement a) {
        transition(a, a::resilier, "Résiliation");
    }

    public void delete(Abonnement a) {
        Session.require(Permission.ABONNEMENTS_DELETE);
        dao.delete(a.getId());
        JournalService.log("Suppression de l'abonnement n°" + a.getId() + " (" + a.getClient().getNom() + ")");
    }

    private void transition(Abonnement a, Runnable action, String libelle) {
        Session.require(Permission.ABONNEMENTS_EDIT);
        try {
            action.run();
        } catch (IllegalStateException e) {
            throw new ValidationException(e.getMessage());
        }
        dao.update(a);
        JournalService.log(libelle + " de l'abonnement n°" + a.getId() + " (" + a.getClient().getNom() + ")");
    }

    private void check(Client client, Offre offre, LocalDate debut) {
        if (client == null) {
            throw new ValidationException("Choisissez un client.");
        }
        if (offre == null) {
            throw new ValidationException("Choisissez une offre.");
        }
        if (!offre.isActive()) {
            throw new ValidationException("Cette offre est archivée.");
        }
        if (debut == null) {
            throw new ValidationException("Indiquez la date de début.");
        }
    }
}

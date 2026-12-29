package com.isp.service;

import com.isp.dao.OffreDao;
import com.isp.model.Offre;
import com.isp.model.TypeConnexion;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Gestion du catalogue des offres. */
public class OffreService {

    private final OffreDao dao = new OffreDao();

    public List<Offre> findAll() {
        Session.require(Permission.OFFRES_VIEW);
        List<Offre> all = dao.findAll();
        if (Session.isClient()) {
            return all.stream().filter(Offre::isActive).collect(Collectors.toList());
        }
        return all;
    }

    public List<Offre> findActives() {
        return dao.findAll().stream().filter(Offre::isActive).collect(Collectors.toList());
    }

    public Map<Integer, Long> abonnesActifsParOffre() {
        return dao.countActifsParOffre();
    }

    public Offre save(Offre o, String nom, int debit, double prix, int duree, TypeConnexion type) {
        Session.require(Permission.OFFRES_EDIT);
        String n = Validators.maxLength(Validators.required(nom, "Nom de l'offre"), 120, "Nom de l'offre");
        if (dao.nameExists(n, o.getId())) {
            throw new ValidationException("Une offre porte déjà ce nom.");
        }
        Validators.range(debit, 1, 100_000, "Débit (Mbps)");
        Validators.positive(prix, "Prix mensuel");
        Validators.range(duree, 1, 60, "Durée d'engagement (mois)");
        if (type == null) {
            throw new ValidationException("Choisissez un type de connexion.");
        }
        o.setNom(n);
        o.setDebitMbps(debit);
        o.setPrixMensuel(Math.round(prix * 100) / 100.0);
        o.setDureeMois(duree);
        o.setTypeConnexion(type);
        if (o.getId() == 0) {
            o.setActive(true);
            dao.insert(o);
            JournalService.log("Création de l'offre « " + n + " »");
        } else {
            dao.update(o);
            JournalService.log("Modification de l'offre « " + n + " »");
        }
        return o;
    }

    public void setActive(Offre o, boolean active) {
        Session.require(Permission.OFFRES_EDIT);
        o.setActive(active);
        dao.update(o);
        JournalService.log((active ? "Réactivation" : "Archivage") + " de l'offre « " + o.getNom() + " »");
    }

    /** Suppression définitive, seulement si aucun abonnement n'utilise l'offre. */
    public void delete(Offre o) {
        Session.require(Permission.OFFRES_EDIT);
        if (dao.countAbonnements(o.getId()) > 0) {
            throw new ValidationException("Cette offre est utilisée par des abonnements : archivez-la plutôt que de la supprimer.");
        }
        dao.delete(o.getId());
        JournalService.log("Suppression de l'offre « " + o.getNom() + " »");
    }
}

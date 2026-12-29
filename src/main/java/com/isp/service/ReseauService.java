package com.isp.service;

import com.isp.dao.AlerteDao;
import com.isp.dao.EquipementDao;
import com.isp.dao.UtilisateurDao;
import com.isp.model.Alerte;
import com.isp.model.Equipement;
import com.isp.model.EtatEquipement;
import com.isp.model.NiveauAlerte;
import com.isp.model.Technicien;
import com.isp.model.TypeEquipement;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.io.IOException;
import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.List;

/** Supervision du réseau : équipements, tests de connectivité et alertes. */
public class ReseauService {

    /** Résultat d'un test de connectivité. */
    public record TestResult(Equipement equipement, boolean joignable, long millis, Alerte alerte) {
    }

    private static final int PING_TIMEOUT_MS = 1500;

    private final EquipementDao equipementDao = new EquipementDao();
    private final AlerteDao alerteDao = new AlerteDao();
    private final UtilisateurDao utilisateurDao = new UtilisateurDao();

    public List<Equipement> findEquipements() {
        Session.require(Permission.RESEAU_VIEW);
        return equipementDao.findAll();
    }

    public List<Alerte> findAlertes() {
        Session.require(Permission.RESEAU_VIEW);
        return alerteDao.findAll();
    }

    public long countAlertesNonTraitees() {
        return Session.has(Permission.RESEAU_VIEW) ? alerteDao.countNonTraitees() : 0;
    }

    public List<Technicien> findTechniciens() {
        if (!Session.has(Permission.TICKETS_MANAGE)) {
            Session.require(Permission.RESEAU_EDIT);
        }
        return utilisateurDao.findTechniciensActifs();
    }

    public Equipement save(Equipement e, String nom, TypeEquipement type, String ip, String localisation) {
        Session.require(Permission.RESEAU_EDIT);
        String n = Validators.maxLength(Validators.required(nom, "Nom"), 120, "Nom");
        if (equipementDao.nameExists(n, e.getId())) {
            throw new ValidationException("Un équipement porte déjà ce nom.");
        }
        if (type == null) {
            throw new ValidationException("Choisissez un type d'équipement.");
        }
        e.setNom(n);
        e.setType(type);
        e.setAdresseIP(Validators.ip(ip));
        e.setLocalisation(Validators.maxLength(Validators.required(localisation, "Localisation"), 160, "Localisation"));
        if (e.getId() == 0) {
            if (e.getEtat() == null) {
                e.setEtat(EtatEquipement.EN_LIGNE);
            }
            equipementDao.insert(e);
            JournalService.log("Ajout de l'équipement « " + n + " »");
        } else {
            equipementDao.update(e);
            JournalService.log("Modification de l'équipement « " + n + " »");
        }
        return e;
    }

    public void delete(Equipement e) {
        Session.require(Permission.RESEAU_EDIT);
        equipementDao.delete(e.getId());
        JournalService.log("Suppression de l'équipement « " + e.getNom() + " »");
    }

    /** Change l'état ; une panne (passage hors ligne) génère une alerte critique. */
    public Alerte changerEtat(Equipement e, EtatEquipement etat) {
        Session.require(Permission.RESEAU_EDIT);
        Alerte a = e.changerEtat(etat, 0);
        persist(e, a);
        JournalService.log("État de « " + e.getNom() + " » passé à " + etat);
        return a;
    }

    /** Met à jour la charge ; au-delà de 90 % une alerte de surcharge est créée. */
    public Alerte mettreAJourCharge(Equipement e, int pourcent) {
        Session.require(Permission.RESEAU_EDIT);
        Alerte a;
        try {
            a = e.mettreAJourCharge(pourcent, 0);
        } catch (IllegalArgumentException ex) {
            throw new ValidationException(ex.getMessage());
        }
        persist(e, a);
        JournalService.log("Charge de « " + e.getNom() + " » mise à jour : " + pourcent + " %");
        return a;
    }

    /** Teste réellement la connectivité (ICMP / écho) et met à jour l'état. */
    public TestResult tester(Equipement e) {
        Session.require(Permission.RESEAU_EDIT);
        long start = System.nanoTime();
        boolean ok;
        try {
            ok = InetAddress.getByName(e.getAdresseIP()).isReachable(PING_TIMEOUT_MS);
        } catch (IOException ex) {
            ok = false;
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        e.setDerniereVerification(LocalDateTime.now());
        Alerte alerte = null;
        if (e.getEtat() != EtatEquipement.MAINTENANCE) {
            if (ok && e.getEtat() == EtatEquipement.HORS_LIGNE) {
                e.setEtat(EtatEquipement.EN_LIGNE);
                alerte = new Alerte(0, e, NiveauAlerte.INFO, e.getNom() + " est de nouveau joignable.");
                alerte.setTraitee(true);
            } else if (!ok) {
                alerte = e.changerEtat(EtatEquipement.HORS_LIGNE, 0);
            }
        }
        persist(e, alerte);
        return new TestResult(e, ok, ms, alerte);
    }

    public void assignerAlerte(Alerte a, Technicien t) {
        Session.require(Permission.RESEAU_EDIT);
        if (t == null) {
            throw new ValidationException("Choisissez un technicien.");
        }
        a.assigner(t);
        alerteDao.update(a);
        JournalService.log("Alerte n°" + a.getId() + " assignée à " + t.getNom());
    }

    public void marquerTraitee(Alerte a) {
        Session.require(Permission.RESEAU_EDIT);
        a.marquerTraitee();
        alerteDao.update(a);
        JournalService.log("Alerte n°" + a.getId() + " marquée comme traitée");
    }

    private void persist(Equipement e, Alerte a) {
        com.isp.db.Database.tx(() -> {
            equipementDao.update(e);
            if (a != null) {
                alerteDao.insert(a);
            }
        });
    }
}

package com.isp.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Équipement du réseau (routeur, switch, borne...). */
public class Equipement {

    private int id;
    private String nom;
    private TypeEquipement type;
    private String adresseIP;
    private String localisation;
    private EtatEquipement etat;
    private int chargePourcent;
    private LocalDateTime derniereVerification;
    private List<Alerte> alertes = new ArrayList<>();

    public Equipement() {
    }

    public LocalDateTime getDerniereVerification() {
        return derniereVerification;
    }

    public void setDerniereVerification(LocalDateTime derniereVerification) {
        this.derniereVerification = derniereVerification;
    }

    public Equipement(int id, String nom, TypeEquipement type, String adresseIP, String localisation) {
        this.id = id;
        this.nom = nom;
        this.type = type;
        this.adresseIP = adresseIP;
        this.localisation = localisation;
        this.etat = EtatEquipement.EN_LIGNE;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public TypeEquipement getType() {
        return type;
    }

    public void setType(TypeEquipement type) {
        this.type = type;
    }

    public String getAdresseIP() {
        return adresseIP;
    }

    public void setAdresseIP(String adresseIP) {
        this.adresseIP = adresseIP;
    }

    public String getLocalisation() {
        return localisation;
    }

    public void setLocalisation(String localisation) {
        this.localisation = localisation;
    }

    public EtatEquipement getEtat() {
        return etat;
    }

    public void setEtat(EtatEquipement etat) {
        this.etat = etat;
    }

    public int getChargePourcent() {
        return chargePourcent;
    }

    public void setChargePourcent(int chargePourcent) {
        this.chargePourcent = chargePourcent;
    }

    public List<Alerte> getAlertes() {
        return alertes;
    }

    public void setAlertes(List<Alerte> alertes) {
        this.alertes = alertes;
    }

    /** Change l'état et retourne une alerte si l'équipement vient de tomber, sinon null. */
    public Alerte changerEtat(EtatEquipement nouvelEtat, int idAlerte) {
        EtatEquipement ancien = this.etat;
        this.etat = nouvelEtat;
        if (ancien != EtatEquipement.HORS_LIGNE && nouvelEtat == EtatEquipement.HORS_LIGNE) {
            Alerte a = new Alerte(idAlerte, this, NiveauAlerte.CRITIQUE, nom + " est hors ligne.");
            alertes.add(a);
            return a;
        }
        return null;
    }

    /** Met à jour la charge et retourne une alerte si le seuil (90 %) est dépassé, sinon null. */
    public Alerte mettreAJourCharge(int pourcent, int idAlerte) {
        if (pourcent < 0 || pourcent > 100) {
            throw new IllegalArgumentException("La charge doit être comprise entre 0 et 100 %.");
        }
        this.chargePourcent = pourcent;
        if (pourcent >= 90) {
            if (this.etat == EtatEquipement.SURCHARGE) {
                return null; // déjà signalé : pas d'alerte en double
            }
            this.etat = EtatEquipement.SURCHARGE;
            Alerte a = new Alerte(idAlerte, this, NiveauAlerte.AVERTISSEMENT, nom + " : charge à " + pourcent + " %.");
            alertes.add(a);
            return a;
        }
        if (this.etat == EtatEquipement.SURCHARGE) {
            this.etat = EtatEquipement.EN_LIGNE; // la charge est redevenue normale
        }
        return null;
    }

    public boolean estEnLigne() {
        return etat == EtatEquipement.EN_LIGNE;
    }

    @Override
    public String toString() {
        return "Equipement{" + "id=" + id + ", " + "nom=" + nom + ", " + "type=" + type + ", " + "adresseIP=" + adresseIP + ", " + "localisation=" + localisation + "}";
    }
}

package com.isp.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Abonnement d'un client à une offre. */
public class  Abonnement {

    private int id;
    private Client client;
    private Offre offre;
    private LocalDate dateDebut;
    private LocalDate dateFin;
    private StatutAbonnement statut;
    private List<Facture> factures = new ArrayList<>();

    public Abonnement() {
    }

    public Abonnement(int id, Client client, Offre offre, LocalDate dateDebut) {
        this.id = id;
        this.client = client;
        this.offre = offre;
        this.dateDebut = dateDebut;
        this.dateFin = dateDebut.plusMonths(offre.getDureeMois());
        this.statut = StatutAbonnement.ACTIF;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Client getClient() {
        return client;
    }

    public void setClient(Client client) {
        this.client = client;
    }

    public Offre getOffre() {
        return offre;
    }

    public void setOffre(Offre offre) {
        this.offre = offre;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public void setDateDebut(LocalDate dateDebut) {
        this.dateDebut = dateDebut;
    }

    public LocalDate getDateFin() {
        return dateFin;
    }

    public void setDateFin(LocalDate dateFin) {
        this.dateFin = dateFin;
    }

    public StatutAbonnement getStatut() {
        return statut;
    }

    public void setStatut(StatutAbonnement statut) {
        this.statut = statut;
    }

    public List<Facture> getFactures() {
        return factures;
    }

    public void setFactures(List<Facture> factures) {
        this.factures = factures;
    }

    public void suspendre() {
        if (statut == StatutAbonnement.RESILIE) {
            throw new IllegalStateException("Un abonnement résilié ne peut pas être suspendu.");
        }
        statut = StatutAbonnement.SUSPENDU;
    }

    public void reactiver() {
        if (statut == StatutAbonnement.RESILIE) {
            throw new IllegalStateException("Un abonnement résilié ne peut pas être réactivé.");
        }
        statut = StatutAbonnement.ACTIF;
    }

    public void resilier() {
        statut = StatutAbonnement.RESILIE;
        dateFin = LocalDate.now();
    }

    /** Renouvelle l'abonnement pour la durée de l'offre. */
    public void renouveler() {
        dateFin = dateFin.plusMonths(offre.getDureeMois());
        statut = StatutAbonnement.ACTIF;
    }

    public boolean estActif() {
        return statut == StatutAbonnement.ACTIF;
    }

    /** Crée une facture pour la période donnée (ex : "2026-11"), sans doublon. */
    public Facture genererFacture(int idFacture, String periode) {
        for (Facture f : factures) {
            if (f.getPeriode().equals(periode)) {
                return null; // déjà facturé : pas de doublon
            }
        }
        Facture f = new Facture(idFacture, this, periode, offre.getPrixMensuel());
        factures.add(f);
        return f;
    }

    @Override
    public String toString() {
        return "Abonnement{" + "id=" + id + ", " + "statut=" + statut + "}";
    }
}

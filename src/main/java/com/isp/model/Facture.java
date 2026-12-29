package com.isp.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Facture mensuelle d'un abonnement. */
public class Facture {

    /** Délai de paiement accordé après l'émission. */
    public static final int DELAI_PAIEMENT_JOURS = 15;

    private int id;
    private String numero;
    private Abonnement abonnement;
    private String periode;
    private LocalDate dateEmission;
    private LocalDate dateEcheance;
    private double montant;
    private StatutFacture statut;
    private List<Paiement> paiements = new ArrayList<>();

    public Facture() {
    }

    public Facture(int id, Abonnement abonnement, String periode, double montant) {
        this.id = id;
        this.numero = "FAC-" + periode + "-" + id;
        this.abonnement = abonnement;
        this.periode = periode;
        this.dateEmission = LocalDate.now();
        this.dateEcheance = dateEmission.plusDays(DELAI_PAIEMENT_JOURS);
        this.montant = montant;
        this.statut = StatutFacture.IMPAYEE;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public Abonnement getAbonnement() {
        return abonnement;
    }

    public void setAbonnement(Abonnement abonnement) {
        this.abonnement = abonnement;
    }

    public String getPeriode() {
        return periode;
    }

    public void setPeriode(String periode) {
        this.periode = periode;
    }

    public LocalDate getDateEmission() {
        return dateEmission;
    }

    public void setDateEmission(LocalDate dateEmission) {
        this.dateEmission = dateEmission;
    }

    public double getMontant() {
        return montant;
    }

    public void setMontant(double montant) {
        this.montant = montant;
    }

    public StatutFacture getStatut() {
        return statut;
    }

    public void setStatut(StatutFacture statut) {
        this.statut = statut;
    }

    public List<Paiement> getPaiements() {
        return paiements;
    }

    public void setPaiements(List<Paiement> paiements) {
        this.paiements = paiements;
    }

    public double getMontantPaye() {
        double total = 0;
        for (Paiement p : paiements) {
            total += p.getMontant();
        }
        return total;
    }

    public double getResteAPayer() {
        return montant - getMontantPaye();
    }

    /** Ajoute un paiement et met à jour le statut de la facture. */
    public void ajouterPaiement(Paiement p) {
        if (p.getMontant() <= 0) {
            throw new IllegalArgumentException("Le montant doit être positif.");
        }
        if (p.getMontant() > getResteAPayer() + 0.001) {
            throw new IllegalArgumentException("Le paiement dépasse le reste à payer.");
        }
        paiements.add(p);
        p.setFacture(this);
        statut = getResteAPayer() < 0.01 ? StatutFacture.PAYEE : StatutFacture.PARTIELLE;
    }

    public boolean estPayee() {
        return statut == StatutFacture.PAYEE;
    }

    public LocalDate getDateEcheance() {
        return dateEcheance;
    }

    public void setDateEcheance(LocalDate dateEcheance) {
        this.dateEcheance = dateEcheance;
    }

    /** Facture non soldée dont l'échéance est dépassée. */
    public boolean estEnRetard() {
        return !estPayee() && dateEcheance != null && dateEcheance.isBefore(LocalDate.now());
    }

    @Override
    public String toString() {
        return "Facture{" + "id=" + id + ", " + "numero=" + numero + ", " + "periode=" + periode + ", " + "montant=" + montant + ", " + "statut=" + statut + "}";
    }
}

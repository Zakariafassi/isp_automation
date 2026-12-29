package com.isp.model;

import java.time.LocalDate;

/** Paiement enregistré sur une facture. */
public class Paiement {

    private int id;
    private Facture facture;
    private double montant;
    private LocalDate date;
    private ModePaiement mode;

    public Paiement() {
    }

    public Paiement(int id, double montant, ModePaiement mode) {
        this.id = id;
        this.montant = montant;
        this.mode = mode;
        this.date = LocalDate.now();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Facture getFacture() {
        return facture;
    }

    public void setFacture(Facture facture) {
        this.facture = facture;
    }

    public double getMontant() {
        return montant;
    }

    public void setMontant(double montant) {
        this.montant = montant;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public ModePaiement getMode() {
        return mode;
    }

    public void setMode(ModePaiement mode) {
        this.mode = mode;
    }

    @Override
    public String toString() {
        return "Paiement{" + "id=" + id + ", " + "montant=" + montant + ", " + "mode=" + mode + "}";
    }
}

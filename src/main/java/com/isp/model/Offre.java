package com.isp.model;

/** Offre commerciale (débit, prix, durée). */
public class Offre {

    private int id;
    private String nom;
    private int debitMbps;
    private double prixMensuel;
    private int dureeMois;
    private TypeConnexion typeConnexion;
    /** Une offre archivée n'est plus proposée aux nouveaux abonnements. */
    private boolean active = true;

    public Offre() {
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Offre(int id, String nom, int debitMbps, double prixMensuel, int dureeMois, TypeConnexion typeConnexion) {
        this.id = id;
        this.nom = nom;
        this.debitMbps = debitMbps;
        this.prixMensuel = prixMensuel;
        this.dureeMois = dureeMois;
        this.typeConnexion = typeConnexion;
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

    public int getDebitMbps() {
        return debitMbps;
    }

    public void setDebitMbps(int debitMbps) {
        this.debitMbps = debitMbps;
    }

    public double getPrixMensuel() {
        return prixMensuel;
    }

    public void setPrixMensuel(double prixMensuel) {
        this.prixMensuel = prixMensuel;
    }

    public int getDureeMois() {
        return dureeMois;
    }

    public void setDureeMois(int dureeMois) {
        this.dureeMois = dureeMois;
    }

    public TypeConnexion getTypeConnexion() {
        return typeConnexion;
    }

    public void setTypeConnexion(TypeConnexion typeConnexion) {
        this.typeConnexion = typeConnexion;
    }

    @Override
    public String toString() {
        return "Offre{" + "id=" + id + ", " + "nom=" + nom + ", " + "debitMbps=" + debitMbps + ", " + "prixMensuel=" + prixMensuel + ", " + "dureeMois=" + dureeMois + "}";
    }
}

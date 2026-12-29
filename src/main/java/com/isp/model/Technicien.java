package com.isp.model;

import java.util.ArrayList;
import java.util.List;

/** Technicien réseau chargé des alertes et des tickets. */
public class Technicien extends Utilisateur {

    private String specialite;
    private List<Ticket> ticketsAssignes = new ArrayList<>();
    private List<Alerte> alertesAssignees = new ArrayList<>();

    public Technicien() {
    }

    public Technicien(int id, String nom, String email, String motDePasseHache, String specialite) {
        super(id, nom, email, motDePasseHache, Role.TECHNICIEN);
        this.specialite = specialite;
    }

    public String getSpecialite() {
        return specialite;
    }

    public void setSpecialite(String specialite) {
        this.specialite = specialite;
    }

    public List<Ticket> getTicketsAssignes() {
        return ticketsAssignes;
    }

    public void setTicketsAssignes(List<Ticket> ticketsAssignes) {
        this.ticketsAssignes = ticketsAssignes;
    }

    public List<Alerte> getAlertesAssignees() {
        return alertesAssignees;
    }

    public void setAlertesAssignees(List<Alerte> alertesAssignees) {
        this.alertesAssignees = alertesAssignees;
    }

    @Override
    public String toString() {
        return "Technicien{" + "specialite=" + specialite + "}";
    }
}

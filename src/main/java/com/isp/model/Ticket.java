package com.isp.model;

import java.time.LocalDateTime;

/** Ticket de support ouvert par un client. */
public class Ticket {

    private int id;
    private Client client;
    private Technicien technicien;
    private String sujet;
    private String description;
    private PrioriteTicket priorite;
    private StatutTicket statut;
    private LocalDateTime dateOuverture;
    private LocalDateTime dateCloture;

    public Ticket() {
    }

    public Ticket(int id, Client client, String sujet, String description, PrioriteTicket priorite) {
        this.id = id;
        this.client = client;
        this.sujet = sujet;
        this.description = description;
        this.priorite = priorite;
        this.statut = StatutTicket.OUVERT;
        this.dateOuverture = LocalDateTime.now();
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

    public Technicien getTechnicien() {
        return technicien;
    }

    public void setTechnicien(Technicien technicien) {
        this.technicien = technicien;
    }

    public String getSujet() {
        return sujet;
    }

    public void setSujet(String sujet) {
        this.sujet = sujet;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public PrioriteTicket getPriorite() {
        return priorite;
    }

    public void setPriorite(PrioriteTicket priorite) {
        this.priorite = priorite;
    }

    public StatutTicket getStatut() {
        return statut;
    }

    public void setStatut(StatutTicket statut) {
        this.statut = statut;
    }

    public LocalDateTime getDateOuverture() {
        return dateOuverture;
    }

    public void setDateOuverture(LocalDateTime dateOuverture) {
        this.dateOuverture = dateOuverture;
    }

    public LocalDateTime getDateCloture() {
        return dateCloture;
    }

    public void setDateCloture(LocalDateTime dateCloture) {
        this.dateCloture = dateCloture;
    }

    public void assigner(Technicien t) {
        this.technicien = t;
        t.getTicketsAssignes().add(this);
        this.statut = StatutTicket.ASSIGNE;
    }

    public void demarrer() {
        if (technicien == null) {
            throw new IllegalStateException("Le ticket doit d'abord être assigné.");
        }
        this.statut = StatutTicket.EN_COURS;
    }

    public void cloturer() {
        this.statut = StatutTicket.CLOTURE;
        this.dateCloture = LocalDateTime.now();
    }

    @Override
    public String toString() {
        return "Ticket{" + "id=" + id + ", " + "sujet=" + sujet + ", " + "description=" + description + ", " + "priorite=" + priorite + ", " + "statut=" + statut + "}";
    }
}

package com.isp.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Client du FAI. */
public class Client extends Utilisateur {

    private String adresse;
    private String telephone;
    private LocalDate dateInscription;
    private List<Abonnement> abonnements = new ArrayList<>();
    private List<Ticket> tickets = new ArrayList<>();

    public Client() {
    }

    public Client(int id, String nom, String email, String motDePasseHache, String adresse, String telephone) {
        super(id, nom, email, motDePasseHache, Role.CLIENT);
        this.adresse = adresse;
        this.telephone = telephone;
        this.dateInscription = LocalDate.now();
    }

    public String getAdresse() {
        return adresse;
    }

    public void setAdresse(String adresse) {
        this.adresse = adresse;
    }

    public String getTelephone() {
        return telephone;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    public LocalDate getDateInscription() {
        return dateInscription;
    }

    public void setDateInscription(LocalDate dateInscription) {
        this.dateInscription = dateInscription;
    }

    public List<Abonnement> getAbonnements() {
        return abonnements;
    }

    public void setAbonnements(List<Abonnement> abonnements) {
        this.abonnements = abonnements;
    }

    public List<Ticket> getTickets() {
        return tickets;
    }

    public void setTickets(List<Ticket> tickets) {
        this.tickets = tickets;
    }

    public void ajouterAbonnement(Abonnement a) {
        abonnements.add(a);
        a.setClient(this);
    }

    public void ajouterTicket(Ticket t) {
        tickets.add(t);
        t.setClient(this);
    }

    /** Désactive le client (il n'est pas supprimé de la base). */
    public void desactiver() {
        setActif(false);
    }

    /** Nombre d'abonnements actuellement actifs. */
    public long nombreAbonnementsActifs() {
        return abonnements.stream().filter(Abonnement::estActif).count();
    }

    @Override
    public String toString() {
        return getNom() != null ? getNom() : "Client{" + "adresse=" + adresse + ", " + "telephone=" + telephone + ", " + "actif=" + isActif() + "}";
    }
}

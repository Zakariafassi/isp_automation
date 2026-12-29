package com.isp;

import com.isp.model.*;

import java.time.LocalDate;

/** Petite démonstration pour vérifier que les classes fonctionnent ensemble. */
public class Main {
    public static void main(String[] args) {
        Offre fibre = new Offre(1, "Fibre 100", 100, 299.0, 12, TypeConnexion.FIBRE);

        Client client = new Client(1, "Amine Benali", "amine@mail.com", "hash", "Casablanca", "0600000000");
        Abonnement abo = new Abonnement(1, client, fibre, LocalDate.now());
        client.ajouterAbonnement(abo);

        Facture f = abo.genererFacture(1, "2026-11");
        System.out.println(f.getNumero() + " -> " + f.getStatut());
        System.out.println("Doublon évité : " + (abo.genererFacture(2, "2026-11") == null));

        f.ajouterPaiement(new Paiement(1, 100, ModePaiement.CARTE));
        System.out.println("Après 100 DH : " + f.getStatut() + ", reste " + f.getResteAPayer());
        f.ajouterPaiement(new Paiement(2, 199, ModePaiement.ESPECES));
        System.out.println("Après 199 DH : " + f.getStatut());

        Technicien tech = new Technicien(2, "Sara Idrissi", "sara@isp.ma", "hash", "Réseau");
        Equipement routeur = new Equipement(1, "Routeur-Centre", TypeEquipement.ROUTEUR, "10.0.0.1", "Casablanca");
        Alerte a = routeur.changerEtat(EtatEquipement.HORS_LIGNE, 1);
        a.assigner(tech);
        System.out.println(a.getMessage() + " (niveau " + a.getNiveau() + ") -> " + tech.getNom());

        Ticket t = new Ticket(1, client, "Pas de connexion", "Internet coupé", PrioriteTicket.HAUTE);
        client.ajouterTicket(t);
        t.assigner(tech);
        t.demarrer();
        t.cloturer();
        System.out.println("Ticket : " + t.getStatut());
        System.out.println(client);
    }
}

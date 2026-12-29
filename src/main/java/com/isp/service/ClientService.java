package com.isp.service;

import com.isp.dao.AbonnementDao;
import com.isp.dao.ClientDao;
import com.isp.dao.TicketDao;
import com.isp.dao.UtilisateurDao;
import com.isp.model.Abonnement;
import com.isp.model.Client;
import com.isp.security.PasswordHasher;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Gestion des clients (abonnés). */
public class ClientService {

    private final ClientDao clientDao = new ClientDao();
    private final AbonnementDao abonnementDao = new AbonnementDao();
    private final TicketDao ticketDao = new TicketDao();
    private final UtilisateurDao utilisateurDao = new UtilisateurDao();

    /** Tous les clients, avec leurs abonnements rattachés. */
    public List<Client> findAll() {
        Session.require(Permission.CLIENTS_VIEW);
        List<Client> clients = clientDao.findAll();
        Map<Integer, Client> byId = clients.stream().collect(Collectors.toMap(Client::getId, Function.identity()));
        for (Abonnement a : abonnementDao.findAll()) {
            Client c = byId.get(a.getClient().getId());
            if (c != null) {
                c.ajouterAbonnement(a);
            }
        }
        return clients;
    }

    /** Clients actifs, pour les listes de sélection (nouvel abonnement, ticket...). */
    public List<Client> findActifs() {
        if (!Session.has(Permission.CLIENTS_VIEW)) {
            Session.require(Permission.TICKETS_CREATE);
        }
        return clientDao.findAll().stream().filter(Client::isActif).collect(Collectors.toList());
    }

    /** Fiche complète : abonnements et tickets. */
    public Client findDetails(int id) {
        if (!(Session.isClient() && Session.userId() == id)) {
            Session.require(Permission.CLIENTS_VIEW);
        }
        Client c = clientDao.findById(id).orElseThrow(() -> new ValidationException("Client introuvable."));
        abonnementDao.findByClient(id).forEach(c::ajouterAbonnement);
        ticketDao.findByClient(id).forEach(c::ajouterTicket);
        return c;
    }

    public Client create(String nom, String email, String telephone, String adresse, String password) {
        Session.require(Permission.CLIENTS_EDIT);
        Client c = new Client();
        apply(c, nom, email, telephone, adresse, 0);
        c.setMotDePasseHache(PasswordHasher.hash(Validators.password(password)));
        c.setActif(true);
        c.setDateInscription(LocalDate.now());
        clientDao.insert(c);
        JournalService.log("Création du client « " + c.getNom() + " »");
        return c;
    }

    public void update(Client c, String nom, String email, String telephone, String adresse) {
        Session.require(Permission.CLIENTS_EDIT);
        apply(c, nom, email, telephone, adresse, c.getId());
        clientDao.update(c);
        JournalService.log("Modification du client « " + c.getNom() + " »");
    }

    public void setActif(Client c, boolean actif) {
        Session.require(Permission.CLIENTS_EDIT);
        if (actif) {
            c.setActif(true);
        } else {
            c.desactiver();
        }
        clientDao.update(c);
        JournalService.log((actif ? "Activation" : "Désactivation") + " du client « " + c.getNom() + " »");
    }

    public void resetPassword(Client c, String password) {
        Session.require(Permission.CLIENTS_EDIT);
        utilisateurDao.updatePassword(c.getId(), PasswordHasher.hash(Validators.password(password)));
        JournalService.log("Réinitialisation du mot de passe du client « " + c.getNom() + " »");
    }

    public void delete(Client c) {
        Session.require(Permission.CLIENTS_DELETE);
        clientDao.delete(c.getId());
        JournalService.log("Suppression du client « " + c.getNom() + " » et de ses données");
    }

    private void apply(Client c, String nom, String email, String telephone, String adresse, int excludeId) {
        String n = Validators.maxLength(Validators.required(nom, "Nom complet"), 120, "Nom complet");
        String e = Validators.email(email);
        if (utilisateurDao.emailExists(e, excludeId)) {
            throw new ValidationException("Cette adresse e-mail est déjà utilisée par un autre compte.");
        }
        c.setNom(n);
        c.setEmail(e);
        c.setTelephone(Validators.phone(telephone, true));
        c.setAdresse(Validators.maxLength(Validators.required(adresse, "Adresse"), 255, "Adresse"));
    }
}

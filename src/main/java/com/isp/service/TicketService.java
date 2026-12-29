package com.isp.service;

import com.isp.dao.ClientDao;
import com.isp.dao.TicketDao;
import com.isp.model.Client;
import com.isp.model.PrioriteTicket;
import com.isp.model.StatutTicket;
import com.isp.model.Technicien;
import com.isp.model.Ticket;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.util.List;

/** Support client : création, assignation et résolution des tickets. */
public class TicketService {

    private final TicketDao dao = new TicketDao();
    private final ClientDao clientDao = new ClientDao();

    public List<Ticket> findAll() {
        Session.require(Permission.TICKETS_VIEW);
        if (Session.isClient()) {
            return dao.findByClient(Session.userId());
        }
        return dao.findAll();
    }

    public Ticket create(Client client, String sujet, String description, PrioriteTicket priorite) {
        Session.require(Permission.TICKETS_CREATE);
        if (Session.isClient()) {
            client = clientDao.findById(Session.userId()).orElseThrow();
        }
        if (client == null) {
            throw new ValidationException("Choisissez le client concerné.");
        }
        Ticket t = new Ticket(0, client,
                Validators.maxLength(Validators.required(sujet, "Sujet"), 200, "Sujet"),
                Validators.maxLength(description == null ? "" : description.trim(), 2000, "Description"),
                priorite == null ? PrioriteTicket.NORMALE : priorite);
        dao.insert(t);
        JournalService.log("Ouverture du ticket n°" + t.getId() + " « " + t.getSujet() + " » (" + client.getNom() + ")");
        return t;
    }

    public void update(Ticket t, String sujet, String description, PrioriteTicket priorite) {
        if (Session.isClient() || !(Session.has(Permission.TICKETS_CREATE) || Session.has(Permission.TICKETS_MANAGE))) {
            throw new com.isp.security.AccessDeniedException("Action non autorisée pour votre rôle.");
        }
        ensureOpen(t);
        t.setSujet(Validators.maxLength(Validators.required(sujet, "Sujet"), 200, "Sujet"));
        t.setDescription(Validators.maxLength(description == null ? "" : description.trim(), 2000, "Description"));
        t.setPriorite(priorite == null ? PrioriteTicket.NORMALE : priorite);
        dao.update(t);
        JournalService.log("Modification du ticket n°" + t.getId());
    }

    public void assigner(Ticket t, Technicien tech) {
        Session.require(Permission.TICKETS_MANAGE);
        ensureOpen(t);
        if (tech == null) {
            throw new ValidationException("Choisissez un technicien.");
        }
        t.assigner(tech);
        dao.update(t);
        JournalService.log("Ticket n°" + t.getId() + " assigné à " + tech.getNom());
    }

    public void demarrer(Ticket t) {
        Session.require(Permission.TICKETS_MANAGE);
        ensureOpen(t);
        try {
            t.demarrer();
        } catch (IllegalStateException e) {
            throw new ValidationException(e.getMessage());
        }
        dao.update(t);
        JournalService.log("Prise en charge du ticket n°" + t.getId());
    }

    public void cloturer(Ticket t) {
        Session.require(Permission.TICKETS_MANAGE);
        ensureOpen(t);
        t.cloturer();
        dao.update(t);
        JournalService.log("Clôture du ticket n°" + t.getId());
    }

    public void delete(Ticket t) {
        Session.require(Permission.TICKETS_DELETE);
        dao.delete(t.getId());
        JournalService.log("Suppression du ticket n°" + t.getId());
    }

    private void ensureOpen(Ticket t) {
        if (t.getStatut() == StatutTicket.CLOTURE) {
            throw new ValidationException("Ce ticket est clôturé.");
        }
    }
}

package com.isp.dao;

import com.isp.db.Jdbc;
import com.isp.model.Client;
import com.isp.model.PrioriteTicket;
import com.isp.model.Role;
import com.isp.model.StatutTicket;
import com.isp.model.Technicien;
import com.isp.model.Ticket;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Accès aux tickets de support. */
public class TicketDao {

    private static final String SELECT = "SELECT t.*, u.nom AS client_nom, u.email AS client_email, cl.telephone AS client_tel, "
            + "tech.nom AS tech_nom, tech.email AS tech_email, tech.specialite AS tech_specialite "
            + "FROM tickets t JOIN clients cl ON cl.id = t.client_id JOIN utilisateurs u ON u.id = cl.id "
            + "LEFT JOIN utilisateurs tech ON tech.id = t.technicien_id ";

    private static Ticket map(ResultSet rs) throws SQLException {
        Client c = new Client();
        c.setId(rs.getInt("client_id"));
        c.setNom(rs.getString("client_nom"));
        c.setEmail(rs.getString("client_email"));
        c.setTelephone(rs.getString("client_tel"));
        c.setRole(Role.CLIENT);

        Ticket t = new Ticket();
        t.setId(rs.getInt("id"));
        t.setClient(c);
        t.setSujet(rs.getString("sujet"));
        t.setDescription(rs.getString("description"));
        t.setPriorite(Jdbc.enumValue(rs, "priorite", PrioriteTicket.class));
        t.setStatut(Jdbc.enumValue(rs, "statut", StatutTicket.class));
        t.setDateOuverture(Jdbc.dateTime(rs, "date_ouverture"));
        t.setDateCloture(Jdbc.dateTime(rs, "date_cloture"));
        Integer techId = Jdbc.nullableInt(rs, "technicien_id");
        if (techId != null) {
            Technicien tech = new Technicien();
            tech.setId(techId);
            tech.setNom(rs.getString("tech_nom"));
            tech.setEmail(rs.getString("tech_email"));
            tech.setSpecialite(rs.getString("tech_specialite"));
            tech.setRole(Role.TECHNICIEN);
            t.setTechnicien(tech);
        }
        return t;
    }

    public List<Ticket> findAll() {
        return Jdbc.list(SELECT + "ORDER BY t.date_ouverture DESC", TicketDao::map);
    }

    public List<Ticket> findByClient(int clientId) {
        return Jdbc.list(SELECT + "WHERE t.client_id = ? ORDER BY t.date_ouverture DESC", TicketDao::map, clientId);
    }

    public Optional<Ticket> findById(int id) {
        return Jdbc.one(SELECT + "WHERE t.id = ?", TicketDao::map, id);
    }

    public int insert(Ticket t) {
        int id = Jdbc.insert("INSERT INTO tickets (client_id, technicien_id, sujet, description, priorite, statut, date_ouverture, date_cloture) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                t.getClient().getId(), t.getTechnicien() == null ? null : t.getTechnicien().getId(), t.getSujet(),
                t.getDescription(), t.getPriorite(), t.getStatut(), t.getDateOuverture(), t.getDateCloture());
        t.setId(id);
        return id;
    }

    public void update(Ticket t) {
        Jdbc.update("UPDATE tickets SET technicien_id = ?, sujet = ?, description = ?, priorite = ?, statut = ?, date_cloture = ? "
                        + "WHERE id = ?",
                t.getTechnicien() == null ? null : t.getTechnicien().getId(), t.getSujet(), t.getDescription(),
                t.getPriorite(), t.getStatut(), t.getDateCloture(), t.getId());
    }

    public void delete(int id) {
        Jdbc.update("DELETE FROM tickets WHERE id = ?", id);
    }
}

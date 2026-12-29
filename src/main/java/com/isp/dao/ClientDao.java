package com.isp.dao;

import com.isp.db.Database;
import com.isp.db.Jdbc;
import com.isp.model.Client;
import com.isp.model.Role;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Accès aux clients (table clients + compte utilisateur associé). */
public class ClientDao {

    private static final String SELECT = "SELECT u.id, u.nom, u.email, u.mot_de_passe, u.actif, u.date_creation, "
            + "c.adresse, c.telephone, c.date_inscription "
            + "FROM clients c JOIN utilisateurs u ON u.id = c.id ";

    static Client map(ResultSet rs) throws SQLException {
        Client c = new Client();
        c.setId(rs.getInt("id"));
        c.setNom(rs.getString("nom"));
        c.setEmail(rs.getString("email"));
        c.setMotDePasseHache(rs.getString("mot_de_passe"));
        c.setRole(Role.CLIENT);
        c.setActif(rs.getBoolean("actif"));
        c.setDateCreation(Jdbc.dateTime(rs, "date_creation"));
        c.setAdresse(rs.getString("adresse"));
        c.setTelephone(rs.getString("telephone"));
        c.setDateInscription(Jdbc.date(rs, "date_inscription"));
        return c;
    }

    public List<Client> findAll() {
        return Jdbc.list(SELECT + "ORDER BY u.nom", ClientDao::map);
    }

    public Optional<Client> findById(int id) {
        return Jdbc.one(SELECT + "WHERE c.id = ?", ClientDao::map, id);
    }

    /** Crée le compte utilisateur puis la fiche client, dans une même transaction. */
    public int insert(Client c) {
        return Database.tx(conn -> {
            if (c.getDateInscription() == null) {
                c.setDateInscription(LocalDate.now());
            }
            if (c.getDateCreation() == null) {
                c.setDateCreation(LocalDateTime.now());
            }
            int id = Jdbc.insert("INSERT INTO utilisateurs (nom, email, mot_de_passe, role, actif, date_creation) "
                            + "VALUES (?, ?, ?, 'CLIENT', ?, ?)",
                    c.getNom(), c.getEmail(), c.getMotDePasseHache(), c.isActif(), c.getDateCreation());
            Jdbc.update("INSERT INTO clients (id, adresse, telephone, date_inscription) VALUES (?, ?, ?, ?)",
                    id, c.getAdresse(), c.getTelephone(), c.getDateInscription());
            c.setId(id);
            return id;
        });
    }

    public void update(Client c) {
        Database.tx(() -> {
            Jdbc.update("UPDATE utilisateurs SET nom = ?, email = ?, actif = ? WHERE id = ?",
                    c.getNom(), c.getEmail(), c.isActif(), c.getId());
            Jdbc.update("UPDATE clients SET adresse = ?, telephone = ? WHERE id = ?",
                    c.getAdresse(), c.getTelephone(), c.getId());
        });
    }

    /** Supprime le client ; ses abonnements, factures, paiements et tickets suivent (cascade). */
    public void delete(int id) {
        Jdbc.update("DELETE FROM utilisateurs WHERE id = ? AND role = 'CLIENT'", id);
    }

    public long count() {
        return Jdbc.count("SELECT COUNT(*) FROM clients");
    }
}

package com.isp.db;

import java.sql.SQLException;

/** Erreur d'accès aux données, avec un message compréhensible par l'utilisateur. */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public static DataAccessException from(SQLException e) {
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        String message;
        if (state.startsWith("23")) {
            String detail = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
            if (detail.contains("foreign") || detail.contains("référentiel") || detail.contains("referential")) {
                message = "Opération impossible : cet élément est utilisé par d'autres données.";
            } else {
                message = "Cette valeur existe déjà (doublon).";
            }
        } else if (state.startsWith("08")) {
            message = "Connexion à la base de données perdue ou impossible : " + e.getMessage();
        } else if ("28000".equals(state)) {
            message = "Accès refusé : identifiant ou mot de passe MySQL incorrect.";
        } else {
            message = "Erreur base de données : " + e.getMessage();
        }
        return new DataAccessException(message, e);
    }
}

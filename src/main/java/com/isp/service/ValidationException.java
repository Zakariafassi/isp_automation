package com.isp.service;

/** Données saisies invalides ; le message est affiché tel quel à l'utilisateur. */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}

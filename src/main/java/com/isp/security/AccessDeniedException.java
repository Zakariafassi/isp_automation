package com.isp.security;

/** Levée lorsqu'un utilisateur tente une action interdite par son rôle. */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}

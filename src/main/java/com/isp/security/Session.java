package com.isp.security;

import com.isp.model.Role;
import com.isp.model.Utilisateur;

/** Utilisateur connecté (application mono-poste : une seule session à la fois). */
public final class Session {

    private static volatile Utilisateur current;

    private Session() {
    }

    public static void open(Utilisateur u) {
        current = u;
    }

    public static void close() {
        current = null;
    }

    public static Utilisateur user() {
        return current;
    }

    public static boolean isLoggedIn() {
        return current != null;
    }

    public static Integer userId() {
        return current == null ? null : current.getId();
    }

    public static boolean isClient() {
        return current != null && current.getRole() == Role.CLIENT;
    }

    public static boolean has(Permission p) {
        return current != null && p.allows(current.getRole());
    }

    public static void require(Permission p) {
        if (current == null) {
            throw new AccessDeniedException("Vous devez être connecté.");
        }
        if (!p.allows(current.getRole())) {
            throw new AccessDeniedException("Action non autorisée pour votre rôle.");
        }
    }
}

package com.isp.security;

import com.isp.model.Role;

import java.util.EnumSet;
import java.util.Set;

import static com.isp.model.Role.ADMIN;
import static com.isp.model.Role.CLIENT;
import static com.isp.model.Role.TECHNICIEN;

/**
 * Matrice des droits : chaque permission liste les rôles qui la possèdent.
 * Les clients ne voient que leurs propres données (filtrage dans les services).
 */
public enum Permission {
    DASHBOARD_VIEW(ADMIN, TECHNICIEN, CLIENT),

    CLIENTS_VIEW(ADMIN, TECHNICIEN),
    CLIENTS_EDIT(ADMIN),
    CLIENTS_DELETE(ADMIN),

    OFFRES_VIEW(ADMIN, TECHNICIEN, CLIENT),
    OFFRES_EDIT(ADMIN),

    ABONNEMENTS_VIEW(ADMIN, CLIENT),
    ABONNEMENTS_EDIT(ADMIN),
    ABONNEMENTS_DELETE(ADMIN),

    FACTURES_VIEW(ADMIN, CLIENT),
    FACTURES_EDIT(ADMIN),

    PAIEMENTS_VIEW(ADMIN, CLIENT),
    PAIEMENTS_EDIT(ADMIN),

    RESEAU_VIEW(ADMIN, TECHNICIEN),
    RESEAU_EDIT(ADMIN, TECHNICIEN),

    TICKETS_VIEW(ADMIN, TECHNICIEN, CLIENT),
    TICKETS_CREATE(ADMIN, CLIENT),
    TICKETS_MANAGE(ADMIN, TECHNICIEN),
    TICKETS_DELETE(ADMIN),

    USERS_MANAGE(ADMIN),
    JOURNAL_VIEW(ADMIN),
    /** Paramètres avancés de la base de données. */
    DATABASE_ADMIN(ADMIN);

    private final Set<Role> roles;

    Permission(Role... roles) {
        this.roles = EnumSet.noneOf(Role.class);
        this.roles.addAll(Set.of(roles));
    }

    public boolean allows(Role role) {
        return role != null && roles.contains(role);
    }
}

package com.isp.model;

import java.time.LocalDateTime;

/** Utilisateur du système (classe mère de Client et Technicien). */
public class Utilisateur {

    private int id;
    private String nom;
    private String email;
    private String motDePasseHache;
    private Role role;
    private boolean actif = true;
    private LocalDateTime dateCreation = LocalDateTime.now();

    public Utilisateur() {
    }

    public Utilisateur(int id, String nom, String email, String motDePasseHache, Role role) {
        this.id = id;
        this.nom = nom;
        this.email = email;
        this.motDePasseHache = motDePasseHache;
        this.role = role;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMotDePasseHache() {
        return motDePasseHache;
    }

    public void setMotDePasseHache(String motDePasseHache) {
        this.motDePasseHache = motDePasseHache;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    /** Un compte inactif ne peut plus se connecter. */
    public boolean isActif() {
        return actif;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }

    /** Vérifie si l'utilisateur possède le rôle donné. */
    public boolean aLeRole(Role r) {
        return this.role == r;
    }

    @Override
    public String toString() {
        return "Utilisateur{" + "id=" + id + ", " + "nom=" + nom + ", " + "email=" + email + ", " + "role=" + role + "}";
    }
}

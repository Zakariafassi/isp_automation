package com.isp.model;

import java.time.LocalDateTime;

/** Trace des actions sensibles (qui a fait quoi, quand). */
public class JournalActivite {

    private int id;
    private String action;
    private Utilisateur utilisateur;
    private LocalDateTime date;

    public JournalActivite() {
    }

    public JournalActivite(int id, String action, Utilisateur utilisateur) {
        this.id = id;
        this.action = action;
        this.utilisateur = utilisateur;
        this.date = LocalDateTime.now();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public Utilisateur getUtilisateur() {
        return utilisateur;
    }

    public void setUtilisateur(Utilisateur utilisateur) {
        this.utilisateur = utilisateur;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    @Override
    public String toString() {
        return "JournalActivite{" + "id=" + id + ", " + "action=" + action + "}";
    }
}

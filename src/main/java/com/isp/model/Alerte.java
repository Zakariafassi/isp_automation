package com.isp.model;

import java.time.LocalDateTime;

/** Alerte générée par la supervision réseau. */
public class Alerte {

    private int id;
    private Equipement equipement;
    private NiveauAlerte niveau;
    private String message;
    private LocalDateTime date;
    private boolean traitee;
    private Technicien technicien;

    public Alerte() {
    }

    public Alerte(int id, Equipement equipement, NiveauAlerte niveau, String message) {
        this.id = id;
        this.equipement = equipement;
        this.niveau = niveau;
        this.message = message;
        this.date = LocalDateTime.now();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Equipement getEquipement() {
        return equipement;
    }

    public void setEquipement(Equipement equipement) {
        this.equipement = equipement;
    }

    public NiveauAlerte getNiveau() {
        return niveau;
    }

    public void setNiveau(NiveauAlerte niveau) {
        this.niveau = niveau;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public boolean isTraitee() {
        return traitee;
    }

    public void setTraitee(boolean traitee) {
        this.traitee = traitee;
    }

    public Technicien getTechnicien() {
        return technicien;
    }

    public void setTechnicien(Technicien technicien) {
        this.technicien = technicien;
    }

    public void assigner(Technicien t) {
        this.technicien = t;
        t.getAlertesAssignees().add(this);
    }

    public void marquerTraitee() {
        this.traitee = true;
    }

    @Override
    public String toString() {
        return "Alerte{" + "id=" + id + ", " + "niveau=" + niveau + ", " + "message=" + message + ", " + "traitee=" + traitee + "}";
    }
}

package com.isp.ui.components;

import com.isp.model.EtatEquipement;
import com.isp.model.ModePaiement;
import com.isp.model.NiveauAlerte;
import com.isp.model.PrioriteTicket;
import com.isp.model.Role;
import com.isp.model.StatutAbonnement;
import com.isp.model.StatutFacture;
import com.isp.model.StatutTicket;
import javafx.scene.control.Label;
import javafx.scene.shape.Circle;

/** Pastille de statut : point coloré + libellé (la couleur n'est jamais seule porteuse de sens). */
public final class Badge {

    public enum Tone { SUCCESS, WARNING, DANGER, INFO, NEUTRAL, PRIMARY }

    private Badge() {
    }

    public static Label of(String text, Tone tone) {
        Label l = new Label(text);
        Circle dot = new Circle(3.5);
        dot.getStyleClass().add("badge-dot");
        l.setGraphic(dot);
        l.getStyleClass().addAll("badge", "badge-" + tone.name().toLowerCase());
        l.setMinWidth(Label.USE_PREF_SIZE);
        return l;
    }

    public static Label of(Enum<?> value) {
        return of(Fmt.label(value), tone(value));
    }

    public static Tone tone(Enum<?> v) {
        if (v instanceof StatutAbonnement s) {
            return switch (s) {
                case ACTIF -> Tone.SUCCESS;
                case SUSPENDU -> Tone.WARNING;
                case RESILIE -> Tone.NEUTRAL;
            };
        }
        if (v instanceof StatutFacture s) {
            return switch (s) {
                case PAYEE -> Tone.SUCCESS;
                case PARTIELLE -> Tone.WARNING;
                case IMPAYEE -> Tone.DANGER;
            };
        }
        if (v instanceof StatutTicket s) {
            return switch (s) {
                case OUVERT -> Tone.INFO;
                case ASSIGNE -> Tone.PRIMARY;
                case EN_COURS -> Tone.WARNING;
                case CLOTURE -> Tone.SUCCESS;
            };
        }
        if (v instanceof PrioriteTicket p) {
            return switch (p) {
                case BASSE -> Tone.NEUTRAL;
                case NORMALE -> Tone.INFO;
                case HAUTE -> Tone.WARNING;
                case URGENTE -> Tone.DANGER;
            };
        }
        if (v instanceof EtatEquipement e) {
            return switch (e) {
                case EN_LIGNE -> Tone.SUCCESS;
                case SURCHARGE -> Tone.WARNING;
                case HORS_LIGNE -> Tone.DANGER;
                case MAINTENANCE -> Tone.INFO;
            };
        }
        if (v instanceof NiveauAlerte n) {
            return switch (n) {
                case INFO -> Tone.INFO;
                case AVERTISSEMENT -> Tone.WARNING;
                case CRITIQUE -> Tone.DANGER;
            };
        }
        if (v instanceof Role || v instanceof ModePaiement) {
            return Tone.PRIMARY;
        }
        return Tone.NEUTRAL;
    }
}

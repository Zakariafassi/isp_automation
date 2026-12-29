package com.isp.ui.components;

import com.isp.model.EtatEquipement;
import com.isp.model.ModePaiement;
import com.isp.model.NiveauAlerte;
import com.isp.model.PrioriteTicket;
import com.isp.model.Role;
import com.isp.model.StatutAbonnement;
import com.isp.model.StatutFacture;
import com.isp.model.StatutTicket;
import com.isp.model.TypeConnexion;
import com.isp.model.TypeEquipement;

import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Formatage des valeurs affichées (monnaie, dates, libellés des énumérations). */
public final class Fmt {

    public static final Locale FR = Locale.FRANCE;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Map<Enum<?>, String> LABELS = new HashMap<>();

    static {
        LABELS.put(Role.ADMIN, "Administrateur");
        LABELS.put(Role.TECHNICIEN, "Technicien");
        LABELS.put(Role.CLIENT, "Client");

        LABELS.put(StatutAbonnement.ACTIF, "Actif");
        LABELS.put(StatutAbonnement.SUSPENDU, "Suspendu");
        LABELS.put(StatutAbonnement.RESILIE, "Résilié");

        LABELS.put(StatutFacture.IMPAYEE, "Impayée");
        LABELS.put(StatutFacture.PARTIELLE, "Partielle");
        LABELS.put(StatutFacture.PAYEE, "Payée");

        LABELS.put(StatutTicket.OUVERT, "Ouvert");
        LABELS.put(StatutTicket.ASSIGNE, "Assigné");
        LABELS.put(StatutTicket.EN_COURS, "En cours");
        LABELS.put(StatutTicket.CLOTURE, "Clôturé");

        LABELS.put(PrioriteTicket.BASSE, "Basse");
        LABELS.put(PrioriteTicket.NORMALE, "Normale");
        LABELS.put(PrioriteTicket.HAUTE, "Haute");
        LABELS.put(PrioriteTicket.URGENTE, "Urgente");

        LABELS.put(EtatEquipement.EN_LIGNE, "En ligne");
        LABELS.put(EtatEquipement.HORS_LIGNE, "Hors ligne");
        LABELS.put(EtatEquipement.SURCHARGE, "Surcharge");
        LABELS.put(EtatEquipement.MAINTENANCE, "Maintenance");

        LABELS.put(NiveauAlerte.INFO, "Info");
        LABELS.put(NiveauAlerte.AVERTISSEMENT, "Avertissement");
        LABELS.put(NiveauAlerte.CRITIQUE, "Critique");

        LABELS.put(ModePaiement.ESPECES, "Espèces");
        LABELS.put(ModePaiement.CARTE, "Carte bancaire");
        LABELS.put(ModePaiement.VIREMENT, "Virement");
        LABELS.put(ModePaiement.CHEQUE, "Chèque");

        LABELS.put(TypeConnexion.ADSL, "ADSL");
        LABELS.put(TypeConnexion.FIBRE, "Fibre optique");
        LABELS.put(TypeConnexion.LTE_4G, "4G LTE");
        LABELS.put(TypeConnexion.NR_5G, "5G");

        LABELS.put(TypeEquipement.ROUTEUR, "Routeur");
        LABELS.put(TypeEquipement.SWITCH, "Switch");
        LABELS.put(TypeEquipement.BORNE, "Borne radio");
        LABELS.put(TypeEquipement.SERVEUR, "Serveur");
    }

    private Fmt() {
    }

    public static String label(Enum<?> e) {
        if (e == null) {
            return "—";
        }
        return LABELS.getOrDefault(e, e.name());
    }

    public static String money(double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(FR);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return nf.format(amount) + " DH";
    }

    /** Montant arrondi sans décimales, pour les grands chiffres. */
    public static String moneyShort(double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(FR);
        nf.setMaximumFractionDigits(0);
        return nf.format(amount) + " DH";
    }

    /** Valeur compacte pour les axes : 12,5 k. */
    public static String compact(double v) {
        if (Math.abs(v) >= 1_000_000) {
            return trim(v / 1_000_000) + " M";
        }
        if (Math.abs(v) >= 1_000) {
            return trim(v / 1_000) + " k";
        }
        return trim(v);
    }

    private static String trim(double v) {
        NumberFormat nf = NumberFormat.getNumberInstance(FR);
        nf.setMaximumFractionDigits(1);
        return nf.format(v);
    }

    public static String number(long n) {
        return NumberFormat.getIntegerInstance(FR).format(n);
    }

    public static String percent(double ratio) {
        NumberFormat nf = NumberFormat.getPercentInstance(FR);
        nf.setMaximumFractionDigits(1);
        return nf.format(ratio);
    }

    public static String date(LocalDate d) {
        return d == null ? "—" : DATE.format(d);
    }

    public static String dateTime(LocalDateTime d) {
        return d == null ? "—" : DATE_TIME.format(d);
    }

    public static String month(YearMonth ym) {
        String m = ym.getMonth().getDisplayName(TextStyle.SHORT, FR);
        return capitalize(m.replace(".", "")) + " " + String.valueOf(ym.getYear()).substring(2);
    }

    public static String monthLong(YearMonth ym) {
        return capitalize(ym.getMonth().getDisplayName(TextStyle.FULL, FR)) + " " + ym.getYear();
    }

    /** Période courte pour les colonnes de tableau : « Déc 2026 ». */
    public static String periodeShort(String p) {
        try {
            YearMonth ym = YearMonth.parse(p);
            return capitalize(ym.getMonth().getDisplayName(TextStyle.SHORT, FR).replace(".", "")) + " " + ym.getYear();
        } catch (Exception e) {
            return p;
        }
    }

    public static String periode(String p) {
        try {
            return monthLong(YearMonth.parse(p));
        } catch (Exception e) {
            return p;
        }
    }

    /** « il y a 5 min », « il y a 2 h », « hier »... */
    public static String relative(LocalDateTime t) {
        if (t == null) {
            return "—";
        }
        Duration d = Duration.between(t, LocalDateTime.now());
        long min = d.toMinutes();
        if (min < 1) return "à l'instant";
        if (min < 60) return "il y a " + min + " min";
        long h = d.toHours();
        if (h < 24) return "il y a " + h + " h";
        long days = d.toDays();
        if (days == 1) return "hier";
        if (days < 30) return "il y a " + days + " j";
        return date(t.toLocalDate());
    }

    public static String initials(String name) {
        if (name == null || name.isBlank()) {
            return "?";
        }
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(FR);
    }

    public static String capitalize(String s) {
        return s == null || s.isEmpty() ? s : s.substring(0, 1).toUpperCase(FR) + s.substring(1);
    }

    public static String orDash(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }
}

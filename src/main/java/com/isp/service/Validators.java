package com.isp.service;

import java.util.regex.Pattern;

/** Règles de validation communes aux formulaires et aux services. */
public final class Validators {

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)*\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ().-]{6,20}$");
    private static final Pattern IPV4 = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:]{2,39}$");
    private static final Pattern PERIODE = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

    public static final int MIN_PASSWORD = 6;

    private Validators() {
    }

    public static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Le champ « " + field + " » est obligatoire.");
        }
        return value.trim();
    }

    public static String maxLength(String value, int max, String field) {
        if (value != null && value.length() > max) {
            throw new ValidationException("« " + field + " » ne doit pas dépasser " + max + " caractères.");
        }
        return value;
    }

    public static String email(String value) {
        String v = required(value, "E-mail").toLowerCase();
        if (!EMAIL.matcher(v).matches()) {
            throw new ValidationException("Adresse e-mail invalide.");
        }
        return v;
    }

    public static String phone(String value, boolean mandatory) {
        if (value == null || value.isBlank()) {
            if (mandatory) {
                throw new ValidationException("Le numéro de téléphone est obligatoire.");
            }
            return null;
        }
        String v = value.trim();
        if (!PHONE.matcher(v).matches()) {
            throw new ValidationException("Numéro de téléphone invalide (6 à 20 chiffres).");
        }
        return v;
    }

    public static String ip(String value) {
        String v = required(value, "Adresse IP");
        if (!IPV4.matcher(v).matches() && !(v.contains(":") && IPV6.matcher(v).matches())) {
            throw new ValidationException("Adresse IP invalide (ex. 192.168.1.1).");
        }
        return v;
    }

    public static String password(String value) {
        if (value == null || value.length() < MIN_PASSWORD) {
            throw new ValidationException("Le mot de passe doit contenir au moins " + MIN_PASSWORD + " caractères.");
        }
        return value;
    }

    public static String periode(String value) {
        if (value == null || !PERIODE.matcher(value).matches()) {
            throw new ValidationException("Période invalide (format AAAA-MM).");
        }
        return value;
    }

    public static int range(int value, int min, int max, String field) {
        if (value < min || value > max) {
            throw new ValidationException("« " + field + " » doit être compris entre " + min + " et " + max + ".");
        }
        return value;
    }

    public static double positive(double value, String field) {
        if (value <= 0 || Double.isNaN(value)) {
            throw new ValidationException("« " + field + " » doit être supérieur à 0.");
        }
        return value;
    }

    public static boolean isEmail(String v) {
        return v != null && EMAIL.matcher(v.trim()).matches();
    }
}

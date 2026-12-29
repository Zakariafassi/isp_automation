package com.isp.service;

import com.isp.dao.AbonnementDao;
import com.isp.dao.AlerteDao;
import com.isp.dao.ClientDao;
import com.isp.dao.EquipementDao;
import com.isp.dao.FactureDao;
import com.isp.dao.JournalDao;
import com.isp.dao.OffreDao;
import com.isp.dao.PaiementDao;
import com.isp.dao.TicketDao;
import com.isp.dao.UtilisateurDao;
import com.isp.db.Database;
import com.isp.model.Abonnement;
import com.isp.model.Alerte;
import com.isp.model.Client;
import com.isp.model.Equipement;
import com.isp.model.EtatEquipement;
import com.isp.model.Facture;
import com.isp.model.ModePaiement;
import com.isp.model.NiveauAlerte;
import com.isp.model.Offre;
import com.isp.model.Paiement;
import com.isp.model.PrioriteTicket;
import com.isp.model.Role;
import com.isp.model.StatutAbonnement;
import com.isp.model.StatutFacture;
import com.isp.model.StatutTicket;
import com.isp.model.Technicien;
import com.isp.model.Ticket;
import com.isp.model.TypeConnexion;
import com.isp.model.TypeEquipement;
import com.isp.model.Utilisateur;
import com.isp.security.PasswordHasher;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Jeu de données de démonstration, inséré dans la base sur demande explicite
 * (case à cocher de l'écran de configuration) et uniquement si la base ne contient aucun client.
 */
public class DemoDataSeeder {

    public static final String DEMO_STAFF_PASSWORD = "Demo@123";
    public static final String DEMO_CLIENT_PASSWORD = "Client@123";
    public static final String DEMO_CLIENT_EMAIL = "amine@mail.com";

    private static final int MOIS_FACTURES = 6;

    private static final String[][] CLIENTS = {
            {"Amine Benali", "Casablanca"}, {"Salma Alaoui", "Rabat"}, {"Youssef Chraibi", "Marrakech"},
            {"Imane Bennani", "Casablanca"}, {"Omar El Fassi", "Fès"}, {"Khadija Tahiri", "Tanger"},
            {"Mehdi Lahlou", "Casablanca"}, {"Fatima Zahra Idrissi", "Rabat"}, {"Hamza Berrada", "Agadir"},
            {"Nora Sebti", "Casablanca"}, {"Reda Benjelloun", "Meknès"}, {"Leila Kettani", "Marrakech"},
            {"Anas Ouazzani", "Kénitra"}, {"Siham Bouzid", "Oujda"}, {"Rachid Amrani", "Casablanca"},
            {"Houda Filali", "Tétouan"}, {"Ilyas Mansouri", "Rabat"}, {"Zineb Cherkaoui", "Casablanca"},
            {"Adil Naciri", "Fès"}, {"Meryem Skalli", "Tanger"}, {"Soufiane Raji", "Agadir"},
            {"Hajar Lamrani", "Casablanca"}, {"Badr Guessous", "Marrakech"}, {"Kenza Hajji", "Rabat"},
            {"Tarik Zniber", "Casablanca"}, {"Ghita Benkirane", "Fès"}, {"Ayoub Squalli", "Tanger"},
            {"Sanae Mouline", "Kénitra"}, {"Nabil Bennis", "Casablanca"}, {"Asmae Tazi", "Rabat"},
            {"Hicham Belkadi", "Oujda"}, {"Dounia Lazrak", "Casablanca"}
    };
    private static final String[] RUES = {"Bd Zerktouni", "Avenue Hassan II", "Rue Ibn Sina", "Bd Anfa",
            "Avenue Mohammed V", "Rue Allal Ben Abdellah", "Bd Al Massira", "Avenue des FAR", "Rue de Fès",
            "Bd Abdelmoumen"};

    private final Random random = new Random(42);

    public boolean canSeed() {
        return new ClientDao().count() == 0;
    }

    public void seed() {
        if (!canSeed()) {
            return;
        }
        Database.tx(() -> {
            UtilisateurDao userDao = new UtilisateurDao();
            Utilisateur admin = userDao.findByEmail(AuthService.DEFAULT_ADMIN_EMAIL).orElse(null);
            List<Technicien> techs = seedStaff(userDao);
            List<Offre> offres = seedOffres();
            List<Abonnement> abonnements = seedClients(offres);
            int nbFactures = seedFactures(abonnements);
            seedReseau(techs);
            seedTickets(abonnements, techs);
            JournalDao journal = new JournalDao();
            Integer adminId = admin == null ? null : admin.getId();
            journal.insert(adminId, "Import des données de démonstration : " + CLIENTS.length + " clients, "
                    + abonnements.size() + " abonnements, " + nbFactures + " factures", LocalDateTime.now());
        });
    }

    private List<Technicien> seedStaff(UtilisateurDao dao) {
        String hash = PasswordHasher.hash(DEMO_STAFF_PASSWORD);
        Object[][] staff = {
                {"Sara Idrissi", "technicien@isp.ma", Role.TECHNICIEN, "Réseau fibre optique"},
                {"Karim Tazi", "karim.tazi@isp.ma", Role.TECHNICIEN, "Radio 4G / 5G"},
        };
        List<Technicien> techs = new ArrayList<>();
        for (Object[] s : staff) {
            if (dao.findByEmail((String) s[1]).isPresent()) {
                continue;
            }
            Role role = (Role) s[2];
            Utilisateur u;
            if (role == Role.TECHNICIEN) {
                Technicien t = new Technicien(0, (String) s[0], (String) s[1], hash, (String) s[3]);
                techs.add(t);
                u = t;
            } else {
                u = new Utilisateur(0, (String) s[0], (String) s[1], hash, role);
            }
            u.setDateCreation(LocalDateTime.now().minusMonths(14));
            dao.insert(u);
        }
        if (techs.isEmpty()) {
            techs.addAll(dao.findTechniciensActifs());
        }
        return techs;
    }

    private List<Offre> seedOffres() {
        OffreDao dao = new OffreDao();
        List<Offre> offres = List.of(
                new Offre(0, "ADSL Essentiel", 20, 199, 12, TypeConnexion.ADSL),
                new Offre(0, "Fibre 100", 100, 299, 12, TypeConnexion.FIBRE),
                new Offre(0, "Fibre 500", 500, 449, 12, TypeConnexion.FIBRE),
                new Offre(0, "Fibre 1 Giga", 1000, 699, 24, TypeConnexion.FIBRE),
                new Offre(0, "Box 4G+", 50, 249, 6, TypeConnexion.LTE_4G),
                new Offre(0, "5G Pro", 300, 399, 12, TypeConnexion.NR_5G));
        offres.forEach(dao::insert);
        Offre archivee = new Offre(0, "ADSL Classic 8M", 8, 149, 12, TypeConnexion.ADSL);
        archivee.setActive(false);
        dao.insert(archivee);
        return offres;
    }

    private List<Abonnement> seedClients(List<Offre> offres) {
        ClientDao clientDao = new ClientDao();
        AbonnementDao aboDao = new AbonnementDao();
        String hash = PasswordHasher.hash(DEMO_CLIENT_PASSWORD);
        LocalDate today = LocalDate.now();
        int[] poidsOffres = {3, 6, 4, 2, 3, 2};
        List<Abonnement> out = new ArrayList<>();

        for (int i = 0; i < CLIENTS.length; i++) {
            String nom = CLIENTS[i][0];
            String ville = CLIENTS[i][1];
            Client c = new Client(0, nom, i == 0 ? DEMO_CLIENT_EMAIL : email(nom), hash,
                    (1 + random.nextInt(180)) + ", " + RUES[random.nextInt(RUES.length)] + ", " + ville,
                    i == 0 ? "0600000000" : String.format("06%08d", random.nextInt(100_000_000)));
            // inscriptions étalées sur les 14 derniers mois, quelques-unes ce mois-ci
            LocalDate inscription = i >= CLIENTS.length - 3
                    ? today.withDayOfMonth(1).plusDays(random.nextInt(Math.max(1, today.getDayOfMonth())))
                    : today.minusDays(35 + random.nextInt(390));
            c.setDateInscription(inscription);
            c.setDateCreation(inscription.atTime(9 + random.nextInt(8), random.nextInt(60)));
            if (i == 17 || i == 26) {
                c.setActif(false);
            }
            clientDao.insert(c);

            Offre offre = pick(offres, poidsOffres);
            Abonnement a = new Abonnement(0, c, offre, inscription);
            while (a.getDateFin().isBefore(today)) {
                a.renouveler();
            }
            if (!c.isActif() || i == 9) {
                a.resilier();
                LocalDate fin = today.minusDays(20 + random.nextInt(40));
                a.setDateFin(fin.isBefore(a.getDateDebut().plusDays(15)) ? a.getDateDebut().plusDays(15) : fin);
            } else if (i == 5 || i == 13 || i == 22) {
                a.suspendre();
            }
            aboDao.insert(a);
            out.add(a);

            if (i % 8 == 3) { // quelques clients avec un second abonnement (mobile)
                Offre mobile = offres.get(random.nextBoolean() ? 4 : 5);
                Abonnement b = new Abonnement(0, c, mobile, inscription.plusDays(30).isAfter(today) ? inscription : inscription.plusDays(30));
                while (b.getDateFin().isBefore(today)) {
                    b.renouveler();
                }
                aboDao.insert(b);
                out.add(b);
            }
        }
        return out;
    }

    private int seedFactures(List<Abonnement> abonnements) {
        FactureDao factureDao = new FactureDao();
        PaiementDao paiementDao = new PaiementDao();
        LocalDate today = LocalDate.now();
        YearMonth current = YearMonth.from(today);
        int count = 0;
        for (Abonnement a : abonnements) {
            YearMonth start = YearMonth.from(a.getDateDebut());
            YearMonth first = current.minusMonths(MOIS_FACTURES - 1L);
            if (start.isAfter(first)) {
                first = start;
            }
            YearMonth last = current;
            if (a.getStatut() == StatutAbonnement.RESILIE) {
                last = YearMonth.from(a.getDateFin());
            } else if (a.getStatut() == StatutAbonnement.SUSPENDU) {
                last = current.minusMonths(1);
            }
            for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
                Facture f = a.genererFacture(0, m.toString());
                if (f == null) {
                    continue;
                }
                f.setDateEmission(m.atDay(1));
                f.setDateEcheance(m.atDay(1).plusDays(Facture.DELAI_PAIEMENT_JOURS));
                boolean courant = m.equals(current);
                int r = random.nextInt(100);
                double paye;
                if (a.getStatut() == StatutAbonnement.SUSPENDU && m.equals(last)) {
                    paye = 0; // la suspension fait suite à un impayé
                } else if (courant) {
                    paye = r < 55 ? f.getMontant() : r < 65 ? Math.round(f.getMontant() / 2) : 0;
                } else {
                    paye = r < 88 ? f.getMontant() : r < 93 ? Math.round(f.getMontant() / 2) : 0;
                }
                List<Paiement> paiements = new ArrayList<>();
                if (paye > 0) {
                    LocalDate date = f.getDateEmission().plusDays(1 + random.nextInt(14));
                    if (date.isAfter(today)) {
                        date = today;
                    }
                    Paiement p = new Paiement(0, paye, mode());
                    p.setDate(date);
                    f.ajouterPaiement(p);
                    paiements.add(p);
                }
                factureDao.insert(f);
                for (Paiement p : paiements) {
                    paiementDao.insert(p, f.getId());
                }
                if (f.getStatut() != StatutFacture.IMPAYEE) {
                    factureDao.updateStatut(f.getId(), f.getStatut());
                }
                count++;
            }
        }
        return count;
    }

    private void seedReseau(List<Technicien> techs) {
        EquipementDao eqDao = new EquipementDao();
        AlerteDao alerteDao = new AlerteDao();
        LocalDateTime now = LocalDateTime.now();
        Object[][] eqs = {
                {"Routeur-Centre", TypeEquipement.ROUTEUR, "10.0.0.1", "Casablanca - Datacenter", 48},
                {"Core-Router-Rabat", TypeEquipement.ROUTEUR, "10.0.1.1", "Rabat - Agdal", 37},
                {"Switch-Maarif", TypeEquipement.SWITCH, "10.0.0.12", "Casablanca - Maârif", 62},
                {"Switch-Gueliz", TypeEquipement.SWITCH, "10.0.2.12", "Marrakech - Guéliz", 41},
                {"Switch-Agdal", TypeEquipement.SWITCH, "10.0.1.12", "Rabat - Agdal", 29},
                {"Borne-4G-Marrakech", TypeEquipement.BORNE, "10.0.2.20", "Marrakech - Hivernage", 55},
                {"Borne-5G-Tanger", TypeEquipement.BORNE, "10.0.3.20", "Tanger - Malabata", 33},
                {"Borne-4G-Agadir", TypeEquipement.BORNE, "10.0.5.20", "Agadir - Talborjt", 0},
                {"Routeur-Fes", TypeEquipement.ROUTEUR, "10.0.4.1", "Fès - Ville nouvelle", 12},
                {"Serveur-RADIUS", TypeEquipement.SERVEUR, "127.0.0.1", "Casablanca - Datacenter", 24},
                {"DNS-Cloudflare", TypeEquipement.SERVEUR, "1.1.1.1", "Résolveur DNS public", 8},
                {"DNS-Google", TypeEquipement.SERVEUR, "8.8.8.8", "Résolveur DNS public", 9},
        };
        List<Equipement> list = new ArrayList<>();
        for (Object[] row : eqs) {
            Equipement e = new Equipement(0, (String) row[0], (TypeEquipement) row[1], (String) row[2], (String) row[3]);
            e.setChargePourcent((Integer) row[4]);
            e.setDerniereVerification(now.minusMinutes(5 + random.nextInt(50)));
            eqDao.insert(e);
            list.add(e);
        }
        Technicien t1 = techs.isEmpty() ? null : techs.get(0);
        Technicien t2 = techs.size() > 1 ? techs.get(1) : t1;

        // historique : incidents résolus
        Alerte old1 = new Alerte(0, list.get(1), NiveauAlerte.CRITIQUE, list.get(1).getNom() + " est hors ligne.");
        old1.setDate(now.minusDays(9).withHour(3).withMinute(12));
        old1.setTraitee(true);
        if (t1 != null) old1.setTechnicien(t1);
        alerteDao.insert(old1);
        Alerte old2 = new Alerte(0, list.get(5), NiveauAlerte.AVERTISSEMENT, list.get(5).getNom() + " : charge à 93 %.");
        old2.setDate(now.minusDays(4).withHour(20).withMinute(41));
        old2.setTraitee(true);
        if (t2 != null) old2.setTechnicien(t2);
        alerteDao.insert(old2);

        // incidents en cours, générés par les règles du modèle
        Equipement agadir = list.get(7);
        Alerte down = agadir.changerEtat(EtatEquipement.HORS_LIGNE, 0);
        down.setDate(now.minusHours(2).minusMinutes(17));
        if (t2 != null) down.setTechnicien(t2);
        eqDao.update(agadir);
        alerteDao.insert(down);

        Equipement maarif = list.get(2);
        Alerte charge = maarif.mettreAJourCharge(94, 0);
        charge.setDate(now.minusMinutes(38));
        eqDao.update(maarif);
        alerteDao.insert(charge);

        Equipement fes = list.get(8);
        fes.changerEtat(EtatEquipement.MAINTENANCE, 0);
        eqDao.update(fes);
        Alerte maint = new Alerte(0, fes, NiveauAlerte.INFO, fes.getNom() + " : maintenance planifiée (mise à jour du firmware).");
        maint.setDate(now.minusHours(1));
        alerteDao.insert(maint);
    }

    private void seedTickets(List<Abonnement> abonnements, List<Technicien> techs) {
        TicketDao dao = new TicketDao();
        String[][] sujets = {
                {"Pas de connexion internet", "Le voyant Internet de la box est rouge depuis ce matin."},
                {"Débit très lent le soir", "Le débit chute fortement entre 20 h et 23 h."},
                {"Coupures intermittentes", "La connexion se coupe plusieurs fois par heure."},
                {"Configuration du Wi-Fi", "Besoin d'aide pour changer le nom et le mot de passe du réseau Wi-Fi."},
                {"Erreur sur la facture", "Le montant facturé ne correspond pas à mon offre."},
                {"Demande de changement d'offre", "Je souhaite passer à une offre fibre plus rapide."},
                {"Box qui redémarre seule", "La box redémarre toute seule plusieurs fois par jour."},
                {"Latence élevée", "Ping supérieur à 150 ms sur tous les serveurs."},
                {"Installation fibre à planifier", "Disponibilités pour le passage du technicien."},
                {"Débit inférieur à l'offre", "Le test de débit indique 40 Mbps au lieu de 100 Mbps."},
                {"Antenne 4G sans signal", "Aucun signal depuis le déménagement."},
                {"Problème d'accès à la messagerie", "Impossible d'envoyer des e-mails depuis hier."},
        };
        StatutTicket[] statuts = {StatutTicket.OUVERT, StatutTicket.ASSIGNE, StatutTicket.EN_COURS, StatutTicket.CLOTURE};
        PrioriteTicket[] priorites = PrioriteTicket.values();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < 18; i++) {
            Abonnement a = abonnements.get((i * 7 + 3) % abonnements.size());
            String[] s = sujets[i % sujets.length];
            Ticket t = new Ticket(0, a.getClient(), s[0], s[1], priorites[(i * 3 + 1) % priorites.length]);
            t.setDateOuverture(now.minusHours(2 + (long) i * 31 + random.nextInt(20)));
            StatutTicket statut = statuts[i % statuts.length];
            if (i < 3) {
                statut = StatutTicket.OUVERT;
            }
            if (statut != StatutTicket.OUVERT && !techs.isEmpty()) {
                t.assigner(techs.get(i % techs.size()));
                if (statut == StatutTicket.EN_COURS || statut == StatutTicket.CLOTURE) {
                    t.demarrer();
                }
                if (statut == StatutTicket.CLOTURE) {
                    t.cloturer();
                    t.setDateCloture(t.getDateOuverture().plusHours(3 + random.nextInt(40)));
                    if (t.getDateCloture().isAfter(now)) {
                        t.setDateCloture(now.minusMinutes(10));
                    }
                }
            }
            dao.insert(t);
        }
    }

    private ModePaiement mode() {
        int r = random.nextInt(100);
        return r < 45 ? ModePaiement.CARTE : r < 75 ? ModePaiement.VIREMENT : r < 92 ? ModePaiement.ESPECES : ModePaiement.CHEQUE;
    }

    private <T> T pick(List<T> items, int[] weights) {
        int total = 0;
        for (int w : weights) total += w;
        int r = random.nextInt(total);
        for (int i = 0; i < items.size(); i++) {
            r -= weights[i];
            if (r < 0) return items.get(i);
        }
        return items.get(0);
    }

    private static String email(String nom) {
        String n = java.text.Normalizer.normalize(nom.toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-z ]", "")
                .trim()
                .replaceAll("\\s+", ".");
        return n + "@mail.com";
    }
}

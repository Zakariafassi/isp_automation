package com.isp.service;

import com.isp.dao.AbonnementDao;
import com.isp.dao.AlerteDao;
import com.isp.dao.ClientDao;
import com.isp.dao.EquipementDao;
import com.isp.dao.FactureDao;
import com.isp.dao.JournalDao;
import com.isp.dao.PaiementDao;
import com.isp.dao.TicketDao;
import com.isp.model.Abonnement;
import com.isp.model.Alerte;
import com.isp.model.Client;
import com.isp.model.Equipement;
import com.isp.model.EtatEquipement;
import com.isp.model.Facture;
import com.isp.model.JournalActivite;
import com.isp.model.Paiement;
import com.isp.model.PrioriteTicket;
import com.isp.model.StatutAbonnement;
import com.isp.model.StatutFacture;
import com.isp.model.StatutTicket;
import com.isp.model.Ticket;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Indicateurs du tableau de bord, calculés à partir des données réelles de la base. */
public class DashboardService {

    /** Montant et nombre de factures pour un statut. */
    public record Bucket(long nombre, double montant) {
    }

    /** Indicateurs pour le personnel. */
    public record Stats(
            long totalClients, long clientsActifs, long nouveauxClientsMois,
            long abonnementsActifs, long abonnementsSuspendus, long abonnementsResilies,
            double revenuMois, double revenuMoisPrecedent, double revenuTotal,
            double montantEnAttente, long facturesEnAttente, long facturesEnRetard,
            Map<EtatEquipement, Long> equipementsParEtat, long totalEquipements,
            long alertesNonTraitees, List<Alerte> dernieresAlertes,
            long ticketsOuverts, long ticketsUrgents,
            Map<YearMonth, Double> revenusParMois,
            Map<String, Long> abonnesParOffre,
            Map<StatutFacture, Bucket> facturesParStatut,
            List<JournalActivite> activites) {
    }

    /** Vue d'ensemble pour un client connecté. */
    public record ClientOverview(Client client, List<Abonnement> abonnements, List<Facture> factures,
                                 List<Ticket> tickets, List<Paiement> paiements) {
        public double soldeDu() {
            return factures.stream().filter(f -> !f.estPayee()).mapToDouble(Facture::getResteAPayer).sum();
        }
    }

    public static final int MOIS_HISTORIQUE = 12;

    public Stats load() {
        Session.require(Permission.DASHBOARD_VIEW);
        if (Session.isClient()) {
            throw new com.isp.security.AccessDeniedException("Les indicateurs globaux sont réservés au personnel.");
        }
        LocalDate today = LocalDate.now();
        YearMonth thisMonth = YearMonth.from(today);

        List<Client> clients = new ClientDao().findAll();
        long actifs = clients.stream().filter(Client::isActif).count();
        long nouveaux = clients.stream()
                .filter(c -> c.getDateInscription() != null && YearMonth.from(c.getDateInscription()).equals(thisMonth))
                .count();

        List<Abonnement> abonnements = new AbonnementDao().findAll();
        Map<StatutAbonnement, Long> parStatut = new EnumMap<>(StatutAbonnement.class);
        Map<String, Long> parOffre = new TreeMap<>();
        for (Abonnement a : abonnements) {
            parStatut.merge(a.getStatut(), 1L, Long::sum);
            if (a.estActif()) {
                parOffre.merge(a.getOffre().getNom(), 1L, Long::sum);
            }
        }

        PaiementDao paiementDao = new PaiementDao();
        Map<YearMonth, Double> revenus = new LinkedHashMap<>();
        for (int i = MOIS_HISTORIQUE - 1; i >= 0; i--) {
            revenus.put(thisMonth.minusMonths(i), 0.0);
        }
        for (Paiement p : paiementDao.findSince(thisMonth.minusMonths(MOIS_HISTORIQUE - 1L).atDay(1))) {
            revenus.computeIfPresent(YearMonth.from(p.getDate()), (k, v) -> v + p.getMontant());
        }

        List<Facture> factures = new FactureDao().findAll();
        Map<StatutFacture, Bucket> parStatutFacture = new EnumMap<>(StatutFacture.class);
        double attente = 0;
        long nbAttente = 0;
        long retard = 0;
        for (Facture f : factures) {
            parStatutFacture.merge(f.getStatut(), new Bucket(1, f.getMontant()),
                    (a, b) -> new Bucket(a.nombre() + b.nombre(), a.montant() + b.montant()));
            if (!f.estPayee()) {
                attente += f.getResteAPayer();
                nbAttente++;
                if (f.estEnRetard()) {
                    retard++;
                }
            }
        }

        List<Equipement> equipements = new EquipementDao().findAll();
        Map<EtatEquipement, Long> parEtat = new EnumMap<>(EtatEquipement.class);
        for (EtatEquipement e : EtatEquipement.values()) {
            parEtat.put(e, 0L);
        }
        equipements.forEach(e -> parEtat.merge(e.getEtat(), 1L, Long::sum));

        AlerteDao alerteDao = new AlerteDao();
        List<Ticket> tickets = new TicketDao().findAll();
        long ouverts = tickets.stream().filter(t -> t.getStatut() != StatutTicket.CLOTURE).count();
        long urgents = tickets.stream()
                .filter(t -> t.getStatut() != StatutTicket.CLOTURE && t.getPriorite() == PrioriteTicket.URGENTE).count();

        return new Stats(
                clients.size(), actifs, nouveaux,
                parStatut.getOrDefault(StatutAbonnement.ACTIF, 0L),
                parStatut.getOrDefault(StatutAbonnement.SUSPENDU, 0L),
                parStatut.getOrDefault(StatutAbonnement.RESILIE, 0L),
                revenus.getOrDefault(thisMonth, 0.0),
                revenus.getOrDefault(thisMonth.minusMonths(1), 0.0),
                paiementDao.totalEncaisse(),
                attente, nbAttente, retard,
                parEtat, equipements.size(),
                alerteDao.countNonTraitees(), alerteDao.findNonTraitees(5),
                ouverts, urgents,
                revenus, parOffre, parStatutFacture,
                new JournalDao().findRecent(8));
    }

    public ClientOverview loadClient() {
        if (!Session.isClient()) {
            throw new ValidationException("Vue réservée aux clients.");
        }
        int id = Session.userId();
        Client c = new ClientDao().findById(id).orElseThrow();
        return new ClientOverview(c, new AbonnementDao().findByClient(id), new FactureDao().findByClient(id),
                new TicketDao().findByClient(id), new PaiementDao().findByClient(id));
    }
}

package com.isp.service;

import com.isp.dao.ClientDao;
import com.isp.db.Database;
import com.isp.db.DatabaseConfig;
import com.isp.model.Abonnement;
import com.isp.model.Alerte;
import com.isp.model.Client;
import com.isp.model.Equipement;
import com.isp.model.EtatEquipement;
import com.isp.model.Facture;
import com.isp.model.ModePaiement;
import com.isp.model.NiveauAlerte;
import com.isp.model.Offre;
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
import com.isp.security.AccessDeniedException;
import com.isp.security.Session;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests de bout en bout des services sur une base H2 en mode MySQL
 * (même schéma SQL que la base MySQL de production).
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ServicesIntegrationTest {

    private static final AuthService auth = new AuthService();

    @BeforeAll
    static void setUp() {
        DatabaseConfig cfg = new DatabaseConfig();
        cfg.setUrl("jdbc:h2:mem:isp_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        cfg.setUser("sa");
        cfg.setPassword("");
        Database.configure(cfg);
        Database.initSchema();
        Database.initSchema(); // idempotent
        assertTrue(auth.ensureDefaultAdmin());
        assertFalse(auth.ensureDefaultAdmin());
    }

    private static void loginAdmin() {
        auth.login(AuthService.DEFAULT_ADMIN_EMAIL, AuthService.DEFAULT_ADMIN_PASSWORD);
    }

    @Test
    @Order(1)
    void loginRejectsBadPassword() {
        assertThrows(ValidationException.class, () -> auth.login(AuthService.DEFAULT_ADMIN_EMAIL, "wrong"));
        assertThrows(ValidationException.class, () -> auth.login("nobody@isp.ma", "whatever"));
        loginAdmin();
        assertEquals(Role.ADMIN, Session.user().getRole());
    }

    @Test
    @Order(2)
    void demoSeedPopulatesDatabase() {
        DemoDataSeeder seeder = new DemoDataSeeder();
        assertTrue(seeder.canSeed());
        seeder.seed();
        assertFalse(seeder.canSeed());
        loginAdmin();
        assertEquals(32, new ClientService().findAll().size());
        assertFalse(new FacturationService().findFactures().isEmpty());
        assertFalse(new FacturationService().findPaiements().isEmpty());
        assertEquals(12, new ReseauService().findEquipements().size());
        assertEquals(18, new TicketService().findAll().size());

        DashboardService.Stats s = new DashboardService().load();
        assertEquals(32, s.totalClients());
        assertTrue(s.abonnementsActifs() > 20);
        assertTrue(s.revenuTotal() > 0);
        assertEquals(12, s.revenusParMois().size());
        assertTrue(s.alertesNonTraitees() >= 2);
        assertEquals(1, s.equipementsParEtat().get(EtatEquipement.HORS_LIGNE));
    }

    @Test
    @Order(3)
    void clientCrudAndValidation() {
        loginAdmin();
        ClientService svc = new ClientService();
        assertThrows(ValidationException.class,
                () -> svc.create("", "x@y.ma", "0612345678", "Rue 1", "secret1"));
        assertThrows(ValidationException.class,
                () -> svc.create("Test", "pas-un-email", "0612345678", "Rue 1", "secret1"));
        assertThrows(ValidationException.class,
                () -> svc.create("Test", "amine@mail.com", "0612345678", "Rue 1", "secret1"), "doublon e-mail");

        Client c = svc.create("Client Test", "client.test@mail.com", "0612345678", "1 Rue Test, Rabat", "secret1");
        assertTrue(c.getId() > 0);
        svc.update(c, "Client Test Modifié", "client.test@mail.com", "0612345679", "2 Rue Test, Rabat");
        Client reloaded = new ClientDao().findById(c.getId()).orElseThrow();
        assertEquals("Client Test Modifié", reloaded.getNom());
        svc.setActif(reloaded, false);
        assertFalse(new ClientDao().findById(c.getId()).orElseThrow().isActif());
        svc.delete(reloaded);
        assertTrue(new ClientDao().findById(c.getId()).isEmpty());
    }

    @Test
    @Order(4)
    void subscriptionLifecycleAndBilling() {
        loginAdmin();
        ClientService clients = new ClientService();
        OffreService offres = new OffreService();
        AbonnementService abos = new AbonnementService();
        FacturationService fact = new FacturationService();

        Offre o = offres.save(new Offre(), "Offre Test", 200, 350, 12, TypeConnexion.FIBRE);
        Client c = clients.create("Abonné Test", "abonne.test@mail.com", "0611111111", "Casablanca", "secret1");
        Abonnement a = abos.create(c, o, LocalDate.now().withDayOfMonth(1));
        assertEquals(StatutAbonnement.ACTIF, a.getStatut());
        assertEquals(a.getDateDebut().plusMonths(12), a.getDateFin());

        abos.suspendre(a);
        abos.reactiver(a);
        abos.renouveler(a);
        assertEquals(a.getDateDebut().plusMonths(24), a.getDateFin());

        // Génération : le mois en cours ne doit pas être facturé deux fois
        FacturationService.Generation g1 = fact.genererFactures(YearMonth.now());
        assertTrue(g1.creees() >= 1);
        FacturationService.Generation g2 = fact.genererFactures(YearMonth.now());
        assertEquals(0, g2.creees());

        Facture f = fact.findFactures().stream()
                .filter(x -> x.getAbonnement().getId() == a.getId()).findFirst().orElseThrow();
        assertEquals(350, f.getMontant(), 0.001);
        assertTrue(f.getNumero().startsWith("FAC-"));

        assertThrows(ValidationException.class,
                () -> fact.enregistrerPaiement(f.getId(), 400, ModePaiement.CARTE, LocalDate.now()), "dépasse le reste");
        fact.enregistrerPaiement(f.getId(), 150, ModePaiement.CARTE, LocalDate.now());
        Facture partial = fact.findFactures().stream().filter(x -> x.getId() == f.getId()).findFirst().orElseThrow();
        assertEquals(StatutFacture.PARTIELLE, partial.getStatut());
        assertEquals(200, partial.getResteAPayer(), 0.001);
        fact.enregistrerPaiement(f.getId(), 200, ModePaiement.ESPECES, LocalDate.now());
        Facture paid = fact.findFactures().stream().filter(x -> x.getId() == f.getId()).findFirst().orElseThrow();
        assertEquals(StatutFacture.PAYEE, paid.getStatut());

        fact.annulerPaiement(paid.getPaiements().get(1));
        Facture back = fact.findFactures().stream().filter(x -> x.getId() == f.getId()).findFirst().orElseThrow();
        assertEquals(StatutFacture.PARTIELLE, back.getStatut());

        assertThrows(ValidationException.class, () -> offres.delete(o), "offre utilisée");
        abos.resilier(a);
        assertThrows(ValidationException.class, () -> abos.suspendre(a));
    }

    @Test
    @Order(5)
    void networkAndTickets() {
        loginAdmin();
        ReseauService reseau = new ReseauService();
        Equipement e = reseau.save(new Equipement(), "Test-Local", TypeEquipement.SERVEUR, "127.0.0.1", "Labo");
        assertThrows(ValidationException.class,
                () -> reseau.save(new Equipement(), "Test-IP", TypeEquipement.SERVEUR, "999.1.1.1", "Labo"));
        Alerte a = reseau.changerEtat(e, EtatEquipement.HORS_LIGNE);
        assertNotNull(a);
        assertEquals(NiveauAlerte.CRITIQUE, a.getNiveau());
        assertNull(reseau.mettreAJourCharge(e, 50));
        ReseauService.TestResult r = reseau.tester(e);
        assertTrue(r.joignable(), "127.0.0.1 doit répondre");
        assertEquals(EtatEquipement.EN_LIGNE, e.getEtat());

        List<Technicien> techs = reseau.findTechniciens();
        assertFalse(techs.isEmpty());
        reseau.assignerAlerte(a, techs.get(0));
        reseau.marquerTraitee(a);

        TicketService tickets = new TicketService();
        Client c = new ClientDao().findAll().get(0);
        Ticket t = tickets.create(c, "Test ticket", "desc", PrioriteTicket.HAUTE);
        assertThrows(ValidationException.class, () -> tickets.demarrer(t), "doit être assigné d'abord");
        tickets.assigner(t, techs.get(0));
        tickets.demarrer(t);
        tickets.cloturer(t);
        assertEquals(StatutTicket.CLOTURE, t.getStatut());
        assertThrows(ValidationException.class, () -> tickets.cloturer(t));
    }

    @Test
    @Order(6)
    void rolePermissionsAndClientScoping() {
        // technicien : pas d'accès à la facturation
        auth.login("technicien@isp.ma", DemoDataSeeder.DEMO_STAFF_PASSWORD);
        assertThrows(AccessDeniedException.class, () -> new FacturationService().findFactures());
        assertThrows(AccessDeniedException.class, () -> new UtilisateurService().findStaff());
        assertFalse(new ReseauService().findEquipements().isEmpty());

        // client : uniquement ses propres données
        auth.login(DemoDataSeeder.DEMO_CLIENT_EMAIL, DemoDataSeeder.DEMO_CLIENT_PASSWORD);
        int me = Session.userId();
        assertTrue(new FacturationService().findFactures().stream()
                .allMatch(f -> f.getAbonnement().getClient().getId() == me));
        assertTrue(new TicketService().findAll().stream().allMatch(t -> t.getClient().getId() == me));
        assertThrows(AccessDeniedException.class, () -> new ClientService().findAll());
        assertThrows(AccessDeniedException.class, () -> new DashboardService().load());
        DashboardService.ClientOverview ov = new DashboardService().loadClient();
        assertEquals(me, ov.client().getId());
        Ticket t = new TicketService().create(null, "Ma connexion", "Lente", PrioriteTicket.NORMALE);
        assertEquals(me, t.getClient().getId());
    }

    @Test
    @Order(7)
    void staffAdministration() {
        loginAdmin();
        UtilisateurService users = new UtilisateurService();
        Utilisateur u = users.create("Tech Test", "tech.test@isp.ma", Role.TECHNICIEN, "Fibre", "secret1");
        assertTrue(u instanceof Technicien);
        Utilisateur updated = users.update(u, "Tech Test", "tech.test@isp.ma", Role.ADMIN, null);
        assertEquals(Role.ADMIN, updated.getRole());
        users.setActif(updated, false);
        assertThrows(ValidationException.class, () -> auth.login("tech.test@isp.ma", "secret1"));
        loginAdmin();
        Utilisateur me = Session.user();
        assertThrows(ValidationException.class, () -> users.delete(me));
        assertThrows(ValidationException.class, () -> users.setActif(me, false));
        users.delete(updated);
        assertFalse(new JournalService().findAll().isEmpty());

        auth.changePassword(AuthService.DEFAULT_ADMIN_PASSWORD, "NewPass1", "NewPass1");
        auth.login(AuthService.DEFAULT_ADMIN_EMAIL, "NewPass1");
        auth.changePassword("NewPass1", AuthService.DEFAULT_ADMIN_PASSWORD, AuthService.DEFAULT_ADMIN_PASSWORD);
    }
}

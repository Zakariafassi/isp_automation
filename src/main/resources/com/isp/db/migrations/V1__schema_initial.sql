-- Schéma de la base ISP Automation System (MySQL 8+ ; compatible H2 en mode MySQL pour les tests)

CREATE TABLE IF NOT EXISTS utilisateurs (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    nom            VARCHAR(120) NOT NULL,
    email          VARCHAR(160) NOT NULL UNIQUE,
    mot_de_passe   VARCHAR(255) NOT NULL,
    role           VARCHAR(30)  NOT NULL,
    specialite     VARCHAR(120),
    actif          BOOLEAN      NOT NULL DEFAULT TRUE,
    date_creation  DATETIME     NOT NULL
);

CREATE TABLE IF NOT EXISTS clients (
    id                INT PRIMARY KEY,
    adresse           VARCHAR(255),
    telephone         VARCHAR(40),
    date_inscription  DATE NOT NULL,
    CONSTRAINT fk_client_utilisateur FOREIGN KEY (id) REFERENCES utilisateurs (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS offres (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    nom             VARCHAR(120)  NOT NULL UNIQUE,
    debit_mbps      INT           NOT NULL,
    prix_mensuel    DECIMAL(10,2) NOT NULL,
    duree_mois      INT           NOT NULL,
    type_connexion  VARCHAR(20)   NOT NULL,
    active          BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS abonnements (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    client_id   INT         NOT NULL,
    offre_id    INT         NOT NULL,
    date_debut  DATE        NOT NULL,
    date_fin    DATE        NOT NULL,
    statut      VARCHAR(20) NOT NULL,
    CONSTRAINT fk_abonnement_client FOREIGN KEY (client_id) REFERENCES clients (id) ON DELETE CASCADE,
    CONSTRAINT fk_abonnement_offre  FOREIGN KEY (offre_id)  REFERENCES offres (id)
);

CREATE TABLE IF NOT EXISTS factures (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    numero         VARCHAR(40)   NOT NULL UNIQUE,
    abonnement_id  INT           NOT NULL,
    periode        VARCHAR(7)    NOT NULL,
    date_emission  DATE          NOT NULL,
    date_echeance  DATE          NOT NULL,
    montant        DECIMAL(10,2) NOT NULL,
    statut         VARCHAR(20)   NOT NULL,
    CONSTRAINT uq_facture_periode UNIQUE (abonnement_id, periode),
    CONSTRAINT fk_facture_abonnement FOREIGN KEY (abonnement_id) REFERENCES abonnements (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS paiements (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    facture_id     INT           NOT NULL,
    montant        DECIMAL(10,2) NOT NULL,
    date_paiement  DATE          NOT NULL,
    mode_paiement  VARCHAR(20)   NOT NULL,
    CONSTRAINT fk_paiement_facture FOREIGN KEY (facture_id) REFERENCES factures (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS equipements (
    id                     INT AUTO_INCREMENT PRIMARY KEY,
    nom                    VARCHAR(120) NOT NULL UNIQUE,
    type                   VARCHAR(20)  NOT NULL,
    adresse_ip             VARCHAR(45)  NOT NULL,
    localisation           VARCHAR(160),
    etat                   VARCHAR(20)  NOT NULL,
    charge_pourcent        INT          NOT NULL DEFAULT 0,
    derniere_verification  DATETIME
);

CREATE TABLE IF NOT EXISTS alertes (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    equipement_id  INT          NOT NULL,
    niveau         VARCHAR(20)  NOT NULL,
    message        VARCHAR(500) NOT NULL,
    date_alerte    DATETIME     NOT NULL,
    traitee        BOOLEAN      NOT NULL DEFAULT FALSE,
    technicien_id  INT,
    CONSTRAINT fk_alerte_equipement FOREIGN KEY (equipement_id) REFERENCES equipements (id) ON DELETE CASCADE,
    CONSTRAINT fk_alerte_technicien FOREIGN KEY (technicien_id) REFERENCES utilisateurs (id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS tickets (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    client_id       INT           NOT NULL,
    technicien_id   INT,
    sujet           VARCHAR(200)  NOT NULL,
    description     VARCHAR(2000),
    priorite        VARCHAR(20)   NOT NULL,
    statut          VARCHAR(20)   NOT NULL,
    date_ouverture  DATETIME      NOT NULL,
    date_cloture    DATETIME,
    CONSTRAINT fk_ticket_client     FOREIGN KEY (client_id)     REFERENCES clients (id) ON DELETE CASCADE,
    CONSTRAINT fk_ticket_technicien FOREIGN KEY (technicien_id) REFERENCES utilisateurs (id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS journal_activite (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    utilisateur_id  INT,
    action          VARCHAR(500) NOT NULL,
    date_action     DATETIME     NOT NULL,
    CONSTRAINT fk_journal_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES utilisateurs (id) ON DELETE SET NULL
);

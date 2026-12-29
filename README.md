# ISP Automation System

Application de bureau (JavaFX 21 + MySQL) pour gérer un fournisseur d'accès à Internet :
clients, offres, abonnements, facturation, paiements, supervision réseau, tickets support,
utilisateurs et journal d'activité, avec des droits par rôle.

## Lancer l'application

Prérequis : un JDK 17 ou plus récent (par exemple celui intégré à IntelliJ) et un serveur MySQL.

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.4\jbr"   # ou votre JDK
.\mvnw.cmd javafx:run
```

Dans IntelliJ : lancez `com.example.isp_automation_system.HelloApplication`.

Au premier lancement, l'écran **Connexion à la base de données MySQL** s'ouvre :

1. Saisissez l'hôte, le port, l'utilisateur et le mot de passe MySQL.
2. Cliquez sur **Tester**, puis sur **Enregistrer et continuer**.

La base `isp_automation` et ses tables sont créées automatiquement. Cochez
« Insérer des données de démonstration » pour remplir la base avec un jeu de démonstration
réaliste (32 clients, 6 mois de factures, des équipements et des tickets).

Les paramètres sont enregistrés dans `%USERPROFILE%\.isp-automation\database.properties`.
Pour les modifier plus tard, ouvrez **Mon profil → Modifier la connexion**.

## Comptes

| Rôle | E-mail | Mot de passe |
|---|---|---|
| Administrateur (créé automatiquement) | admin@isp.ma | Admin@123 |
| Technicien (démo) | technicien@isp.ma | Demo@123 |
| Client (démo) | amine@mail.com | Client@123 |

Changez le mot de passe administrateur après la première connexion.

## Architecture

```
com.isp.model      Domaine métier (règles : facturation sans doublon, alertes de surcharge...)
com.isp.db         Configuration, connexion JDBC, transactions, schema.sql
com.isp.dao        Accès aux données (JDBC)
com.isp.security   Hachage PBKDF2, permissions par rôle, session
com.isp.service    Logique applicative : validation, droits, journalisation
com.isp.ui         Interface JavaFX : coque, composants réutilisables, pages, thèmes clair et sombre
```

## Tests

```powershell
.\mvnw.cmd test
```

Les tests d'intégration exécutent tous les services sur une base H2 en mode MySQL.

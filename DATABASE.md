# Base de données — ISP Automation System

L'application utilise le **serveur MySQL local** déjà installé (par défaut `localhost:3306`, base `isp_automation`).
La couche d'accès est en JDBC (DAO dans `com.isp.dao`), sans ORM.

## Démarrage

À chaque lancement, en arrière-plan (`com.isp.db.DatabaseBootstrap`) :

1. connexion au serveur MySQL et validation ;
2. la base est **utilisée si elle existe**, sinon **créée** (`utf8mb4`) — jamais supprimée ni recréée ;
3. migrations du schéma (`com.isp.db.SchemaMigrator`, table `schema_version`) ;
4. vérification de la présence des tables ;
5. création du compte administrateur initial si aucun utilisateur n'existe.

En cas d'échec, un écran explique la cause : service MySQL arrêté (avec détection du service Windows,
bouton « Démarrer le service » via UAC et commande `net start`), identifiants refusés, droits insuffisants,
schéma plus récent que l'application, tables manquantes.

## Identifiants (jamais dans le code source)

Ordre de priorité (le dernier l'emporte) :

| Source | Exemple |
|---|---|
| Valeurs par défaut | `localhost`, `3306`, `isp_automation`, `root`, mot de passe vide |
| Fichier `%USERPROFILE%\.isp-automation\database.properties` | `db.user=isp_app` / `db.password=...` |
| Variables d'environnement | `ISP_DB_HOST`, `ISP_DB_PORT`, `ISP_DB_NAME`, `ISP_DB_USER`, `ISP_DB_PASSWORD`, `ISP_DB_URL` |
| Propriétés système JVM | `-Disp.db.user=...`, `-Disp.db.password=...` ; `-Disp.db.config=chemin` pour un autre fichier |

Le fichier est écrit uniquement par l'écran « Paramètres avancés », après un test de connexion réussi,
avec des droits limités au compte Windows courant. Une valeur fournie par l'environnement n'est jamais
recopiée dans le fichier.

Compte MySQL dédié recommandé :

```sql
CREATE USER 'isp_app'@'localhost' IDENTIFIED BY 'mot-de-passe-fort';
GRANT ALL PRIVILEGES ON isp_automation.* TO 'isp_app'@'localhost';
```

## Paramètres avancés

- **Premier lancement / connexion impossible** : bouton « Paramètres avancés » de l'écran d'erreur.

## Faire évoluer le schéma

1. Créer `src/main/resources/com/isp/db/migrations/V2__description.sql` (instructions ré-exécutables de préférence).
2. L'ajouter à `SchemaMigrator.MIGRATIONS`.
3. Ne jamais modifier une migration déjà livrée.

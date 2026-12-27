# Architecture

Architecture de la plateforme. Tous les éléments décrits sont **existants** (dans le dépôt) ; un numéro `T-nnn` renvoie à la [fiche de tâche](taches/README.md) correspondante. Les besoins et les règles de gestion (RG) viennent du [cahier des charges fonctionnel](cahier-des-charges-fonctionnel.md).

## Vue d'ensemble

```mermaid
flowchart LR
    U[Navigateur]
    F["Frontend Next.js<br/>:3000"]
    A["API Spring Boot<br/>:8080"]
    M[("MongoDB 7<br/>:27017")]

    U -->|pages| F
    U -->|"requêtes JSON + cookie JWT"| A
    A -->|"Spring Data / MongoTemplate"| M
```

Les trois services sont décrits dans `docker-compose.yml` ; `mongo-replica-init` initialise le replica set au démarrage et Mongo Express s'ajoute avec le profil `dev`. L'API reçoit `MONGODB_URI` et `JWT_SECRET`, le frontend `NEXT_PUBLIC_API_URL`.

**Existant** : la stack Docker, la route `/actuator/health`, l'initialisation de la base et son jeu de données, l'authentification, l'API métier (comptes, formations, étudiants, formateurs, inscriptions, notes, statistiques) et les pages du frontend.

## Backend (`backend/src/main/java/fr/iris/formation/`)

Organisation par fonctionnalité pour les controllers, services et DTO. Les documents MongoDB et les repositories sont communs.

```
fr.iris.formation
├── BackendApplication.java
├── config/                   SecurityConfig (T-010), CorsConfig (T-024)
├── security/                 JWT, filtre, utilisateur courant (T-010), InputSanitizer (T-024)
├── common/                   erreurs métier, format d'erreur, gestion des exceptions (T-006)
├── domain/                   Utilisateur, Etudiant, Formateur, Formation,
│                             Inscription, enums (T-008)
├── repository/               un repository par collection (T-008)
├── auth/                     inscription, connexion, déconnexion, session (T-010)
├── compte/                   liste des comptes et changement de statut
├── formation/                controller, service, DTO (T-012)
├── etudiant/                 controller, service, DTO (T-013)
├── formateur/                controller, service, DTO (T-014)
├── inscription/              inscriptions (T-017), NoteController et NoteService (T-018)
└── stats/                    pipelines d'agrégation (T-020)
```

Les tests sont sous `backend/src/test/java/fr/iris/formation/` : `BackendApplicationTests.java` à la racine, puis `common/`, `compte/`, `etudiant/`, `formateur/`, `formation/`, `inscription/`, `repository/`, `security/` et `stats/`, comme dans le code, et `rules/` en plus (suppressions contrôlées). L'authentification est testée dans `security/`.

### Couches

```mermaid
flowchart LR
    C["Controller<br/>HTTP, DTO, validation"] --> S["Service<br/>règles de gestion, droits"]
    S --> R["Repository / MongoTemplate<br/>accès aux données"]
    R --> M[("MongoDB")]
```

- **Controller** : reçoit et renvoie des DTO validés (Bean Validation), jamais les documents MongoDB. Pas de règle métier.
- **Service** : applique les règles de gestion et vérifie les droits sur la ressource.
- **Repository** : accès aux collections ; les agrégations passent par `MongoTemplate`.

### Où vivent les règles de gestion

Dans les **services**. Le frontend peut anticiper une saisie invalide, mais il ne protège rien. Les index MongoDB ou la validation des DTO servent de seconde barrière.

| Règle | Service | Seconde barrière |
| --- | --- | --- |
| Email unique (RG-01, RG-02, RG-11) | `auth`, `etudiant`, `formateur` | index uniques sur `email` (existants) |
| Une inscription par étudiant et formation (RG-03, RG-19) | `inscription` | index unique composé (existant) |
| Capacité maximale (RG-04, RG-16) | `inscription`, `formation` | aucune par index : le service gère les demandes simultanées dans une transaction |
| Note entre 0 et 20 (RG-05) | `inscription` (`NoteService`) | validation du DTO |
| Droits sur les notes (RG-06, RG-07, RG-22) | `inscription` | rôles contrôlés par Spring Security |
| Suppression contrôlée (RG-08, RG-09, RG-20, RG-21) | `formation`, `etudiant`, `formateur` (T-019) | aucune |

## Authentification (T-010 et T-011)

L'API ouvre les routes de santé et les routes publiques d'authentification ;
les autres requêtes exigent une session. Le frontend fournit les pages `/login`
et `/register`.

```mermaid
sequenceDiagram
    participant N as Navigateur
    participant A as API
    participant M as MongoDB

    N->>A: GET /auth/csrf
    A-->>N: jeton CSRF + cookie de protection
    N->>A: POST /auth/login (identifiants + jeton CSRF)
    A->>M: recherche dans utilisateurs
    A->>A: vérifie le hachage BCrypt et le statut du compte
    A-->>N: 200 + Set-Cookie JWT (httpOnly, SameSite)
    N->>A: requête avec le cookie (credentials: include)
    A->>A: valide le JWT, contrôle le rôle et la ressource
    A-->>N: 200, ou 401 (sans session), ou 403 (droits insuffisants)
    N->>A: déconnexion
    A-->>N: cookie expiré
```

- Rôles : `ADMIN`, `FORMATEUR`, `ETUDIANT`.
- Le JWT est dans un cookie `httpOnly` : le JavaScript du navigateur ne le lit pas.
- Le secret de signature vient de `JWT_SECRET`, jamais du code.
- Un compte `INACTIF` ne peut pas se connecter (RG-28).
- L'inscription crée le compte et le profil étudiant dans une transaction
  MongoDB, sur un replica set à un seul membre.
- Les requêtes modifiant les données nécessitent un jeton CSRF ; le client le
  renouvelle après connexion ou déconnexion.
- Côté frontend, `proxy.ts` redirige vers `/login` sans session. C'est du confort de navigation : l'autorisation réelle reste dans l'API.

Le backend autorise uniquement l'origine configurée par `FRONTEND_ORIGIN`
(`http://localhost:3000` par défaut), avec les credentials nécessaires aux
cookies de session. Sur `localhost`, le cookie est partagé entre les ports ;
ce ne serait pas le cas avec deux domaines différents. Les détails de session
sont dans le [contrat d'API](api-contract.md#session-csrf-et-cors).

## Frontend (`frontend/src/`)

```
src/
├── app/
│   ├── layout.tsx, page.tsx, globals.css
│   ├── login/                              T-011
│   ├── register/                           création d'un compte étudiant
│   ├── formations/                         T-015
│   ├── etudiants/, formateurs/             T-016
│   ├── inscriptions/, mes-notes/           T-021
│   └── dashboard/                          T-022
├── components/
│   ├── ui/                                 T-007, T-025
│   ├── layout/                             NavBar.tsx, navigation.ts : navigation par rôle (T-025)
│   ├── formations/, personnes/             T-015, T-016
│   ├── inscriptions/                       T-021
│   ├── dashboard/                          T-022
│   └── charts/                             T-022
├── lib/
│   ├── api.ts                              client HTTP (T-007)
│   ├── types.ts                            types communs (erreur, pagination) et types des DTO
│   └── session.tsx                         session et rôle (T-011)
└── proxy.ts                                protection des routes (T-011)
```

Les appels à l'API passent par `lib/api.ts`.

## Base de données (`db/`)

| Chemin | Rôle | État |
| --- | --- | --- |
| `db/init/` | Crée l'utilisateur applicatif, les collections et les index. Exécuté seulement sur un volume vide. | existant |
| `db/init-replica.js` | Initialise le replica set `rs0`, nécessaire aux transactions. | existant |
| `db/seed/` | Jeu de données de démonstration fictif, chargé par `make seed` | existant (T-009) |
| `db/queries/` | Comparaisons `explain` (`explain.js`, T-023) et démonstration des opérateurs CRUD (`crud-operators.js`) | existant |

Collections : `utilisateurs`, `etudiants`, `formateurs`, `formations`, `inscriptions`.

Le modèle de données (champs, types, références ou imbrication, index) est défini par la tâche [T-002](taches/T-002-mongo-data-model.md), dans [`docs/modele-donnees.md`](modele-donnees.md). Ce document ne le fige pas.

## Tests

| Niveau | Emplacement |
| --- | --- |
| Unitaires et intégration (JUnit) | `backend/src/test/java/` |
| Bout en bout (Playwright) | `e2e/tests/` (scénarios par domaine et test de fumée), `e2e/tests/regles/` (règles de gestion), `e2e/pages/` (page objects) |

Les commandes sont dans le [README](../README.md#tests).

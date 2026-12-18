# Architecture

Architecture cible de la plateforme. Chaque élément est marqué **existant** (dans le dépôt) ou **prévu** (à réaliser par la [fiche de tâche](taches/README.md) indiquée). Les besoins et les règles de gestion (RG) viennent du [cahier des charges fonctionnel](cahier-des-charges-fonctionnel.md).

## Vue d'ensemble

```mermaid
flowchart LR
    U[Navigateur]
    F["Frontend Next.js<br/>:3000"]
    A["API Spring Boot<br/>:8080"]
    M[("MongoDB 7<br/>:27017")]

    U -->|pages| F
    U -->|"requêtes JSON + cookie JWT (prévu)"| A
    A -->|"Spring Data / MongoTemplate"| M
```

Les trois services sont décrits dans `docker-compose.yml` ; Mongo Express s'ajoute avec le profil `dev`. L'API reçoit `MONGODB_URI` et `JWT_SECRET`, le frontend `NEXT_PUBLIC_API_URL`.

**Existant** : la stack Docker, la route `/actuator/health`, la page d'accueil du frontend et l'initialisation de la base. Tout le métier reste à développer.

## Backend (`backend/src/main/java/fr/iris/formation/`)

Organisation par fonctionnalité pour les controllers, services et DTO. Les documents MongoDB et les repositories sont communs.

```
fr.iris.formation
├── BackendApplication.java   existant
├── config/                   SecurityConfig (existant, minimal), CorsConfig (T-024)
├── security/                 JWT, filtre, rôles (T-010), InputSanitizer (T-024)
├── common/                   erreurs métier, format d'erreur, validation (T-006)
├── domain/                   Utilisateur, Etudiant, Formateur, Formation,
│                             Inscription, enums (T-008)
├── repository/               un repository par collection (T-008)
├── auth/                     connexion, déconnexion, comptes (T-010)
├── formation/                controller, service, DTO (T-012)
├── etudiant/                 controller, service, DTO (T-013)
├── formateur/                controller, service, DTO (T-014)
├── inscription/              inscriptions (T-017), NoteController et NoteService (T-018)
└── stats/                    pipelines d'agrégation (T-020)
```

Seuls `BackendApplication.java` et `config/SecurityConfig.java` existent aujourd'hui. Les tests suivent la même arborescence sous `backend/src/test/java/fr/iris/formation/`, avec en plus `rules/` (T-026) et `deletion/` (T-019).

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
| Capacité maximale (RG-04, RG-16) | `inscription` | aucune par index : le service doit gérer les demandes simultanées |
| Note entre 0 et 20 (RG-05) | `inscription` (`NoteService`) | validation du DTO |
| Droits sur les notes (RG-06, RG-07, RG-22) | `inscription` | rôles contrôlés par Spring Security |
| Suppression contrôlée (RG-08, RG-09, RG-20, RG-21) | `formation`, `etudiant`, `formateur` (T-019) | aucune |

## Authentification (T-010 et T-011)

L'API ouvre les routes de santé et les routes publiques d'authentification ;
les autres requêtes exigent une session. Le frontend reste à réaliser en T-011.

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
│   ├── layout.tsx, page.tsx, globals.css   existants
│   ├── login/                              T-011
│   ├── formations/                         T-015
│   ├── etudiants/, formateurs/             T-016
│   ├── inscriptions/, mes-notes/           T-021
│   └── dashboard/                          T-022
├── components/
│   ├── ui/                                 T-007, T-025
│   ├── layout/                             navigation par rôle (T-025)
│   ├── formations/, personnes/             T-015, T-016
│   ├── inscriptions/                       T-021
│   └── charts/                             T-022
├── lib/
│   ├── api.ts                              client HTTP (T-007)
│   ├── types.ts                            types communs : erreur, pagination (T-007) ; types des DTO ajoutés par T-011, T-015, T-016, T-021, T-022
│   └── session.tsx                         session et rôle (T-011)
└── proxy.ts                                protection des routes (T-011)
```

Seul `app/` existe aujourd'hui. Les appels à l'API passent par `lib/api.ts`.

## Base de données (`db/`)

| Dossier | Rôle | État |
| --- | --- | --- |
| `db/init/` | Crée l'utilisateur applicatif, les collections et les index. Exécuté seulement sur un volume vide. | existant |
| `db/seed/` | Jeu de données de démonstration fictif et `make seed` | prévu (T-009) |
| `db/queries/` | Requêtes et comparaisons `explain` | prévu (T-023) |

Collections : `utilisateurs`, `etudiants`, `formateurs`, `formations`, `inscriptions`.

Le modèle de données (champs, types, références ou imbrication, index) est défini par la tâche [T-002](taches/T-002-mongo-data-model.md), dans `docs/modele-donnees.md` (prévu). Ce document ne le fige pas.

## Tests

| Niveau | Emplacement |
| --- | --- |
| Unitaires et intégration (JUnit) | `backend/src/test/java/` |
| Bout en bout (Playwright) | `e2e/tests/` (existant : un test de fumée), `e2e/pages/` (prévu, T-027) |

Les commandes sont dans le [README](../README.md#tests).

# 4. Architecture et choix des technologies

## Vue d'ensemble

L'application suit une architecture en trois parties, décrite dans
`docker-compose.yml` :

```mermaid
flowchart LR
    U[Navigateur]
    F["Frontend Next.js<br/>port 3000"]
    A["API Spring Boot<br/>port 8080"]
    M[("MongoDB 7<br/>replica set rs0")]

    U -->|pages| F
    U -->|"JSON, cookie de session, jeton CSRF"| A
    A -->|"Spring Data, MongoTemplate"| M
```

Next.js sert les pages, puis le navigateur appelle directement l'API en JSON.
Le frontend n'accède jamais à MongoDB. Cette séparation donne un seul endroit où
appliquer les droits et les règles de gestion : l'API.

## Choix des technologies

| Technologie | Version | Raison du choix |
| --- | --- | --- |
| MongoDB | 7 | Imposé par le sujet ; transactions et agrégations utilisées par le projet |
| Java, Spring Boot | 21, 4.2 | Sécurité, validation et accès à MongoDB intégrés |
| Next.js, React | 16.5, 19.3 | Routage par dossiers, composants réutilisables, contrôle avant affichage |
| TypeScript, Tailwind CSS | 5, 4.3 | Types vérifiés à la compilation ; styles cohérents et adaptatifs |

### Pourquoi Spring Boot

Le sujet autorise plusieurs langages. Spring Boot répond aux trois besoins les
plus délicats du projet avec des modules prévus pour fonctionner ensemble
(`backend/pom.xml`) :

- **Spring Security** gère le hachage des mots de passe, le CSRF, les en-têtes
  et les droits par méthode. Réécrire ces mécanismes serait risqué.
- **Spring Data MongoDB** fournit des repositories pour les accès simples et
  `MongoTemplate` pour les agrégations et les mises à jour atomiques. Il prend
  aussi en charge les transactions avec `@Transactional`.
- **Bean Validation** déclare les contraintes directement sur les DTO.

### Pourquoi Next.js

Next.js associe une URL à chaque dossier de `frontend/src/app`, ce qui rend la
structure lisible. `frontend/src/proxy.ts` s'exécute avant l'affichage et
redirige vers `/login` un visiteur sans cookie de session. Enfin, la sortie
`standalone` de `next.config.ts` permet une image Docker réduite.

Les données métier sont chargées dans le navigateur, et non pendant le rendu
serveur : elles dépendent de la session, et l'API reste ainsi le seul point de
contrôle.

### Pourquoi un JWT dans un cookie `HttpOnly`

| Solution | Avantage | Inconvénient |
| --- | --- | --- |
| Session en mémoire du serveur | Révocation immédiate | État à conserver ou à partager entre serveurs |
| JWT dans `localStorage` | Pas d'envoi automatique, donc pas de CSRF | Lisible par tout script injecté : une faille XSS suffit à voler la session |
| **JWT en cookie `HttpOnly`** | Invisible pour JavaScript, aucun état de session côté serveur | Envoyé automatiquement : une protection CSRF est nécessaire |

L'équipe a retenu la troisième solution et y a ajouté un jeton CSRF. Le risque
restant est ainsi traité par un mécanisme éprouvé de Spring Security, alors
qu'un jeton volé dans `localStorage` serait utilisable depuis n'importe quelle
machine. Le fonctionnement est détaillé dans la [section 8](./08-securite.md).

## Organisation du backend

Le code de `backend/src/main/java/fr/iris/formation` est organisé par
fonctionnalité :

- `auth` et `compte` : connexion, création de compte, gestion des statuts ;
- `etudiant`, `formateur`, `formation`, `inscription` (avec les notes) et
  `stats` : contrôleur, service et DTO de chaque domaine ;
- `domain` et `repository` : documents MongoDB et accès aux collections ;
- `security`, `config` et `common` : session, règles d'accès, CORS et erreurs.

Chaque requête traverse les mêmes couches : filtres de sécurité (CSRF, session),
contrôleur (rôle, validation du DTO), service (règles de gestion), puis
repository ou `MongoTemplate`.

L'API ne renvoie pas les documents MongoDB, mais des DTO comme
`EtudiantResponse`. Le hachage du mot de passe ne peut donc pas être exposé par
erreur.

Toutes les erreurs ont le même format JSON (`common/ApiError.java`), avec un code
stable et, si besoin, un message par champ. Le frontend peut ainsi afficher
l'erreur à côté du champ concerné.

### Transactions et demandes simultanées

Une transaction seule ne suffit pas à garantir la capacité : deux transactions
qui insèrent des documents différents n'entrent pas en conflit.
`InscriptionService` incrémente donc d'abord un compteur technique sur la
formation. Deux demandes simultanées écrivent alors le même document, et MongoDB
détecte le conflit. La demande perdante reçoit une réponse `409`. Le test
`concurrentRequestsCannotExceedTheLastPlace` vérifie ce cas.

Les transactions exigent un replica set. Le service `mongo-replica-init` de
Docker Compose en initialise un à un seul membre. Le modèle est présenté dans la
[section 3](./03-modelisation.md).

## Organisation du frontend

Dans `frontend/src`, `app/` contient une page par URL et `components/` les
composants, classés par domaine ou communs (`ui`, `layout`, `charts`).
`lib/api.ts` est le client HTTP unique, qui gère les cookies, le jeton CSRF et
les erreurs. `lib/session.tsx` fournit la session courante, obtenue par
`GET /auth/me`.

## Déploiement et qualité

Docker Compose démarre les services dans l'ordre, grâce à des contrôles de
santé : MongoDB, le replica set, l'API, puis le frontend. Deux modes existent :

- **développement** : `docker-compose.override.yml` monte les sources dans les
  conteneurs ;
- **proche de la production** : les images sont construites en plusieurs étapes
  et s'exécutent avec un utilisateur non administrateur.

À chaque pull request, la CI lance les tests du backend avec un vrai MongoDB,
le lint et la compilation du frontend, puis les tests Playwright sur la stack
démarrée. Une partie de ces scénarios simule les réponses de l'API.

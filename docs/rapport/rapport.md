# Rapport de projet : gestion de formations avec MongoDB

**Application web de gestion des étudiants, des formateurs, des formations et des
inscriptions**

| | |
| --- | --- |
| Formation | Master 1 |
| Matière | MongoDB |
| Auteurs | KADJI YI TAGOUO Borman Junior Koddy, MONGUE TEUKEU Leo, MBOUDOU Adalbert |
| Date | Décembre 2026 |
| Dépôt | <https://github.com/koddyb/projet-studentp> |

## Sommaire

- [1. Présentation du projet](#1-présentation-du-projet)
- [2. Cahier des charges fonctionnel](#2-cahier-des-charges-fonctionnel)
- [3. Modélisation des données](#3-modélisation-des-données)
- [4. Architecture et choix des technologies](#4-architecture-et-choix-des-technologies)
- [5. Présentation des principales fonctionnalités](#5-présentation-des-principales-fonctionnalités)
- [6. Pipelines d'agrégation](#6-pipelines-dagrégation)
- [7. Index MongoDB et mesure des plans](#7-index-mongodb-et-mesure-des-plans)
- [8. Sécurité de l'application](#8-sécurité-de-lapplication)
- [9. Travail en équipe et utilisation de Git](#9-travail-en-équipe-et-utilisation-de-git)
- [10. Difficultés rencontrées et solutions apportées](#10-difficultés-rencontrées-et-solutions-apportées)
- [11. Tests réalisés](#11-tests-réalisés)
- [12. Conclusion et perspectives](#12-conclusion-et-perspectives)

## 1. Présentation du projet

### Contexte

Une école souhaite gérer sur une même plateforme web ses étudiants, ses
formateurs, ses formations et les inscriptions. Le TP précédent se limitait à
des opérations sur MongoDB et à une première exploitation en PHP. Le projet
demande d'aller plus loin : une application complète et sécurisée, utilisable
par plusieurs catégories d'utilisateurs.

MongoDB est imposé ; le langage et le framework sont libres, après validation de
l'enseignant. Le projet est réalisé par trois étudiants, avec des données
uniquement fictives.

### Analyse des besoins

Trois profils utilisent la plateforme, avec des attentes différentes :

| Profil | Besoin principal | Ce que cela impose |
| --- | --- | --- |
| Administrateur | Tenir à jour les comptes, les profils et le catalogue, décider des inscriptions, suivre l'activité | Accès complet, statistiques globales, suppressions contrôlées |
| Formateur | Connaître ses inscrits et les noter | Inscriptions et notes limitées aux formations dont il est responsable |
| Étudiant | Trouver une formation, s'y inscrire, suivre ses résultats | Accès limité à ses propres inscriptions et notes |

L'analyse du sujet fait ressortir quatre difficultés, qui ont orienté la
conception :

1. **Des droits qui dépendent de la donnée, pas seulement du rôle.** Deux
   formateurs ont le même rôle, mais chacun ne note que ses propres étudiants.
2. **Une capacité à respecter même en cas de demandes simultanées.** Deux
   étudiants peuvent demander la dernière place au même instant. Compter les
   inscrits puis insérer, sans protection, laisserait passer les deux demandes.
3. **Un historique à conserver.** Une note ou une inscription en cours ne doit
   pas disparaître avec la suppression d'un étudiant ou d'une formation. La
   suppression est donc refusée dans ces cas, et la désactivation d'un compte
   sert d'alternative.
4. **Des relations dans une base sans clé étrangère.** MongoDB ne vérifie pas
   les références entre collections. Ce contrôle revient à l'application, aidée
   par des index uniques.

### Objectifs retenus

- Couvrir tous les modules obligatoires du sujet.
- Placer les règles de gestion et les droits dans l'API, pour qu'ils
  s'appliquent quel que soit le client.
- Fournir une installation reproductible, avec Docker Compose et un script de
  peuplement (`db/seed/seed.js`).
- Vérifier les règles par des tests automatisés, exécutés à chaque pull request
  (`.github/workflows/ci.yml`).

Parmi les bonus proposés par le sujet, le projet comprend une API REST, une
exécution sous Docker et des tests automatisés. Les autres sont hors périmètre.

Le besoin est détaillé dans le [cahier des charges](#2-cahier-des-charges-fonctionnel)
et les choix techniques dans l'[architecture](#4-architecture-et-choix-des-technologies).

## 2. Cahier des charges fonctionnel

Cette section résume le
[cahier des charges complet](../cahier-des-charges-fonctionnel.md), qui énonce
32 règles de gestion numérotées RG-01 à RG-32. Le diagramme des cas
d'utilisation se trouve dans [cas-utilisation.md](../cas-utilisation.md).

### Acteurs et droits

Le tableau suivant correspond aux droits appliqués par les contrôleurs et les
services de l'API.

| Action | Administrateur | Formateur | Étudiant |
| --- | --- | --- | --- |
| Créer son propre compte | – | – | Oui, sans être connecté |
| Lister et désactiver les comptes | Oui, sauf désactiver le sien | – | – |
| Gérer les étudiants et les formateurs | Oui | Lit son propre profil | Lit son propre profil |
| Consulter les formations | Toutes | Toutes | Liste : statut `OUVERTE` seulement. Détail : aussi celles où il a une inscription active ou notée |
| Créer, modifier, supprimer une formation | Oui | – | – |
| Demander une inscription | Pour tout étudiant | – | Pour lui-même |
| Valider ou refuser une inscription | Oui | – | – |
| Annuler une inscription sans note | Oui | – | La sienne, avant le début |
| Consulter les inscriptions | Toutes | Celles de ses formations | Les siennes |
| Saisir ou corriger une note | Oui | Dans ses formations | – |
| Consulter les statistiques | Globales | De ses formations | Ses notes et sa moyenne |

### Modules fonctionnels

- **Comptes** : création d'un compte étudiant, connexion, déconnexion, rôles,
  activation et désactivation.
- **Étudiants, formateurs et formations** : ajout, consultation, modification,
  suppression contrôlée, recherche, filtres et tri.
- **Inscriptions et notes** : demande, validation, refus, annulation, saisie et
  correction des notes, moyenne.
- **Tableau de bord** : totaux, répartitions, moyennes et classements, dont une
  partie en graphiques ([section 6](#6-pipelines-dagrégation)).

### Cycle de vie d'une inscription

L'inscription est l'objet qui porte le plus de règles. Son statut évolue ainsi :

```mermaid
stateDiagram-v2
    [*] --> EN_ATTENTE : demande
    EN_ATTENTE --> CONFIRMEE : validation (administrateur)
    EN_ATTENTE --> ANNULEE : refus ou annulation
    CONFIRMEE --> ANNULEE : annulation, si aucune note
    ANNULEE --> EN_ATTENTE : nouvelle demande, s'il reste une place
```

Une annulation ne supprime pas le document : l'historique est conservé, et une
nouvelle demande réactive la même inscription. Une demande en attente occupe
déjà une place, pour ne pas promettre plus de places que la capacité.

Quand une formation passe à `ANNULEE`, ses inscriptions sans note sont annulées ;
quand elle passe à `TERMINEE`, seules les demandes en attente le sont. Lors d'une
suppression autorisée, les inscriptions annulées sans note sont purgées (RG-21).

### Principales règles de gestion

| Règle du sujet | Précision apportée par l'équipe | RG |
| --- | --- | --- |
| Email unique | Unique parmi tous les comptes, quel que soit le rôle | RG-01, 02, 11 |
| Pas de double inscription | Une nouvelle demande après annulation réactive l'inscription existante | RG-03, 19 |
| Pas de dépassement de capacité | Les inscriptions en attente et confirmées comptent | RG-04, 16 |
| Note entre 0 et 20 | Seule une inscription confirmée peut être notée | RG-05, 27 |
| Un étudiant ne voit que ses notes | Vaut aussi pour les inscriptions, qui portent la note | RG-06 |
| Un formateur note ses étudiants | L'administrateur peut aussi saisir et corriger | RG-07, 22 |
| Suppression réservée à l'administrateur | Refusée s'il existe une inscription en attente, confirmée ou notée ; pour un formateur, refusée si une formation lui est rattachée | RG-08, 20 |

Le document [tests-regles.md](../tests-regles.md) relie les règles essentielles
aux tests JUnit qui les vérifient.

### Exigences non fonctionnelles

L'interface doit être claire et adaptée aux petits écrans, avec des messages de
confirmation et d'erreur. La sécurité est traitée dans la
[section 8](#8-sécurité-de-lapplication) et les index dans la [section 7](#7-index-mongodb-et-mesure-des-plans).
Un script rejouable crée au moins 100 étudiants, 20 formateurs, 30 formations et
200 inscriptions.

### Écarts entre l'API et l'interface

L'API couvre toutes les actions du tableau des droits. Certaines n'ont pas
encore d'écran dans `frontend/src` et passent uniquement par l'API :

- lister les comptes, en désactiver ou en réactiver un ;
- supprimer un étudiant ou un formateur ;
- consulter les formations d'un formateur choisi, ou son propre profil ;
- filtrer les inscriptions par étudiant ou par formation ;
- pour l'administrateur : inscrire un étudiant, annuler une inscription, saisir
  une note, consulter le relevé d'un étudiant (ses notes et sa moyenne).

Ces écrans constituent une évolution directe, sans changement de l'API.

## 3. Modélisation des données

### Choix des collections

Le modèle utilise les cinq collections MongoDB `utilisateurs`, `etudiants`,
`formateurs`, `formations` et `inscriptions`. Les comptes et les profils
étudiant/formateur sont séparés : les données d'authentification restent dans
`utilisateurs`, tandis que les champs métier sont rangés dans leur collection
spécifique. Le profil partage l'`_id` du compte. Cette convention permet de
retrouver un profil depuis son compte sans recopier l'identifiant et respecte
les collections et index uniques prévus dans `db/init/01-init.js`.

Le statut et la date de création sont conservés dans le compte, qui fait
autorité. L'adresse e-mail est également portée par le profil pour permettre
les recherches et satisfaire les index propres à `etudiants` et `formateurs` ;
les services maintiennent sa cohérence avec celle du compte dans une
transaction. Le champ `motDePasseHash` n'est jamais inclus dans les DTO et la
méthode `toString` de `Utilisateur` l'omet aussi.

Les relations à cardinalité variable sont modélisées par des références BSON
`ObjectId`, pas par des sous-documents :

| Relation | Référence conservée | Justification |
| --- | --- | --- |
| Formateur → formations | `formations.formateurId` | Une formation a un responsable ; les formations sont recherchées et filtrées indépendamment. |
| Étudiant → inscriptions | `inscriptions.etudiantId` | Les inscriptions et les notes ont leur propre cycle de vie et sont interrogées par étudiant. |
| Formation → inscriptions | `inscriptions.formationId` | La capacité, les listes et les statistiques portent sur les inscriptions d'une formation. |

Cette structure évite de faire grossir un document avec les inscriptions et
facilite les requêtes des deux côtés d'une relation. MongoDB ne garantit pas de
clé étrangère : les services contrôlent les références et les règles métier.

### Documents et types

Les identifiants sont des `ObjectId`, les dates des instants UTC et les prix et
notes des `Decimal128`. Les documents Java correspondants sont définis par
`domain/Utilisateur.java`, `Etudiant.java`, `Formateur.java`, `Formation.java`
et `Inscription.java`. Par exemple, une formation conserve
`titre`, `description`, `categorie`, `niveau`, `prix`, `dureeHeures`, `capaciteMax`,
`formateurId`, `dateDebut`, `dateFin` et `statut`. Une inscription conserve
`etudiantId`, `formationId`, `dateInscription`, `statut` et une note optionnelle.
Les conversions en DTO exposent les identifiants sous forme de chaînes et ne
révèlent aucune donnée d'authentification.

Voici deux documents aux valeurs fictives. L'inscription référence la formation
par son `_id` ; son champ `note` est absent tant qu'aucune note n'est saisie.
Les champs techniques `_class`, ajouté par Spring Data, et
`_inscriptionRevision`, décrit plus bas, sont omis :

```javascript
// formations
{
  _id: ObjectId("0000000000000000000000f1"),
  titre: "MongoDB en pratique",
  description: "Modélisation, agrégations et index.",
  categorie: "Data",
  niveau: "M1",
  prix: Decimal128("450.00"),
  dureeHeures: 21,
  capaciteMax: 12,
  formateurId: ObjectId("0000000000000000000000b1"),
  dateDebut: ISODate("2027-03-01T08:00:00Z"),
  dateFin: ISODate("2027-03-05T16:00:00Z"),
  statut: "OUVERTE"
}

// inscriptions
{
  _id: ObjectId("0000000000000000000000c1"),
  etudiantId: ObjectId("0000000000000000000000a1"),
  formationId: ObjectId("0000000000000000000000f1"),
  dateInscription: ISODate("2027-02-10T09:30:00Z"),
  statut: "CONFIRMEE",
  note: Decimal128("14.50")
}
```

Les index sont déclarés dans `db/init/01-init.js` et reflétés par les
annotations des documents : e-mails uniques, recherche par catégorie et par
formateur, recherche d'inscriptions par formation, et unicité de la paire
étudiant/formation. L'index composé `{ etudiantId: 1, formationId: 1 }` empêche
les inscriptions en doublon et permet également les recherches par le préfixe
`etudiantId`.

### Intégrité et concurrence

La création ou la mise à jour d'un compte et de son profil utilise une
transaction pour maintenir les champs dupliqués cohérents. Les opérations
d'inscription sont transactionnelles sur un replica set. Pour éviter qu'une
lecture de capacité soit suivie d'écritures concurrentes incohérentes, le
service incrémente `_inscriptionRevision` sur la formation avant de compter les
inscriptions actives ; les transitions d'inscription et les opérations
concernées sur les formations écrivent également dans la transaction.
Une demande et une validation incrémentent aussi ce champ sur le profil et le
compte de l'étudiant. Ce champ technique n'est pas exposé dans les réponses API.
Le raisonnement est présenté dans la [section 4](#4-architecture-et-choix-des-technologies).

MongoDB n'offre pas de suppression en cascade : les services la remplacent dans
une transaction. `EtudiantService.delete` et `FormationService.delete` cherchent
d'abord une inscription non annulée ou notée, qui bloque la suppression avec une
réponse `409`. Sinon, ils purgent les inscriptions restantes, annulées et sans
note, avant de supprimer le document. Pour une formation, la purge équivaut à :

```javascript
db.inscriptions.deleteMany({ formationId: id, statut: "ANNULEE", note: null })
```

`FormateurService.delete` refuse la suppression tant qu'une formation référence
le formateur. Les suppressions d'un étudiant et d'un formateur retirent le profil
et le compte ensemble. Les règles correspondantes sont dans la
[section 2](#2-cahier-des-charges-fonctionnel).

### Requêtes implémentées

La liste des formations dépend du rôle. `FormationService.listVisibleTo` impose le
statut `OUVERTE` à un étudiant et laisse l'administrateur et le formateur voir
tous les statuts. La requête elle-même est construite dans `listForFormateur`,
qui sert aussi à la liste des formations d'un formateur donné. La recherche
utilisateur est traitée comme texte littéral par `Pattern.quote`, puis appliquée
au titre ou à la description ; les filtres catégorie, niveau, statut et
formateur s'ajoutent à la même requête MongoDB. Le total est calculé avec
`mongo.count`, puis le résultat est trié, paginé et converti en DTO avec
`mongo.find`.

La liste des étudiants dans `EtudiantService.list` joint le compte au profil
par `_id` (`$lookup` puis `$unwind`), garde les comptes de rôle `ETUDIANT` et
applique ensuite recherche littérale, niveau et statut. Le tri, le décalage et
la limite sont appliqués après le calcul du nombre de résultats.

Les opérateurs `$lt`, `$lte`, `$gt`, `updateOne`, `updateMany`, `deleteOne` et
`deleteMany` demandés par le sujet sont illustrés par
[`db/queries/crud-operators.js`](../../db/queries/crud-operators.js). Le script
travaille dans une collection temporaire qu'il crée puis supprime, sans toucher
aux collections métier.

Ces choix et les index sont détaillés dans le
[modèle de données](../modele-donnees.md) et dans la section
[Index et plans d'exécution](#7-index-mongodb-et-mesure-des-plans).

## 4. Architecture et choix des technologies

### Vue d'ensemble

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

### Choix des technologies

| Technologie | Version | Raison du choix |
| --- | --- | --- |
| MongoDB | 7 | Imposé par le sujet ; transactions et agrégations utilisées par le projet |
| Java, Spring Boot | 21, 4.2 | Sécurité, validation et accès à MongoDB intégrés |
| Next.js, React | 16.5, 19.3 | Routage par dossiers, composants réutilisables, contrôle avant affichage |
| TypeScript, Tailwind CSS | 5, 4.3 | Types vérifiés à la compilation ; styles cohérents et adaptatifs |

#### Pourquoi Spring Boot

Le sujet autorise plusieurs langages. Spring Boot répond aux trois besoins les
plus délicats du projet avec des modules prévus pour fonctionner ensemble
(`backend/pom.xml`) :

- **Spring Security** gère le hachage des mots de passe, le CSRF, les en-têtes
  et les droits par méthode. Réécrire ces mécanismes serait risqué.
- **Spring Data MongoDB** fournit des repositories pour les accès simples et
  `MongoTemplate` pour les agrégations et les mises à jour atomiques. Il prend
  aussi en charge les transactions avec `@Transactional`.
- **Bean Validation** déclare les contraintes directement sur les DTO.

#### Pourquoi Next.js

Next.js associe une URL à chaque dossier de `frontend/src/app`, ce qui rend la
structure lisible. `frontend/src/proxy.ts` s'exécute avant l'affichage et
redirige vers `/login` un visiteur sans cookie de session. Enfin, la sortie
`standalone` de `next.config.ts` permet une image Docker réduite.

Les données métier sont chargées dans le navigateur, et non pendant le rendu
serveur : elles dépendent de la session, et l'API reste ainsi le seul point de
contrôle.

#### Pourquoi un JWT dans un cookie `HttpOnly`

| Solution | Avantage | Inconvénient |
| --- | --- | --- |
| Session en mémoire du serveur | Révocation immédiate | État à conserver ou à partager entre serveurs |
| JWT dans `localStorage` | Pas d'envoi automatique, donc pas de CSRF | Lisible par tout script injecté : une faille XSS suffit à voler la session |
| **JWT en cookie `HttpOnly`** | Invisible pour JavaScript, aucun état de session côté serveur | Envoyé automatiquement : une protection CSRF est nécessaire |

L'équipe a retenu la troisième solution et y a ajouté un jeton CSRF. Le risque
restant est ainsi traité par un mécanisme éprouvé de Spring Security, alors
qu'un jeton volé dans `localStorage` serait utilisable depuis n'importe quelle
machine. Le fonctionnement est détaillé dans la [section 8](#8-sécurité-de-lapplication).

### Organisation du backend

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

#### Transactions et demandes simultanées

Une transaction seule ne suffit pas à garantir la capacité : deux transactions
qui insèrent des documents différents n'entrent pas en conflit.
`InscriptionService` incrémente donc d'abord un compteur technique sur la
formation. Deux demandes simultanées écrivent alors le même document, et MongoDB
détecte le conflit. La demande perdante reçoit une réponse `409`. Le test
`concurrentRequestsCannotExceedTheLastPlace` vérifie ce cas.

Les transactions exigent un replica set. Le service `mongo-replica-init` de
Docker Compose en initialise un à un seul membre. Le modèle est présenté dans la
[section 3](#3-modélisation-des-données).

### Organisation du frontend

Dans `frontend/src`, `app/` contient une page par URL et `components/` les
composants, classés par domaine ou communs (`ui`, `layout`, `charts`).
`lib/api.ts` est le client HTTP unique, qui gère les cookies, le jeton CSRF et
les erreurs. `lib/session.tsx` fournit la session courante, obtenue par
`GET /auth/me`.

### Déploiement et qualité

Docker Compose démarre les services dans l'ordre, grâce à des contrôles de
santé : MongoDB, le replica set, l'API, puis le frontend. Deux modes existent :

- **développement** : `docker-compose.override.yml` monte les sources dans les
  conteneurs ;
- **proche de la production** : les images sont construites en plusieurs étapes
  et s'exécutent avec un utilisateur non administrateur.

À chaque pull request, la CI lance les tests du backend avec un vrai MongoDB,
le lint et la compilation du frontend, puis les tests Playwright sur la stack
démarrée. Une partie de ces scénarios simule les réponses de l'API.

## 5. Présentation des principales fonctionnalités

Cette section présente l'application du point de vue de chaque rôle. Les droits
exacts et les règles sont décrits en [section 2](#2-cahier-des-charges-fonctionnel). Les
captures viennent de l'application réelle, avec les seules données fictives de
`db/seed/seed.js`. Les dates de ce jeu de données sont calculées à partir du jour
de son chargement : les formations 01 à 20 sont en cours, les formations 21 à 30 à
venir.

### Éléments communs

Après la connexion, une barre de navigation propose les pages utiles au rôle,
indique la page active et permet de se déconnecter. Un étudiant peut créer son
compte depuis la page `/register`.

Les écrans suivent les mêmes principes : un message pendant le chargement, une
notification après une action réussie, et une alerte qui reprend le message de
l'API en cas de refus, par exemple « La formation est complète. ».

### Administrateur

Le tableau de bord donne les totaux, la moyenne générale et le prix moyen des
formations. Plus bas, des graphiques montrent les formations par catégorie, les
inscriptions confirmées par formation et les deux classements « Top 5 ».

![Tableau de bord de l'administrateur : totaux et graphiques](captures/admin-tableau-de-bord.png)\
*Figure 1 – Tableau de bord de l'administrateur : indicateurs et répartitions.*

Le catalogue des formations se filtre par texte, catégorie, niveau et statut, et
se trie, par exemple par prix ou par date de début. L'administrateur peut
ajouter une formation, puis la modifier ou la supprimer depuis sa fiche. Une
suppression interdite est refusée par l'API et le motif s'affiche.

![Liste des formations avec ses filtres](captures/admin-formations.png)\
*Figure 2 – Catalogue des formations : recherche, filtres et tri.*

Les pages « Étudiants » et « Formateurs » suivent le même modèle : recherche,
filtres, création et modification. La création d'un profil crée aussi le compte
de connexion. Un email déjà utilisé est signalé sous le champ concerné.

La page « Inscriptions » permet de filtrer les demandes par statut, puis de
valider ou de refuser celles qui sont en attente.

![Demandes d'inscription en attente avec les boutons Valider et Refuser](captures/admin-inscriptions.png)\
*Figure 3 – Traitement des demandes d'inscription en attente.*

### Formateur

Le formateur dispose d'un tableau de bord limité à ses formations, avec le nombre
d'inscriptions confirmées et la moyenne de chacune. La page « Inscriptions »
affiche d'abord les inscriptions confirmées à ses formations. Il y saisit ou
corrige une note entre 0 et 20, ligne par ligne. Les étudiants y sont désignés
par une référence, et non par leur nom.

![Inscriptions aux formations du formateur avec un champ de note par ligne](captures/formateur-notes.png)\
*Figure 4 – Saisie des notes par le formateur responsable : notes de la formation
01, déjà commencée, et champs vides de la formation 21, à venir.*

### Étudiant

L'étudiant ne voit dans le catalogue que les formations ouvertes. Depuis une
fiche, il demande son inscription. La demande est ensuite en attente jusqu'à la
décision de l'administrateur.

![Fiche d'une formation avec le bouton S'inscrire](captures/etudiant-formation.png)\
*Figure 5 – Fiche d'une formation à venir, avec la demande d'inscription.*

La page « Mes inscriptions » affiche le statut de chaque demande. L'annulation y
est proposée tant que la formation n'a pas commencé et qu'aucune note n'est
saisie. « Mes notes » présente les notes par formation et la moyenne générale.

L'interface s'adapte aux petits écrans : le menu se replie, les blocs passent
sur une colonne et les tableaux larges défilent dans leur cadre.

![Pages Mes notes, menu ouvert, et Tableau de bord sur un écran de 375 pixels de large](captures/etudiant-mobile.png)\
*Figure 6 – Vues de l'étudiant sur mobile : « Mes notes », menu ouvert, et tableau de bord.*

Certaines actions existent dans l'API sans avoir encore d'écran. Elles sont
listées dans les
[écarts entre l'API et l'interface](#écarts-entre-lapi-et-linterface).

## 6. Pipelines d'agrégation

Les agrégations des statistiques sont exécutées côté MongoDB par
`StatsService` avec `MongoTemplate`. Les réponses sont mappées vers des DTO ;
les calculs ne sont pas refaits en mémoire dans Java. Les inscriptions et les
notes des statistiques correspondantes ne comptent que les inscriptions
`CONFIRMEE`, conformément à RG-29.

Tous ces pipelines utilisent la collation `fr` : les tris par titre ou par nom
suivent l'ordre alphabétique français, où « Électricité » est classé avec les E.
Les moyennes sont arrondies à deux décimales, au demi supérieur, par la méthode
`arrondi`. L'opérateur `$round` n'est pas utilisé, car, à égale
distance de deux valeurs, il choisit le chiffre pair : 14,125 donnerait 14,12 au
lieu de 14,13.

### Exemples réellement utilisés

#### Inscriptions confirmées par formation

La méthode `inscriptionsParFormation` part de `formations`, joint les seules
inscriptions confirmées, projette leur nombre, puis trie par nombre décroissant
et titre :

```javascript
[
  {
    $lookup: {
      from: "inscriptions",
      localField: "_id",
      foreignField: "formationId",
      pipeline: [{ $match: { statut: "CONFIRMEE" } }],
      as: "confirmees"
    }
  },
  {
    $project: {
      _id: 0,
      formationId: "$_id",
      titre: 1,
      nombre: { $size: "$confirmees" }
    }
  },
  { $sort: { nombre: -1, titre: 1, formationId: 1 } }
]
```

Le pipeline part des formations : une formation sans inscription confirmée
apparaît donc avec un compteur égal à zéro.

#### Top 5 des formations

`topFormations` part des inscriptions confirmées, les regroupe par formation,
joint la collection `formations`, trie les égalités par titre, limite le
résultat à cinq éléments et projette le DTO :

```javascript
[
  { $match: { statut: "CONFIRMEE" } },
  { $group: { _id: "$formationId", nombre: { $sum: 1 } } },
  {
    $lookup: {
      from: "formations",
      localField: "_id",
      foreignField: "_id",
      as: "formation"
    }
  },
  { $unwind: "$formation" },
  { $sort: { nombre: -1, "formation.titre": 1, _id: 1 } },
  { $limit: 5 },
  {
    $project: {
      _id: 0,
      formationId: "$_id",
      titre: "$formation.titre",
      nombre: 1
    }
  }
]
```

Ici, contrairement au précédent, une formation sans inscription confirmée ne
peut pas figurer dans le classement.

#### Top 5 des étudiants

`topEtudiants` commence par filtrer les inscriptions confirmées et notées,
calcule la moyenne et le nombre de notes par étudiant, écarte les étudiants
ayant moins de deux notes, joint le profil, trie selon RG-24 puis limite à cinq.
La moyenne est arrondie à deux décimales avant le tri : le départage reflète
donc la moyenne affichée, puis le nombre de notes et l'ordre alphabétique.

Dans `StatsService.topEtudiants`, les étapes correspondantes sont réellement
construites ainsi (la quatrième étape utilise l'expression calculée par la
méthode `arrondi`) :

```java
list("inscriptions", TopEtudiant.class,
    "{ $match: { statut: 'CONFIRMEE', note: { $ne: null } } }",
    "{ $group: { _id: '$etudiantId', moyenne: { $avg: '$note' }, nombreNotes: { $sum: 1 } } }",
    "{ $match: { nombreNotes: { $gte: 2 } } }",
    "{ $project: { nombreNotes: 1, moyenne: " + arrondi("'$moyenne'") + " } }",
    "{ $lookup: { from: 'etudiants', localField: '_id', foreignField: '_id', as: 'etudiant' } }",
    "{ $unwind: '$etudiant' }",
    "{ $sort: { moyenne: -1, nombreNotes: -1, 'etudiant.nom': 1, 'etudiant.prenom': 1, _id: 1 } }",
    "{ $limit: 5 }");
```

Le service ajoute ensuite une projection pour mapper les champs du document
joint vers le DTO `TopEtudiant`. Le code complet, y compris cette projection,
est dans `StatsService.topEtudiants`.

### Autres statistiques

- `totaux` lance un `$count` par collection ; pour les inscriptions, un `$match`
  conserve d'abord celles de statut `CONFIRMEE`.
- `formationsParCategorie` applique `$group`, `$project` et `$sort`.
- `prixMoyen` et `moyenneGenerale` appliquent `$group` avec `$avg`, puis
  projettent le résultat arrondi. `prixMoyen` porte sur toutes les formations,
  quel que soit leur statut ; `moyenneGenerale` ne garde d'abord, par `$match`,
  que les inscriptions confirmées et notées. Sans données, la réponse utilise
  `null`.
- `mesFormations` filtre d'abord les formations par identifiant du formateur,
  puis utilise `$lookup` pour calculer le nombre d'inscriptions confirmées et
  la moyenne de leurs notes.

### Agrégations hors statistiques

- La liste des inscriptions (`InscriptionService.list`) limite d'abord les
  résultats au périmètre du rôle : un `$match` sur `etudiantId` pour un étudiant ;
  un `$lookup` vers `formations`, un `$unwind` et un `$match` sur `formateurId`
  pour un formateur. Les `$match` des filtres viennent ensuite, puis `$sort`,
  `$skip` et `$limit`.
- La liste des étudiants joint le compte au profil, comme décrit dans la
  [section 3](#3-modélisation-des-données). `FormateurService.list` suit le même
  principe, avec une recherche étendue à la spécialité et sans filtre de niveau.
- La moyenne affichée avec les notes d'un étudiant n'est pas une agrégation :
  `NoteService.studentGrades` la calcule en Java à partir des notes déjà lues
  pour la réponse, avec le même arrondi.

Les détails complets des statistiques et les règles métier sont dans
[`StatsService.java`](../../backend/src/main/java/fr/iris/formation/stats/StatsService.java)
et le [contrat API](../api-contract.md).

## 7. Index MongoDB et mesure des plans

Les index de production locale sont créés par `db/init/01-init.js` au premier
démarrage sur un volume vide. La tâche de mesure ne les modifie pas. Les
annotations des documents Java déclarent les index correspondant aux mêmes
champs.

### Index en place

| Collection | Index | Usage |
| --- | --- | --- |
| `utilisateurs` | `{ email: 1 }`, unique | Recherche d'un compte et unicité des e-mails tous rôles confondus. |
| `etudiants` | `{ email: 1 }`, unique | Unicité de l'e-mail du profil. |
| `formateurs` | `{ email: 1 }`, unique | Unicité de l'e-mail du profil. |
| `formations` | `{ categorie: 1 }` | Filtre de catégorie de la liste des formations. |
| `formations` | `{ formateurId: 1 }` | Formations attribuées à un formateur (liste et statistiques) et contrôle avant sa suppression. |
| `inscriptions` | `{ formationId: 1 }` | Inscriptions d'une formation : contrôle de capacité, listes filtrées, jointures `$lookup` des statistiques, contrôle et purge avant suppression. |
| `inscriptions` | `{ etudiantId: 1, formationId: 1 }`, unique | Unicité étudiant/formation et recherche par préfixe étudiant. |

Toutes les collections ont également leur index `_id` standard.

### Méthode de comparaison

`db/queries/explain.js` exécute trois requêtes avec
`explain("executionStats")`. Pour chaque filtre, il compare un parcours complet
forcé par `.hint({ $natural: 1 })` avec l'index existant forcé par son hint.
Il imprime le stage racine du plan (`COLLSCAN`, ou `FETCH` quand un `IXSCAN`
fournit les documents à lire), les résultats (`nReturned`), les clés et
documents examinés et le temps mesuré (`executionTimeMillis`). Le troisième cas
mesure l'index composé. Le script ne contient aucune écriture.

Les nombres ci-dessous sont ceux consignés dans
[`docs/index-performances.md`](../index-performances.md), sur le jeu de
démonstration : 30 formations et 200 inscriptions. Les comptes d'examens sont
déterministes pour ces fixtures ; le temps en millisecondes dépend de
l'environnement et n'est pas relevé dans ce document.

| Requête | Plan | Clés examinées | Documents examinés | Résultats |
| --- | --- | ---: | ---: | ---: |
| `formations { categorie: "Data" }` | `COLLSCAN` | 0 | 30 | 8 |
| `formations { categorie: "Data" }` | `IXSCAN categorie_1` | 8 | 8 | 8 |
| `inscriptions { formationId: ... }` | `COLLSCAN` | 0 | 200 | 7 |
| `inscriptions { formationId: ... }` | `IXSCAN formationId_1` | 7 | 7 | 7 |
| `inscriptions { etudiantId: ..., formationId: ... }` | `COLLSCAN` | 0 | 200 | 1 |
| `inscriptions { etudiantId: ..., formationId: ... }` | `IXSCAN etudiantId_1_formationId_1` | 1 | 1 | 1 |

### Interprétation et limites

Le filtre de catégorie examine 8 documents au lieu de 30 ; le filtre
`formationId` en examine 7 au lieu de 200 ; la recherche sur la paire
étudiant/formation examine une seule clé et un seul document. L'index composé
est unique : il sert donc à la fois la performance de la recherche et la règle
qui interdit à un étudiant deux inscriptions à une même formation.

Tous les filtres ne profitent pas d'un index. La recherche de texte est une
expression régulière insensible à la casse et non ancrée au début du champ : un
index classique ne permet pas de la restreindre à un intervalle de clés. Les
filtres sur `niveau` et `statut` n'ont pas d'index dédié. Sur 30 formations et
100 étudiants, un parcours complet reste acceptable ; un index de plus
ralentirait les écritures sans gain mesuré.

Le jeu d'essai reste petit ; le temps absolu peut être inférieur à la résolution
de mesure et les résultats de latence varient. Les nombres de clés et documents
parcourus illustrent mieux l'effet des index ici. Le script est rejouable sur le
seed et sert à mesurer un plan sans ajouter d'index ni modifier de données.

## 8. Sécurité de l'application

### Principe général

L'interface masque les actions interdites pour le confort de l'utilisateur, mais
elle n'est pas une protection : une requête peut être envoyée sans passer par
elle. Toutes les vérifications sont donc faites dans l'API. Cette section
complète la note [securite.md](../securite.md).

### Mots de passe

Les mots de passe sont hachés avec BCrypt (`SecurityConfig`), un algorithme
volontairement lent qui ajoute un sel aléatoire. Deux comptes ayant le même mot
de passe ont donc des hachages différents. Le mot de passe en clair n'est jamais
enregistré.

- La longueur minimale est de 8 caractères. Au-delà de 72 octets, le mot de
  passe est refusé, car BCrypt ne prend pas en compte la suite.
- Un email inconnu, un mot de passe faux et un compte inactif donnent la même
  réponse `401`. Pour un email inconnu, `AuthService` compare quand même le mot
  de passe à un hachage factice : le temps de réponse révèle ainsi moins
  facilement si un compte existe.

### Session : JWT en cookie

Après la connexion, `JwtTokens` signe un jeton avec l'algorithme HS256. Il
contient l'émetteur, l'identifiant du compte, la date d'émission et une
expiration à 8 heures. Il ne contient ni le rôle ni l'email.

Le jeton est placé dans le cookie `formation_session`, avec ces attributs
(`AuthController`) :

- `HttpOnly` : JavaScript ne peut pas lire le jeton ;
- `SameSite=Lax` : le cookie n'accompagne pas les écritures lancées par un autre
  site ;
- `Secure` : envoi en HTTPS seulement, activé si la requête est en HTTPS, y
  compris derrière un proxy TLS ;
- `Max-Age` : même durée que le jeton.

À chaque requête, `JwtCookieFilter` vérifie la signature, l'émetteur et
l'expiration, puis relit le compte dans MongoDB. Cette lecture a un coût, mais
elle a un avantage important : la désactivation d'un compte ou un changement de
rôle s'applique dès la requête suivante, sans attendre l'expiration du jeton.

La clé de signature vient de la variable `JWT_SECRET`. L'API refuse de démarrer
si elle fait moins de 32 octets.

### Protection CSRF

Comme le navigateur envoie le cookie automatiquement, un site malveillant
pourrait tenter de déclencher une action au nom de l'utilisateur. Toute écriture
exige donc une preuve supplémentaire. Le client appelle d'abord
`GET /auth/csrf` : il reçoit un jeton dans le corps de la réponse et un cookie
CSRF. Il renvoie ensuite le jeton dans l'en-tête `X-CSRF-Token`. L'API compare
l'en-tête et le cookie, et répond `403` si le jeton est absent ou faux.

Un autre site ne peut pas lire le jeton, car CORS lui interdit l'accès à la
réponse. La règle s'applique aussi à la connexion et à la création de compte. Côté
interface, `frontend/src/lib/api.ts` ajoute l'en-tête à chaque écriture.

### Autorisations

Toutes les routes exigent une session, sauf l'état de santé, le jeton CSRF, la
connexion et la création de compte. Le contrôle se fait ensuite à deux niveaux :

1. **Le rôle**, avec `@PreAuthorize` sur les contrôleurs. Par exemple, seul
   `ADMIN` accède aux suppressions.
2. **L'appartenance de la ressource**, dans le contrôleur ou le service :
   - un étudiant qui demande les notes d'un autre reçoit `403`, avant toute
     lecture de ces notes (`NoteController.studentGrades`) ;
   - un formateur ne note que si `formateurId` de la formation est son propre
     identifiant (`NoteService.grade`) ;
   - la liste des inscriptions est filtrée selon l'utilisateur connecté, même
     sans filtre dans la requête (`InscriptionService.list`).

La création de compte publique attribue toujours le rôle `ETUDIANT`. Un champ
`role` ajouté à la requête est refusé, car les propriétés inconnues ne sont pas
acceptées.

Dans l'interface, `proxy.ts` vérifie seulement la présence du cookie, et les
pages réservées à un rôle le contrôlent avant d'afficher leur contenu. Ces deux
contrôles évitent des écrans inutiles, sans remplacer ceux de l'API.

### Validation et injections

La validation est faite dans le formulaire, pour guider l'utilisateur, puis dans
l'API, seule à faire foi, avec des contraintes comme `@NotBlank` ou `@Email` sur
les DTO.

Une injection NoSQL consiste à envoyer un opérateur, comme `$ne`, à la place
d'une valeur. Plusieurs barrières s'y opposent :

- le JSON est converti en DTO typés : un objet ne peut pas remplacer une chaîne,
  et un champ inconnu est refusé
  (`spring.jackson.deserialization.fail-on-unknown-properties`) ;
- les noms de champs des requêtes sont fixés dans le code, et les tris viennent
  d'une liste autorisée ;
- `Pattern.quote` traite la recherche comme un texte littéral, et non comme une
  expression régulière ;
- les identifiants sont vérifiés avant d'être convertis en `ObjectId` ;
- `InputSanitizer` refuse les paramètres d'URL dont le nom contient `$` ou `.`.

### XSS et équivalent de `htmlspecialchars()`

En PHP, `htmlspecialchars()` convertit les caractères spéciaux au moment de
l'affichage. Dans ce projet, **React joue ce rôle** : toute chaîne insérée dans
le JSX est affichée comme du texte. Si le titre d'une formation contient
`<script>alert(1)</script>`, la page affiche ces caractères sans exécuter le
script.

React propose un contournement, `dangerouslySetInnerHTML` ; il n'est utilisé
nulle part dans `frontend/src`. Les données ne sont pas encodées avant leur
enregistrement : l'encodage dépend du contexte d'affichage, et le faire trop tôt
altérerait les données. Enfin, si une faille XSS subsistait, le cookie
`HttpOnly` empêcherait le script de lire le jeton de session, mais pas d'agir
dans la page ouverte.

### CORS et en-têtes HTTP

Avec les cookies, l'API n'accepte qu'une origine, définie par `FRONTEND_ORIGIN`.
`CorsConfig` refuse au démarrage la valeur `*` ou une adresse avec un chemin.

Les réponses de l'API portent aussi des en-têtes de protection. Ils interdisent
l'affichage dans une iframe (`X-Frame-Options`, `Content-Security-Policy`),
empêchent le navigateur de deviner le type du contenu
(`X-Content-Type-Options`) et limitent les informations transmises
(`Referrer-Policy`, `Permissions-Policy`). `Strict-Transport-Security` impose
HTTPS ; il n'est envoyé qu'en HTTPS.

### Secrets et base de données

Les secrets sont fournis par des variables d'environnement. Le fichier `.env`
est ignoré par Git ; seuls des fichiers d'exemple sont versionnés. L'API se
connecte avec un utilisateur MongoDB limité à la lecture et à l'écriture de sa
base (`db/init/01-init.js`), et non avec le compte administrateur. Dans Docker
Compose, le port de MongoDB n'est ouvert que sur la machine locale.

### Vérification

`AuthIntegrationTest` vérifie les sessions, les attributs du cookie de session
(dont `Secure`), le CSRF et la création de compte.
`SecurityHardeningIntegrationTest` vérifie le CORS, les en-têtes, l'attribut
`Secure` du cookie CSRF derrière un proxy TLS et le rejet des opérateurs MongoDB.
Les tests des règles de droits sont listés dans
[tests-regles.md](../tests-regles.md).

### Limites connues

- Les tentatives de connexion ne sont pas limitées : une protection contre la
  force brute serait nécessaire avant une mise en production.
- La déconnexion efface le cookie, mais ne révoque pas le jeton. Une copie
  resterait valable jusqu'à son expiration, sauf désactivation du compte.
- La politique `Content-Security-Policy` protège les réponses de l'API, pas les
  pages servies par Next.js.
- Le cookie est lié à l'hôte de l'API et `proxy.ts` doit pouvoir le lire : le
  frontend et l'API doivent donc partager le même nom d'hôte.

## 9. Travail en équipe et utilisation de Git

Les chiffres de cette section sont arrêtés au **27 décembre 2026**, au commit
`3088f53` de `main` (fusion de la PR #83). Les commandes utilisées figurent en
fin de section.

### Organisation

Le code est hébergé dans le dépôt GitHub `koddyb/projet-studentp`. Le travail a
été découpé en 32 fiches (`docs/taches/`), qui précisent le périmètre, les
dépendances et les critères d'acceptation. Toutes sauf T-001 et T-003 ont une
issue GitHub, qui indique le responsable et l'état de la tâche. Les 12 autres
issues (#69 à #80) décrivent des améliorations relevées pendant les revues et les
tests.

L'équipe suit GitHub Flow : une branche par tâche (`feat/`, `fix/`, `docs/` ou
`chore/`), puis une pull request (PR) vers `main`. Les messages suivent les
Conventional Commits, par exemple `feat(backend): add enrollment response`.

| Élément | Nombre |
| --- | --- |
| Issues | 42 : 30 tâches, dont 28 fermées, et 12 améliorations ouvertes |
| Pull requests | 41 : 40 fusionnées, 1 fermée sans fusion (#56) |
| Commits sur `main` | 227 : 176 hors fusions et 51 commits de fusion |
| Exécutions du workflow de CI | 91 : 87 réussies, 4 en échec |

Le squelette initial (10 commits du 9 décembre) a été déposé directement sur
`main`. Tous les changements suivants sont passés par une PR.

L'équipe s'est aidée d'outils d'intelligence artificielle pour écrire une partie du code, des tests et de la documentation, dont ce rapport, et pour relire des pull requests. Les choix, la validation et la fusion des changements sont restés sous la responsabilité de l'équipe.

### Intégration continue et revues

Le workflow `.github/workflows/ci.yml` s'exécute sur les PR et sur `main`. Il
lance trois contrôles : les tests du backend, le lint et la compilation du
frontend, puis les tests Playwright sur l'application démarrée avec Docker
Compose ([section 11](#11-tests-réalisés)). La PR #57 a été fusionnée alors que son
test Playwright échouait ; la correction a suivi dans la PR #58 ([section
10](#10-difficultés-rencontrées-et-solutions-apportées)).

Le guide `CONTRIBUTING.md` prévoit l'approbation de chaque PR par un autre
membre. **Aucune PR n'a été approuvée avant sa fusion.** GitHub n'enregistre
qu'une approbation, celle de la PR #82, donnée environ deux minutes après la
fusion. Les autres revues visibles sont des commentaires : 14 PR ont reçu une
revue automatique de GitHub Copilot, et la PR #34 un commentaire de son auteur.
La branche `main` n'est pas protégée, donc la règle n'était pas imposée par
l'outil. Certaines remarques automatiques ont conduit à des corrections, comme
celles de la PR #43, traitées dans la PR #45.

### Calendrier

| Fusion | PR fusionnées | Contenu principal |
| --- | --- | --- |
| 9 déc. | Aucune, commits directs | Squelette du projet, Docker Compose, CI |
| 16 déc. | 3 (#1 à #3) | Fiches de tâches, cahier des charges, suivi par issues |
| 17 déc. | 15 (#34 à #48) | Modèle de données, contrat d'API, socles, authentification, seed, API des formations et des étudiants |
| 18 déc. | 5 (#49 à #53) | API des formateurs et des inscriptions, sécurité, connexion dans l'interface |
| 19 déc. | 2 (#54, #55) | API des statistiques et des notes |
| 25 déc. | 1 (#57) | Pages des formations |
| 26 déc. | 7 (#58 à #64) | Corrections d'audit, pages des profils, tableau de bord, tests des règles |
| 27 déc. | 7 (#65 à #68, #81 à #83) | Pages des inscriptions et des notes, navigation, scénarios Playwright des règles, dates du jeu de données, sections du rapport |

### Participation de chaque membre

| Membre | Parties réalisées | PR ouvertes | Commits hors fusions |
| --- | --- | --- | --- |
| KADJI YI TAGOUO Borman Junior Koddy (`koddyb`) | Squelette initial avec Docker et CI ; fiches et cahier des charges ; socle de l'interface ; page de création de compte ; API des comptes et corrections de la suppression contrôlée ; pages des inscriptions et des notes ; navigation ; tests des règles (JUnit et Playwright) ; niveaux et dates du jeu de données ; README ; sections 1, 2, 4, 5 et 8 à 12 du rapport, corrections des sections 3, 6 et 7 | 20, toutes fusionnées : #1 à #3, #42, #44, #46, #47, #58 à #68, #81, #83 | 67 |
| MONGUE TEUKEU Leo (`leo2Teuk`) | Modèle de données, cas d'utilisation et contrat d'API ; socle du backend ; replica set MongoDB ; authentification et sécurité ; API des formations, étudiants, formateurs et inscriptions ; connexion dans l'interface ; pages des formations et des profils ; tableau de bord ; sections 3, 6 et 7 du rapport | 15, toutes fusionnées : #34 à #38, #41, #43, #45, #48 à #52, #57, #82 | 100 |
| MBOUDOU Adalbert (`AdalbertMboudou01`) | Jeu de données de démonstration ; index et plans d'exécution ; API des statistiques et des notes | 6, dont 5 fusionnées : #39, #40, #53 à #55 ; #56 fermée | 9 |

Quatre précisions aident à lire ce tableau :

- Les PR #61 et #62, ouvertes par `koddyb`, reprennent et corrigent des pages
  écrites par `leo2Teuk`. Elles contiennent 20 commits de `leo2Teuk` et 6 de
  `koddyb`, comptés chacun pour leur auteur.
- Les sections 3, 6 et 7 du rapport ont été écrites par `leo2Teuk` (PR #82), puis
  corrigées par `koddyb` (PR #83). Les sections 5 et 9 à 12 sont rédigées après le
  commit de référence : elles ne sont pas dans les totaux.
- Les 2 commits de la PR #56 d'Adalbert ne sont pas dans `main`, donc pas dans le
  total. La partie encore utile a été recréée dans la PR #60.
- Un nombre de commits dépend des habitudes de découpage. Il ne mesure ni la
  taille ni la difficulté du travail.

### Commandes utilisées

```bash
export TZ=Europe/Paris
git rev-list --count 3088f53             # total commits
git rev-list --count --merges 3088f53    # merge commits
git shortlog -sn --no-merges 3088f53     # commits per author
git log --first-parent --merges --date=local 3088f53   # merge calendar
# GitHub data: keep the items created before 2026-12-27T19:45:00Z
gh pr list --state all --limit 200 --json number,author,state,reviews,createdAt
gh issue list --state all --limit 200 --json number,state,createdAt
gh run list --workflow ci.yml --limit 300 --json conclusion,createdAt
```

## 10. Difficultés rencontrées et solutions apportées

Les difficultés suivantes ont laissé une trace dans l'historique du dépôt. Pour
chacune, la PR et le commit principal sont indiqués.

### Deux demandes pour la dernière place

**Problème.** Compter les inscrits puis insérer une inscription laisse passer
deux demandes simultanées. Une transaction seule ne règle pas ce cas, car les
deux demandes insèrent des documents différents.

**Solution.** Chaque opération sensible modifie d'abord un compteur technique sur
la formation, ce qui force MongoDB à détecter le conflit
([section 4](#4-architecture-et-choix-des-technologies)). La suppression d'une formation utilise le
même compteur, pour ne pas laisser d'inscription orpheline. Des tests lancent
réellement les demandes en parallèle (PR #50, commits `bb8dd0c` et `c2611a0`).

### Des transactions impossibles sur un MongoDB isolé

**Problème.** La création d'un compte écrit dans deux collections, `utilisateurs`
et `etudiants`, et doit réussir ou échouer en entier. Or MongoDB n'accepte les
transactions que sur un replica set, alors que le projet démarrait un serveur
simple.

**Solution.** Docker Compose lance MongoDB comme un replica set à un seul membre,
initialisé par `db/init-replica.js`. La CI fait de même pour les tests du backend
(PR #41, commit `801deb6`).

### Un email en double accepté pendant les tests

**Problème.** Deux tests attendaient un refus `409` pour un email déjà utilisé,
mais l'API répondait `201`. L'index unique est créé par `db/init`, qui n'est pas
exécuté sur la base vide des tests.

**Solution.** La préparation du test crée maintenant les mêmes index que
l'installation réelle (PR #46, commit `48ae6ef`). Cet incident montre que
l'unicité dépend de l'index : une base installée sans `db/init` n'est pas
protégée.

### Le statut d'une formation et celui de ses inscriptions

**Problème.** Dans la première version de l'API, annuler ou terminer une
formation ne changeait que la formation. Ses inscriptions restaient en attente ou
confirmées, contrairement aux règles RG-30 et RG-32. Une revue automatique de la
PR #43 l'a signalé.

**Solution.** Le changement de statut met à jour les inscriptions concernées dans
la même transaction (PR #45, commit `e204eec`). Un test provoque un échec
d'enregistrement et vérifie que tout est annulé (`4cb0099`).

### Une panne présentée comme une session expirée

**Problème.** Lors d'une erreur inattendue, par exemple une base arrêtée, l'API
répondait `401`. L'interface pouvait croire que l'utilisateur était déconnecté.

**Solution.** Le problème, décrit dans la PR #56 fermée sans fusion, a été corrigé
en deux temps : un format commun aux erreurs (PR #59, commit `90db932`), puis les
erreurs levées pendant la lecture de la session (PR #60, commit `c5b8740`). Une
panne donne maintenant `500`, sans détail technique.

### Un test Playwright qui allait trop vite

**Problème.** Le test des formations changeait de page avant la fin de la
connexion. Il a échoué sur la PR #57, puis sur `main` après sa fusion.

**Solution.** Le test attend maintenant la redirection qui suit la connexion
(PR #58, commit `60bbd8b`). Les scénarios des
règles utilisent des objets de page, qui attendent que la page soit prête avant de
remplir le formulaire de connexion (PR #68, commit `6ff7a60`).

### Des données de démonstration devenues trop anciennes

**Problème.** Les formations fictives avaient des dates fixes et aucun niveau.
Aucune n'était encore à venir : l'annulation avant le début ne pouvait pas être
montrée avec ces données, et le filtre par niveau ne trouvait rien.

**Solution.** Le script calcule maintenant les dates à partir du jour de son
chargement et donne un niveau à chaque formation (PR #81, commit `55b6e99`). Les
formations à venir le restent 45 jours ; il faut ensuite relancer le script.

## 11. Tests réalisés

Les tests vérifient deux niveaux : les règles de l'API avec JUnit, et le parcours
dans le navigateur avec Playwright. Les résultats cités sont ceux de la CI GitHub
sur le commit `3088f53` de `main`
([exécution 52161336826](https://github.com/koddyb/projet-studentp/actions/runs/52161336826)).

| Suite | Tests exécutés | Réussis | Échecs |
| --- | ---: | ---: | ---: |
| JUnit (backend) | 203 | 203 | 0 |
| Playwright (application complète) | 58 | 58 | 0 |

Les commandes de comptage se lancent sur le commit `3088f53` :

```bash
# Results, read from the CI log
gh run view 52161336826 --log | grep -E "Tests run: 203|58 passed"
# JUnit test methods: 120 (a parameterized method runs several times)
grep -rhE '^\s*@(Test|ParameterizedTest)\b' backend/src/test --include='*.java' | wc -l
# Playwright tests: 58
cd e2e && npm ci && npx playwright test --list | tail -1
```

### Tests JUnit

Les 19 classes de test sont dans `backend/src/test`. La plupart démarrent
l'application Spring et envoient des requêtes à l'API, avec un vrai MongoDB. Les
autres testent une classe isolée ou l'accès aux collections.

Le document [tests-regles.md](../tests-regles.md) relie chaque règle essentielle
aux méthodes qui la vérifient. Par exemple,
`concurrentRequestsCannotExceedTheLastPlace` envoie deux demandes simultanées pour
la dernière place et vérifie qu'une seule est acceptée. `studentsOnlySeeTheirOwnGrades`
vérifie qu'un étudiant reçoit `403` pour les notes d'un autre.

### Tests Playwright

Les tests de `e2e/tests` pilotent le navigateur Chromium. Deux approches se
complètent :

| Fichiers | Sujet | API réelle | API simulée |
| --- | --- | ---: | ---: |
| `regles/` (4 fichiers) | Comptes, inscriptions, notes et suppressions | 19 | 0 |
| `auth`, `smoke`, `formations`, `personnes` | Connexion, création de compte, accès par rôle | 8 | 0 |
| `inscriptions` | Écrans des inscriptions et des notes | 2 | 8 |
| `dashboard` | Tableau de bord | 1 | 5 |
| `navigation` | Menu, clavier, petits écrans et notifications | 0 | 15 |
| **Total** | | **30** | **28** |

Les scénarios de `regles/` rejouent les règles de gestion sur l'application
complète : double inscription, dernière place, annulation après le début, note
hors bornes, ou suppression d'une formation qui a des inscriptions. Les sélecteurs
communs sont regroupés dans des objets de page (`e2e/pages`).

### Données et nettoyage

- **JUnit** : la CI crée une base vide, avec les index uniques sur l'email. Les
  tests qui écrivent retirent ce qu'ils ont créé ; ceux des statistiques
  s'exécutent dans une transaction annulée à la fin.
- **Playwright, `regles/`** : chaque scénario crée ses comptes et ses formations
  avec un nom unique, puis les supprime par l'API, même après un échec. Les
  notes du jeu de démonstration modifiées par un test sont remises à leur valeur.

### Intégration continue

Après les tests du backend et le contrôle du frontend, la CI construit
l'application avec Docker Compose, charge le jeu de démonstration (`make seed`),
puis lance Playwright. Un test Playwright en échec est relancé une fois ; aucune
relance n'a été nécessaire dans l'exécution citée.

### Limites

- Les 28 tests avec API simulée vérifient l'interface, pas l'accord avec l'API
  réelle.
- Au commit de référence, cinq anciens tests Playwright laissent chacun un compte
  fictif dans la base (issue #72).
- Sans `TEST_MONGODB_URI`, `make test` écrit dans la base de développement
  (issue #79).
- Seul Chromium est testé. La couverture du code et la tenue en charge ne sont
  pas mesurées.

## 12. Conclusion et perspectives

### Bilan

Le projet aboutit à une application web qui gère les étudiants, les formateurs,
les formations, les inscriptions et les notes, avec un espace adapté à chacun des
trois rôles. Les règles de gestion et les droits sont appliqués par l'API, quel
que soit le client. L'installation est reproductible avec Docker Compose et un
jeu de données fictives. Les tests JUnit et Playwright vérifient les règles
principales à chaque PR ([section 11](#11-tests-réalisés)).

Le projet montre surtout que MongoDB laisse à l'application une partie du travail
d'une base relationnelle. Les services vérifient les références et contrôlent les
suppressions, avec l'aide d'index uniques et de transactions.

Côté méthode, les branches, les PR et la CI ont donné un historique lisible, mais
la revue croisée n'a pas fonctionné comme prévu. Aucune PR n'a été approuvée
avant sa fusion. GitHub n'enregistre qu'une approbation, celle de la PR #82,
donnée environ deux minutes après la fusion ([section 9](#9-travail-en-équipe-et-utilisation-de-git)).

### Limites

- **Interface.** Certaines actions passent uniquement par l'API
  ([section 2](#écarts-entre-lapi-et-linterface)), et le
  formateur voit ses étudiants par référence, et non par nom.
- **Sécurité.** Les tentatives de connexion ne sont pas limitées et la
  déconnexion ne révoque pas le jeton
  ([section 8](#limites-connues)).
- **Tests.** Près de la moitié des tests Playwright simulent l'API
  ([section 11](#limites)).

### Perspectives

Une partie des améliorations est suivie dans les issues #69 à #80 du dépôt. Par
ordre de priorité :

1. **Avant une mise en production** : limiter les tentatives de connexion,
   révoquer les jetons à la déconnexion et ajouter une politique
   `Content-Security-Policy` aux pages de l'interface.
2. **Compléter l'interface** avec les écrans manquants, sans changer l'API :
   gestion des comptes, suppression des profils, et inscription ou notation par
   l'administrateur (issues #75 et #77).
3. **Afficher le nom des étudiants au formateur**, ce qui demande de compléter la
   réponse de l'API (issue #76).
4. **Renforcer le travail en équipe** : protéger `main` pour imposer une
   approbation et une CI réussie avant chaque fusion.

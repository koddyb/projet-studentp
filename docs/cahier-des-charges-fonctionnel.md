# Cahier des charges fonctionnel

Plateforme de gestion d'une école de formation.

Document de l'équipe, établi à partir du sujet `Cahier_des_charges_Projet_Master1_MongoDB.pdf`.

## 1. Contexte et objectif

Une école veut suivre au même endroit ses étudiants, ses formateurs, ses formations et les inscriptions. La plateforme est une application web de formation en ligne, sécurisée, utilisée par plusieurs profils aux droits différents.

## 2. Types d'utilisateurs

| Rôle | Ce qu'il peut faire |
| --- | --- |
| Administrateur | Gère les comptes (et peut les désactiver), les étudiants, les formateurs, les formations et les inscriptions. Crée les formateurs. Seul à créer et modifier les formations. Valide ou refuse les inscriptions. Saisit et corrige les notes. Accède à l'ensemble des statistiques. |
| Formateur | Voit ses formations et les étudiants qui y sont inscrits. Saisit et corrige les notes des formations dont il est responsable. Consulte les moyennes. |
| Étudiant | Crée lui-même son compte. Parcourt et recherche les formations. S'inscrit et peut annuler une inscription dans le respect des règles de gestion. Consulte ses inscriptions, ses notes et sa moyenne générale. |

## 3. Modules et fonctionnalités

### 3.1 Authentification et comptes

- Créer soi-même son compte étudiant.
- Se connecter et se déconnecter, avec une session sécurisée.
- Conserver les mots de passe uniquement sous forme chiffrée.
- Attribuer un rôle à chaque utilisateur et réserver les pages privées aux rôles autorisés.
- Gestion et désactivation des comptes utilisateurs par l'administrateur.

### 3.2 Étudiants

- Lister, ajouter, consulter la fiche, modifier, désactiver et supprimer.
- Rechercher et filtrer par niveau.

### 3.3 Formateurs

- Lister, ajouter, modifier, désactiver et supprimer (ajout par l'administrateur).
- Rechercher.
- Afficher les formations d'un formateur.

### 3.4 Formations

- Lister, créer, consulter, modifier et supprimer (création et modification par l'administrateur seul).
- Rechercher, filtrer et trier.

### 3.5 Inscriptions

- Inscrire un étudiant à une formation.
- Valider ou refuser une inscription en attente (administrateur).
- Afficher et annuler une inscription.
- Retrouver les inscriptions d'un étudiant.
- Afficher les étudiants d'une formation.

### 3.6 Notes

- Attribuer et modifier la note d'un étudiant pour une formation (formateur responsable ou administrateur).
- Consulter les notes et les moyennes, selon le rôle.

### 3.7 Recherche et filtrage

Ces fonctions sont transverses : elles sont détaillées dans les modules Étudiants, Formateurs, Formations et Inscriptions.

### 3.8 Tableau de bord et statistiques

- Nombre total d'étudiants, de formateurs, de formations et d'inscriptions (inscriptions `CONFIRMEE` seulement, RG-29).
- Inscriptions confirmées par formation.
- Formations par catégorie.
- Prix moyen des formations.
- Note moyenne générale des inscriptions confirmées.
- Les 5 formations qui comptent le plus d'inscriptions confirmées (RG-25).
- Les 5 meilleurs étudiants (RG-24).
- Au moins trois de ces statistiques sous forme de graphiques.

## 4. Données minimales à gérer

| Objet | Informations |
| --- | --- |
| Étudiant | Nom, prénom, email (unique), niveau (L1, L2, L3, M1, M2), date de création, statut. |
| Formateur | Nom, prénom, email (unique), spécialité, statut. |
| Formation | Titre, description, catégorie, prix (en euros), durée (en heures), capacité maximale, formateur responsable, date de début, date de fin, statut. |
| Inscription | Étudiant concerné, formation concernée, date d'inscription, statut, note (facultative). |

### Statuts

| Objet | Statuts possibles |
| --- | --- |
| Étudiant | `ACTIF`, `INACTIF` |
| Formateur | `ACTIF`, `INACTIF` |
| Formation | `BROUILLON`, `OUVERTE`, `TERMINEE`, `ANNULEE` |
| Inscription | `EN_ATTENTE`, `CONFIRMEE`, `ANNULEE` |

## 5. Règles de gestion

| Identifiant | Règle |
| --- | --- |
| RG-01 | Deux étudiants ne peuvent pas avoir la même adresse email. |
| RG-02 | Deux formateurs ne peuvent pas avoir la même adresse email. |
| RG-03 | Une seule inscription est possible par étudiant et par formation. |
| RG-04 | Le nombre de participants d'une formation est limité à sa capacité maximale. |
| RG-05 | Toute note est comprise entre 0 et 20. |
| RG-06 | Un étudiant ne peut consulter que ses propres notes. |
| RG-07 | Un formateur note uniquement les étudiants inscrits à l'une de ses propres formations. |
| RG-08 | La suppression d'un étudiant, d'un formateur ou d'une formation est réservée à l'administrateur. |
| RG-09 | Une formation qui a des inscriptions ne peut pas être supprimée sans contrôle. |
| RG-10 | Toute donnée saisie est vérifiée et sécurisée avant d'être prise en compte. |
| RG-11 | Une adresse email est unique parmi tous les comptes, quel que soit leur rôle. |
| RG-12 | Un étudiant crée lui-même son compte. Ce compte est `ACTIF` immédiatement et a toujours le rôle `ETUDIANT`. |
| RG-13 | L'administrateur crée les formateurs, gère les comptes et peut les désactiver. |
| RG-14 | Seul l'administrateur crée et modifie les formations. |
| RG-15 | Une inscription est créée `EN_ATTENTE`, puis validée par l'administrateur, ce qui la passe à `CONFIRMEE`. Un refus la passe à `ANNULEE`. |
| RG-16 | Les inscriptions `EN_ATTENTE` et `CONFIRMEE` comptent dans la capacité maximale. Une annulation libère la place. |
| RG-17 | Une annulation passe l'inscription au statut `ANNULEE` : l'historique est conservé. |
| RG-18 | Un étudiant peut annuler son inscription avant le début de la formation, s'il n'y a pas de note. L'administrateur peut aussi annuler après le début, s'il n'y a pas de note. Une inscription notée ne peut être annulée par personne. |
| RG-19 | Se réinscrire après une annulation réactive la même inscription au statut `EN_ATTENTE`, s'il reste une place. |
| RG-20 | La suppression d'un étudiant, d'un formateur ou d'une formation est refusée s'il existe une inscription en attente, confirmée ou notée qui le concerne. Celle d'un formateur est aussi refusée si une formation lui est rattachée. Pour un étudiant ou un formateur, la désactivation remplace alors la suppression. |
| RG-21 | Lors d'une suppression autorisée, les inscriptions annulées sans note qui sont concernées sont purgées (`deleteMany`). |
| RG-22 | Les notes sont saisies et corrigées par le formateur responsable de la formation et par l'administrateur. |
| RG-23 | La moyenne générale est la moyenne simple des notes des inscriptions confirmées, arrondie à 2 décimales. Sans note, un tiret est affiché. |
| RG-24 | Le top 5 des étudiants classe les meilleures moyennes parmi les étudiants ayant au moins 2 notes. À moyenne égale, celui qui a le plus de notes passe devant ; en cas d'égalité restante, l'ordre alphabétique du nom de l'étudiant s'applique. |
| RG-25 | Le top 5 des formations compte uniquement les inscriptions `CONFIRMEE`. À égalité, l'ordre alphabétique du titre de la formation s'applique. |
| RG-26 | Seule une formation `OUVERTE` accepte les demandes d'inscription. |
| RG-27 | Seule une inscription `CONFIRMEE` peut être notée. |
| RG-28 | Désactiver un compte, c'est passer l'étudiant ou le formateur au statut `INACTIF` : il ne peut alors plus se connecter. Un étudiant `INACTIF` ne peut pas avoir de nouvelle inscription et un formateur `INACTIF` ne peut pas recevoir de nouvelle affectation. Les inscriptions et les notes existantes sont conservées. |
| RG-29 | Au tableau de bord, le total des inscriptions, les inscriptions par formation et la note moyenne portent uniquement sur les inscriptions `CONFIRMEE`. |
| RG-30 | Quand une formation passe à `ANNULEE`, ses inscriptions sans note passent à `ANNULEE`. Les inscriptions notées restent inchangées. |
| RG-31 | La validation d'une inscription `EN_ATTENTE` exige une formation `OUVERTE` et un étudiant `ACTIF`. Sinon, l'administrateur ne peut que la refuser. |
| RG-32 | Quand une formation passe à `TERMINEE`, ses inscriptions `EN_ATTENTE` passent à `ANNULEE`. |

## 6. Interface et sécurité attendues

### Interface

- Une page de connexion, un tableau de bord et un menu de navigation.
- Des formulaires d'ajout et de modification, des pages de consultation.
- Des fonctions de recherche et de filtrage.
- Des messages de confirmation et d'erreur.
- Une présentation claire, cohérente, facile à utiliser et adaptée aux différentes tailles d'écran.

### Sécurité

- Mots de passe chiffrés et sessions gérées de façon sûre.
- Formulaires validés.
- Protection contre les injections et les attaques XSS, avec explication du mécanisme d'échappement utilisé.
- Contrôle des droits sur les pages et les actions privées.

## 7. Périmètre

### 7.1 MVP

- Les modules et fonctionnalités des sections 3.1 à 3.8.
- Les données de la section 4 et les règles RG-01 à RG-32.
- Les exigences d'interface et de sécurité de la section 6.
- Un jeu de données de démonstration, inséré par un script automatique, comprenant au minimum :
  - 100 étudiants ;
  - 20 formateurs ;
  - 30 formations ;
  - 200 inscriptions ;
  - plusieurs utilisateurs de rôles différents.

#### Exigences sur la base MongoDB

- La base principale est MongoDB. Elle contient au moins les collections `utilisateurs`, `etudiants`, `formateurs`, `formations` et `inscriptions`.
- Le modèle de données est conçu par l'équipe, qui justifie pour chaque relation le choix entre document imbriqué et référence.
- Les opérations `find()`, `findOne()`, `insertOne()`, `updateOne()`, `updateMany()`, `deleteOne()` et `deleteMany()` sont toutes utilisées.
- Les requêtes emploient les opérateurs `$gt`, `$gte`, `$lt`, `$lte`, `$in`, `$and`, `$or` et des expressions régulières.
- Plusieurs pipelines d'agrégation sont réalisés, avec les étapes `$match`, `$group`, `$project`, `$sort`, `$limit`, `$lookup` et `$unwind`.
- Les index comprennent au minimum : un index unique sur l'email des étudiants, un index unique sur l'email des formateurs, un index sur les formations, un index sur les inscriptions et un index composé.
- Une comparaison avec `explain("executionStats")` montre la différence entre un parcours complet (`COLLSCAN`) et une recherche par index (`IXSCAN`).

### 7.2 Hors MVP

Ces éléments correspondent aux bonus proposés par le sujet.

| Bonus | Remarque |
| --- | --- |
| Envoi d'emails | |
| Génération de PDF | |
| Export Excel ou CSV | |
| Notifications | |
| Messagerie | |
| Calendrier des formations | |
| Interface particulièrement soignée | Au-delà des exigences de la section 6. |

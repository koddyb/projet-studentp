# Cahier des charges fonctionnel

Plateforme de gestion d'une école de formation.

Document de l'équipe, établi à partir du sujet `Cahier_des_charges_Projet_Master1_MongoDB.pdf`.

## 1. Contexte et objectif

Une école veut suivre au même endroit ses étudiants, ses formateurs, ses formations et les inscriptions. La plateforme est une application web de formation en ligne, sécurisée, utilisée par plusieurs profils aux droits différents.

## 2. Types d'utilisateurs

| Rôle | Ce qu'il peut faire |
| --- | --- |
| Administrateur | Gère les comptes, les étudiants, les formateurs, les formations et les inscriptions. Accède à l'ensemble des statistiques. |
| Formateur | Voit ses formations et les étudiants qui y sont inscrits. Saisit et corrige les notes. Consulte les moyennes. |
| Étudiant | Parcourt et recherche les formations. S'inscrit et peut annuler une inscription dans le respect des règles de gestion. Consulte ses inscriptions, ses notes et sa moyenne générale. |

## 3. Modules et fonctionnalités

### 3.1 Authentification et comptes

- Se connecter et se déconnecter, avec une session sécurisée.
- Conserver les mots de passe uniquement sous forme chiffrée.
- Attribuer un rôle à chaque utilisateur et réserver les pages privées aux rôles autorisés.
- Gestion des comptes utilisateurs par l'administrateur.

### 3.2 Étudiants

- Lister, ajouter, consulter la fiche, modifier et supprimer.
- Rechercher et filtrer par niveau.

### 3.3 Formateurs

- Lister, ajouter, modifier et supprimer.
- Rechercher.
- Afficher les formations d'un formateur.

### 3.4 Formations

- Lister, créer, consulter, modifier et supprimer.
- Rechercher, filtrer et trier.

### 3.5 Inscriptions

- Inscrire un étudiant à une formation.
- Afficher et annuler une inscription.
- Retrouver les inscriptions d'un étudiant.
- Afficher les étudiants d'une formation.

### 3.6 Notes

- Attribuer et modifier la note d'un étudiant pour une formation.
- Consulter les notes et les moyennes, selon le rôle.

### 3.7 Recherche et filtrage

Ces fonctions sont transverses : elles sont détaillées dans les modules Étudiants, Formateurs, Formations et Inscriptions.

### 3.8 Tableau de bord et statistiques

- Nombre total d'étudiants, de formateurs, de formations et d'inscriptions.
- Inscriptions par formation.
- Formations par catégorie.
- Prix moyen des formations.
- Note moyenne générale.
- Les 5 formations qui comptent le plus d'inscriptions.
- Les 5 meilleurs étudiants.
- Au moins trois de ces statistiques sous forme de graphiques.

## 4. Données minimales à gérer

| Objet | Informations |
| --- | --- |
| Étudiant | Nom, prénom, email (unique), niveau, date de création, statut. |
| Formateur | Nom, prénom, email (unique), spécialité, statut. |
| Formation | Titre, description, catégorie, prix, durée, capacité maximale, formateur responsable, date de début, date de fin, statut. |
| Inscription | Étudiant concerné, formation concernée, date d'inscription, statut, note (facultative). |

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
- Les données de la section 4 et les règles RG-01 à RG-10.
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

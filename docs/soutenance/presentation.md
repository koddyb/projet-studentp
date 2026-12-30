<!--
Soutenance : 30 minutes = 5 (contexte) + 15 (démonstration) + 10 (questions).

0:00  Adalbert  diapositives 1 à 4    3 min
3:00  Leo       diapositives 5 et 6   2 min
5:00  Leo       démonstration         5 min  (diapositive 7 affichée au passage)
10:00 Koddy     démonstration         6 min
16:00 Adalbert  démonstration         4 min  (termine sur la diapositive 8)
20:00 Tous      questions            10 min  (diapositive 9)

Les diapositives 10 à 12 ne sont pas présentées : elles servent d'appui pendant
les questions. Les annexes sont des captures de secours pour la démonstration.
Script détaillé : demonstration.md. Questions préparées : questions.md.
Séparateur de diapositives : une ligne de trois tirets. Notes : commentaires.
-->

# Gestion de formations

Une application web avec MongoDB

**MBOUDOU Adalbert**<br/>
**MONGUE TEUKEU Leo**<br/>
**KADJI YI TAGOUO Borman Junior Koddy**

Master 1 · Projet MongoDB · Décembre 2026

<!--
Adalbert, 0:20.
Bonjour. Nous présentons notre application de gestion de formations.
Je commence par le contexte et les besoins. Leo présente le modèle et
l'architecture. Ensuite, nous faisons la démonstration à trois.
-->

---

## Du TP à une application complète

- **Avant** : des opérations MongoDB et une première exploitation en PHP
- **Demandé** : une application web complète et sécurisée
- **Livré** : une interface, une API et une base, lancées avec Docker
- **Données** : 100 étudiants, 20 formateurs, 30 formations, 200 inscriptions, toutes fictives

<!--
Adalbert, 0:50.
Une école veut gérer ses étudiants, ses formateurs, ses formations et les
inscriptions au même endroit. Le TP s'arrêtait à des opérations sur la base et
à un début de PHP. Ici, il faut une vraie application, utilisée par plusieurs
types de personnes. MongoDB est imposé. Le langage et le framework sont libres.
-->

---

## Trois rôles, trois besoins

| Rôle | Son besoin | Sa limite |
| --- | --- | --- |
| **Administrateur** | Gérer le catalogue et les profils, décider des inscriptions | Suppressions contrôlées |
| **Formateur** | Suivre ses inscrits et les noter | Ses formations seulement |
| **Étudiant** | S'inscrire et suivre ses résultats | Ses données seulement |

<!--
Adalbert, 0:50.
L'administrateur gère tout, mais il ne peut pas supprimer une formation qui a
des inscriptions en cours. Le formateur note uniquement ses propres étudiants.
L'étudiant ne voit que ses inscriptions et ses notes.
-->

---

## Quatre difficultés dans le sujet

1. Des droits qui dépendent **de la donnée**, pas seulement du rôle
2. Une capacité respectée, même avec **deux demandes au même instant**
3. Un **historique** à conserver : une note ne disparaît pas
4. Des relations **sans clé étrangère**

<!--
Adalbert, 1:00.
Ces quatre points ont guidé notre conception.
Deux formateurs ont le même rôle, mais pas les mêmes étudiants.
Deux étudiants peuvent demander la dernière place en même temps.
On refuse de supprimer ce qui porte une note ou une inscription en cours.
Et MongoDB ne vérifie pas les liens entre collections : c'est notre API qui le
fait. Leo vous montre comment.
-->

---

## Cinq collections, reliées par des références

```mermaid
flowchart LR
    E["<b>etudiants</b><br/>nom, niveau"]
    T["<b>formateurs</b><br/>nom, spécialité"]
    U["<b>utilisateurs</b><br/>email, rôle"]
    F["<b>formations</b><br/>capacité, dates"]
    I["<b>inscriptions</b><br/>statut, note"]
    E ---|même _id| U
    T ---|même _id| U
    E ---|etudiantId| I
    T ---|formateurId| F
    F ---|formationId| I
```

Index unique `etudiantId + formationId` : pas de double inscription

<!--
Leo, 1:00.
Le compte et le profil sont séparés, mais ils partagent le même identifiant.
L'inscription est une collection à part : elle a son propre cycle de vie, elle
porte la note, et on la cherche par étudiant et par formation. Imbriquée dans
la formation, elle ferait grossir le document.
MongoDB n'a pas de clé étrangère : nos services vérifient les références.
-->

---

## Une seule porte vers la base : l'API

```mermaid
flowchart LR
    N["Navigateur"]
    X["<b>Next.js</b><br/>pages"]
    A["<b>Spring Boot</b><br/>API et règles"]
    M[("<b>MongoDB 7</b><br/>replica set")]
    N -->|pages| X
    N -->|JSON + cookie| A
    A -->|Spring Data| M
```

Le replica set est nécessaire pour les **transactions**

<!--
Leo, 1:00.
Next.js sert les pages. Ensuite, le navigateur appelle l'API en JSON.
L'interface ne parle jamais à MongoDB. Les droits et les règles sont donc à un
seul endroit : l'API.
La session est un jeton JWT dans un cookie HttpOnly : JavaScript ne peut pas le
lire. MongoDB tourne en replica set à un seul membre, car les transactions
l'exigent.
-->

---

# Démonstration

**Leo** : connexion, droits, formations, profils

**Koddy** : inscriptions, dernière place, notes, tests et Git

**Adalbert** : tableau de bord, agrégations, index

<!--
Leo 5 min, puis Koddy 6 min, puis Adalbert 4 min.
Afficher cette diapositive quelques secondes, puis passer au navigateur.
Suivre demonstration.md.
En cas de panne : captures de secours en annexe, après la diapositive 12.
-->

---

## Bilan : ce qui marche, ce qui manque

**Tenu** : les modules obligatoires, avec des règles appliquées par l'API et testées à chaque PR

**À améliorer**

- Certaines actions n'ont pas encore d'écran : elles passent par l'API
- Tentatives de connexion non limitées, jeton non révoqué à la déconnexion
- Aucune PR approuvée avant sa fusion

<!--
Adalbert, 0:30, à la fin de la démonstration.
Nous connaissons nos limites. L'API est plus complète que l'interface.
Avant une mise en production, il faudrait limiter les tentatives de connexion
et révoquer les jetons. Dans l'équipe, la revue croisée n'a pas fonctionné
comme prévu : il faudrait protéger la branche main pour l'imposer.
-->

---

# Merci, à vos questions

github.com/koddyb/projet-studentp

<!--
Tous, 10 min. Réponses préparées dans questions.md.
Garder ouverts : l'éditeur, le terminal et un shell mongosh.
-->

---

## Appui · La dernière place

```mermaid
flowchart LR
    A["Étudiant A"] --> C["Compteur de<br/>la formation + 1"]
    B["Étudiant B"] --> C
    C -->|gagne| P["Compter,<br/>puis insérer"]
    C -->|perd| R["Réponse 409"]
```

Les deux écrivent **le même document** : MongoDB détecte le conflit

<!--
Appui pour les questions, Koddy.
Code : InscriptionService.create et lockFormation.
Une transaction seule ne suffit pas : deux insertions de documents différents
ne sont pas en conflit. Le compteur _inscriptionRevision crée ce conflit.
Test : concurrentRequestsCannotExceedTheLastPlace.
-->

---

## Appui · Des index mesurés avec explain

| Documents examinés | Sans index | Avec index |
| --- | ---: | ---: |
| Formations d'une catégorie | 30 | **8** |
| Inscriptions d'une formation | 200 | **7** |
| Une inscription précise | 200 | **1** |

Statistiques du tableau de bord : calculées **par MongoDB**, pas en Java

<!--
Appui pour les questions, Adalbert.
Source : rapport, section 7, et db/queries/explain.js. Mesures faites sur le
jeu de démonstration non modifié : elles changent un peu après la démonstration.
Exception à citer si on la demande : la moyenne de l'étudiant (Mes notes) est
calculée en Java, à partir des notes déjà lues.
-->

---

## Appui · Tests et travail en équipe

| Tests en CI | Réussis | Git | Nombre |
| --- | ---: | --- | ---: |
| JUnit | **203 / 203** | PR fusionnées | **40** |
| Playwright | **58 / 58** | Commits hors fusions | **176** |

- 30 tests Playwright utilisent l'API réelle, 28 une API simulée
- Une branche par tâche, puis une pull request

Au commit de référence du rapport (3088f53, 27 décembre)

<!--
Appui pour les questions, Koddy.
Chiffres du rapport, sections 9 et 11, arrêtés au 27 décembre 2026, commit
3088f53. Dire « au commit de référence du rapport » : l'historique a continué.
-->

---

## Annexe · Tableau de bord administrateur

![Tableau de bord : totaux et graphiques](../rapport/captures/admin-tableau-de-bord.png)

<!-- Secours : étapes L1 et A1. -->

---

## Annexe · Catalogue des formations

![Catalogue avec recherche, filtres et tri](../rapport/captures/admin-formations.png)

<!-- Secours : étapes L3 à L5. -->

---

## Annexe · Demande d'inscription

![Fiche d'une formation avec le bouton S'inscrire](../rapport/captures/etudiant-formation.png)

<!-- Secours : étape K1. -->

---

## Annexe · Validation des demandes

![Demandes en attente avec les boutons Valider et Refuser](../rapport/captures/admin-inscriptions.png)

<!-- Secours : étape K3. -->

---

## Annexe · Saisie des notes

![Champ de note par ligne pour le formateur](../rapport/captures/formateur-notes.png)

<!-- Secours : étape K5. -->

---

## Annexe · Vues de l'étudiant sur mobile

![Mes notes et tableau de bord sur un petit écran](../rapport/captures/etudiant-mobile.png)

<!-- Secours : étape K6. -->

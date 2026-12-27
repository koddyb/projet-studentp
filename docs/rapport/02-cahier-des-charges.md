# 2. Cahier des charges fonctionnel

Cette section résume le
[cahier des charges complet](../cahier-des-charges-fonctionnel.md), qui énonce
32 règles de gestion numérotées RG-01 à RG-32. Le diagramme des cas
d'utilisation se trouve dans [cas-utilisation.md](../cas-utilisation.md).

## Acteurs et droits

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

## Modules fonctionnels

- **Comptes** : création d'un compte étudiant, connexion, déconnexion, rôles,
  activation et désactivation.
- **Étudiants, formateurs et formations** : ajout, consultation, modification,
  suppression contrôlée, recherche, filtres et tri.
- **Inscriptions et notes** : demande, validation, refus, annulation, saisie et
  correction des notes, moyenne.
- **Tableau de bord** : totaux, répartitions, moyennes et classements, dont une
  partie en graphiques ([section 6](./06-pipelines.md)).

## Cycle de vie d'une inscription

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

## Principales règles de gestion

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

## Exigences non fonctionnelles

L'interface doit être claire et adaptée aux petits écrans, avec des messages de
confirmation et d'erreur. La sécurité est traitée dans la
[section 8](./08-securite.md) et les index dans la [section 7](./07-index.md).
Un script rejouable crée au moins 100 étudiants, 20 formateurs, 30 formations et
200 inscriptions.

## Écarts entre l'API et l'interface

L'API couvre toutes les actions du tableau des droits. Certaines n'ont pas
encore d'écran dans `frontend/src` et passent uniquement par l'API :

- lister les comptes, en désactiver ou en réactiver un ;
- supprimer un étudiant ou un formateur ;
- consulter les formations d'un formateur choisi, ou son propre profil ;
- filtrer les inscriptions par étudiant ou par formation ;
- pour l'administrateur : inscrire un étudiant, annuler une inscription, saisir
  une note, consulter le relevé d'un étudiant (ses notes et sa moyenne).

Ces écrans constituent une évolution directe, sans changement de l'API.

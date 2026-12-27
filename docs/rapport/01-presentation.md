# 1. Présentation du projet

## Contexte

Une école souhaite gérer sur une même plateforme web ses étudiants, ses
formateurs, ses formations et les inscriptions. Le TP précédent se limitait à
des opérations sur MongoDB et à une première exploitation en PHP. Le projet
demande d'aller plus loin : une application complète et sécurisée, utilisable
par plusieurs catégories d'utilisateurs.

MongoDB est imposé ; le langage et le framework sont libres, après validation de
l'enseignant. Le projet est réalisé par trois étudiants, avec des données
uniquement fictives.

## Analyse des besoins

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

## Objectifs retenus

- Couvrir tous les modules obligatoires du sujet.
- Placer les règles de gestion et les droits dans l'API, pour qu'ils
  s'appliquent quel que soit le client.
- Fournir une installation reproductible, avec Docker Compose et un script de
  peuplement (`db/seed/seed.js`).
- Vérifier les règles par des tests automatisés, exécutés à chaque pull request
  (`.github/workflows/ci.yml`).

Parmi les bonus proposés par le sujet, le projet comprend une API REST, une
exécution sous Docker et des tests automatisés. Les autres sont hors périmètre.

Le besoin est détaillé dans le [cahier des charges](./02-cahier-des-charges.md)
et les choix techniques dans l'[architecture](./04-architecture.md).

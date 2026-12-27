# Modèle de données MongoDB

Ce document décrit le modèle des cinq collections de la base `formation`.
Les collections, l'utilisateur applicatif et les index sont créés par
[`db/init/01-init.js`](../db/init/01-init.js) sur un volume vide. Les documents
Java sont définis dans
[`domain`](../backend/src/main/java/fr/iris/formation/domain) ; les relations et
les règles de gestion sont contrôlées par les services de l'API. Les DTO
exposent les identifiants sous forme de chaînes et jamais le hachage du mot de
passe.

## Conventions

- Chaque `_id` est un `ObjectId` généré par MongoDB. Les références sont aussi
  stockées en `ObjectId`, pas sous forme de chaînes.
- Les dates sont des `Date` BSON, en UTC. Les prix et les notes utilisent
  `Decimal128` pour éviter les erreurs de calcul en virgule flottante.
- Les champs sont obligatoires sauf indication contraire. Les chaînes sont
  non vides après suppression des espaces aux extrémités.
- Les emails sont normalisés de la même façon à la création, à la modification
  et à la recherche : espaces extérieurs supprimés et lettres en minuscules.
  Les index uniques existants portent sur la valeur effectivement stockée.
- Les références ne sont pas des clés étrangères MongoDB : les services doivent
  vérifier leur existence et préserver leur cohérence.

## Relations

```mermaid
erDiagram
    UTILISATEURS ||--o| ETUDIANTS : "meme _id pour ETUDIANT"
    UTILISATEURS ||--o| FORMATEURS : "meme _id pour FORMATEUR"
    FORMATEURS ||--o{ FORMATIONS : "responsable"
    ETUDIANTS ||--o{ INSCRIPTIONS : "concerne"
    FORMATIONS ||--o{ INSCRIPTIONS : "contient"
```

Un compte `ETUDIANT` possède exactement un profil étudiant, un compte
`FORMATEUR` exactement un profil formateur et un compte `ADMIN` aucun des deux.
Le profil partage l'`_id` du compte ; les références vers un étudiant ou un
formateur pointent vers l'`_id` de son profil. L'index `_id` de chaque collection
empêche plusieurs profils du même type pour un compte. Le rôle et la présence du
bon profil restent contrôlés par les services.

Les profils sont séparés des comptes : les données d'authentification ne sont
pas nécessaires aux listes métier et chaque profil possède ses propres champs.
Ils ne sont pas imbriqués dans le compte pour conserver les cinq collections
imposées et les index email existants. `email` est dupliqué dans le profil afin
de respecter ces index : sa valeur est identique à celle du compte. Les services
de création, modification et suppression doivent maintenir le compte et son
profil cohérents, y compris en cas d'échec ; les index de collections différentes
ne garantissent pas cette cohérence. L'email du compte, unique parmi tous les
rôles, fait autorité pour RG-11.

Le statut est stocké uniquement dans le compte : une lecture de profil récupère
donc son statut depuis `utilisateurs`. Cela évite deux statuts contradictoires
lors d'une désactivation.

Une formation référence son formateur au lieu de copier son profil. Les
inscriptions constituent une collection séparée et référencent étudiant et
formation : leur nombre est variable, elles sont recherchées des deux côtés et
l'index composé garantit l'unicité de la paire. La note est un champ optionnel
de l'inscription, car elle appartient à cette relation et ne nécessite pas de
collection indépendante.

## `utilisateurs`

| Champ | Type BSON | Description |
| --- | --- | --- |
| `_id` | `ObjectId` | Identifiant du compte. |
| `email` | `String` | Email normalisé, unique pour tous les rôles. |
| `motDePasseHash` | `String` | Hachage BCrypt ; jamais de mot de passe en clair. |
| `role` | `String` | `ADMIN`, `FORMATEUR` ou `ETUDIANT`. |
| `statut` | `String` | `ACTIF` ou `INACTIF` ; un compte inactif ne peut pas se connecter. |
| `dateCreation` | `Date` | Date de création du compte. |

Index existants : `_id` unique et `email` unique.

## `etudiants`

| Champ | Type BSON | Description |
| --- | --- | --- |
| `_id` | `ObjectId` | Identique à l'`_id` du compte de rôle `ETUDIANT`. |
| `nom` | `String` | Nom de l'étudiant. |
| `prenom` | `String` | Prénom de l'étudiant. |
| `email` | `String` | Copie normalisée de l'email du compte. |
| `niveau` | `String` | `L1`, `L2`, `L3`, `M1` ou `M2`. |

La date de création et le statut de l'étudiant sont ceux de son compte.
Index existants : `_id` unique et `email` unique.

## `formateurs`

| Champ | Type BSON | Description |
| --- | --- | --- |
| `_id` | `ObjectId` | Identique à l'`_id` du compte de rôle `FORMATEUR`. |
| `nom` | `String` | Nom du formateur. |
| `prenom` | `String` | Prénom du formateur. |
| `email` | `String` | Copie normalisée de l'email du compte. |
| `specialite` | `String` | Spécialité du formateur. |

Le statut du formateur est celui de son compte.
Index existants : `_id` unique et `email` unique.

## `formations`

| Champ | Type BSON | Description |
| --- | --- | --- |
| `_id` | `ObjectId` | Identifiant de la formation. |
| `titre` | `String` | Titre de la formation. |
| `description` | `String` | Description de la formation. |
| `categorie` | `String` | Catégorie utilisée pour les filtres et statistiques. |
| `niveau` | `String` | Niveau visé : `L1`, `L2`, `L3`, `M1` ou `M2`. |
| `prix` | `Decimal128` | Prix en euros, supérieur ou égal à zéro. |
| `dureeHeures` | `Int32` | Durée en heures, strictement positive. |
| `capaciteMax` | `Int32` | Nombre maximal de places, strictement positif. |
| `formateurId` | `ObjectId` | Référence vers `formateurs._id`. |
| `dateDebut` | `Date` | Début de la formation. |
| `dateFin` | `Date` | Fin de la formation, postérieure au début. |
| `statut` | `String` | `BROUILLON`, `OUVERTE`, `TERMINEE` ou `ANNULEE`. |

Index existants : `_id` unique, `categorie` et `formateurId`.
Une nouvelle affectation exige un formateur actif. Une formation ouverte
accepte les demandes d'inscription ; ses changements de statut appliquent
les règles RG-30 à RG-32.

## `inscriptions`

| Champ | Type BSON | Description |
| --- | --- | --- |
| `_id` | `ObjectId` | Identifiant de l'inscription. |
| `etudiantId` | `ObjectId` | Référence vers `etudiants._id`. |
| `formationId` | `ObjectId` | Référence vers `formations._id`. |
| `dateInscription` | `Date` | Date de la demande d'inscription. |
| `statut` | `String` | `EN_ATTENTE`, `CONFIRMEE` ou `ANNULEE`. |
| `note` | `Decimal128`, optionnel | Note de 0 à 20 inclus ; absent tant qu'aucune note n'a été saisie. |

Index existants : `_id` unique, `formationId` et index composé unique
`{ etudiantId: 1, formationId: 1 }`. L'index composé couvre aussi les recherches
par `etudiantId` seul. Une réinscription après annulation réactive le même
document plutôt que d'en créer un autre ; elle est refusée si ce document porte
déjà une note.

Les inscriptions `EN_ATTENTE` et `CONFIRMEE` occupent une place ; une annulation
libère cette place. Le contrôle de capacité doit rester correct pour des demandes
simultanées : un simple comptage suivi d'une insertion ne suffit pas. Le choix
du mécanisme de concurrence doit tenir compte du déploiement MongoDB utilisé.
L'API utilise des transactions sur un replica set et incrémente le champ technique
`_inscriptionRevision` sur la formation avant de compter ses inscriptions. Les
créations et transitions d'inscription ainsi que les modifications et suppressions
de formation doivent continuer à écrire le document de formation dans la même
transaction afin de détecter les accès concurrents. Une création ou une validation
écrit aussi le profil et le compte étudiant pour détecter les modifications ou
suppression concurrentes. Ces champs techniques ne sont pas exposés par l'API ;
un conflit de transaction sur une inscription renvoie `409` et peut être réessayé.
Seule une inscription
confirmée peut être notée. Les suppressions et transitions de statut doivent
respecter RG-18 à RG-21 et RG-30 à RG-32.

## Correspondance avec l'API

Les endpoints et les DTO sont définis par le
[contrat d'API](api-contract.md). Les champs métier communs aux DTO et aux
documents portent les noms ci-dessus, notamment `formateurId`, `etudiantId`,
`formationId`, `dureeHeures` et `capaciteMax`. Les DTO ne sont pas des documents
MongoDB : ils peuvent inclure des données issues de plusieurs collections, par
exemple `statut` et `dateCreation` sur une fiche étudiant. `motDePasseHash` reste
strictement interne.

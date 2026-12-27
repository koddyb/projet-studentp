# 3. Modélisation des données

## Choix des collections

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

## Documents et types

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

## Intégrité et concurrence

La création ou la mise à jour d'un compte et de son profil utilise une
transaction pour maintenir les champs dupliqués cohérents. Les opérations
d'inscription sont transactionnelles sur un replica set. Pour éviter qu'une
lecture de capacité soit suivie d'écritures concurrentes incohérentes, le
service incrémente `_inscriptionRevision` sur la formation avant de compter les
inscriptions actives ; les transitions d'inscription et les opérations
concernées sur les formations écrivent également dans la transaction.
Une demande et une validation incrémentent aussi ce champ sur le profil et le
compte de l'étudiant. Ce champ technique n'est pas exposé dans les réponses API.
Le raisonnement est présenté dans la [section 4](./04-architecture.md).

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
[section 2](./02-cahier-des-charges.md).

## Requêtes implémentées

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
[Index et plans d'exécution](./07-index.md).

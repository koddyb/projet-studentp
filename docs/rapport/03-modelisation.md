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
`titre`, `categorie`, `niveau`, `prix`, `dureeHeures`, `capaciteMax`,
`formateurId`, `dateDebut`, `dateFin` et `statut`. Une inscription conserve
`etudiantId`, `formationId`, `dateInscription`, `statut` et une note optionnelle.
Les conversions en DTO exposent les identifiants sous forme de chaînes et ne
révèlent aucune donnée d'authentification.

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
L'identifiant et le champ technique ne sont pas exposés dans les réponses API.

## Requêtes implémentées

La liste des formations est construite dans `FormationService.listForFormateur`.
La recherche utilisateur est traitée comme texte littéral par
`Pattern.quote`, puis appliquée au titre ou à la description ; les filtres
catégorie, niveau, statut et formateur s'ajoutent à la même requête MongoDB.
Le total est calculé avec `mongo.count`, puis le résultat est trié, paginé et
converti en DTO avec `mongo.find`.

La liste des étudiants dans `EtudiantService.list` joint le compte au profil
par `_id` (`$lookup` puis `$unwind`), garde les comptes de rôle `ETUDIANT` et
applique ensuite recherche littérale, niveau et statut. Le tri, le décalage et
la limite sont appliqués après le calcul du nombre de résultats.

Ces choix et les index sont détaillés dans le
[modèle de données](../modele-donnees.md) et dans la section
[Index et plans d'exécution](./07-index.md).

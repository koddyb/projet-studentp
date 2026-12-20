# 6. Pipelines d'agrégation

Les agrégations des statistiques sont exécutées côté MongoDB par
`StatsService` avec `MongoTemplate`. Les réponses sont mappées vers des DTO ;
les calculs ne sont pas refaits en mémoire dans Java. Les inscriptions et les
notes des statistiques correspondantes ne comptent que les inscriptions
`CONFIRMEE`, conformément à RG-29.

## Exemples réellement utilisés

### Inscriptions confirmées par formation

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

### Top 5 des formations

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

### Top 5 des étudiants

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

## Autres statistiques

- `totaux` lance un `$count` par collection ; pour les inscriptions, un `$match`
  conserve d'abord celles de statut `CONFIRMEE`.
- `formationsParCategorie` applique `$group`, `$project` et `$sort`.
- `prixMoyen` et `moyenneGenerale` appliquent `$group` avec `$avg`, puis
  projettent le résultat arrondi. Sans données, la réponse utilise `null`.
- `mesFormations` filtre d'abord les formations par identifiant du formateur,
  puis utilise `$lookup` pour calculer le nombre d'inscriptions confirmées et
  la moyenne de leurs notes.
- La liste des inscriptions applique des `$match` en fonction du rôle et des
  filtres, puis un `$lookup` vers `formations` pour limiter les résultats d'un
  formateur à son propre périmètre.

Les détails complets et les règles métier sont dans
[`StatsService.java`](../../backend/src/main/java/fr/iris/formation/stats/StatsService.java)
et le [contrat API](../api-contract.md).

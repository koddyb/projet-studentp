# Index MongoDB et plans d'execution

Ce document mesure les gains apportes par les index existants sur les donnees de
demonstration chargees par `db/seed/seed.js`. Il ne cree ni ne supprime aucun
index et ne modifie aucune donnee.

## Methode

Le script [`db/queries/explain.js`](../db/queries/explain.js) utilise
`explain("executionStats")` sur trois requetes.

- Une comparaison force un `COLLSCAN` avec l'indice `$natural`.
- La meme requete est forcee sur son indice existant pour produire un `IXSCAN`.
- Le troisieme cas force l'utilisation de l'indice compose
  `{ etudiantId: 1, formationId: 1 }`.

Les chiffres ci-dessous ont ete obtenus avec MongoDB 7 dans Docker Compose.
Les temps d'execution peuvent varier entre deux executions ; les nombres de
documents et de clefs parcourus sont deterministes pour le jeu de donnees.

Pour le relancer, depuis la racine du depot, stack demarree et donnees chargees
(`make seed`) :

```bash
set -a; . ./.env; set +a
docker compose exec -T mongo mongosh --quiet -u "$MONGO_ROOT_USER" -p "$MONGO_ROOT_PASSWORD" --authenticationDatabase admin "$MONGO_DB" < db/queries/explain.js
```

## Requetes mesurees

```js
// 1. Formations d'une categorie (index categorie_1)
db.formations.find({ categorie: "Data" })

// 2. Inscriptions d'une formation (index formationId_1)
db.inscriptions.find({ formationId: ObjectId("000000000000000000000201") })

// 3. Inscription d'un etudiant a une formation (index etudiantId_1_formationId_1)
db.inscriptions.find({
  etudiantId: ObjectId("000000000000000000000001"),
  formationId: ObjectId("000000000000000000000201"),
})
```

Le script execute chaque requete deux fois avec `hint` : `{ $natural: 1 }`
(COLLSCAN), puis l'index indique (IXSCAN).

## Jeux de donnees

Apres un seul appel ou plusieurs appels rejouables de `make seed` :

| Collection | Documents |
| --- | ---: |
| `utilisateurs` | 121 |
| `etudiants` | 100 |
| `formateurs` | 20 |
| `formations` | 30 |
| `inscriptions` | 200 |

## Resultats

Les valeurs sont celles affichees par `explain.js`. Les durees
(`executionTimeMillis`) ne sont pas relevees ici : elles sont a mesurer.

| Requete | Mode | Clefs parcourues | Documents parcourus | Documents retournes | Duree (ms) |
| --- | --- | ---: | ---: | ---: | ---: |
| `formations { categorie: "Data" }` | COLLSCAN | 0 | 30 | 8 | à mesurer |
| `formations { categorie: "Data" }` | IXSCAN `categorie_1` | 8 | 8 | 8 | à mesurer |
| `inscriptions { formationId: ... }` | COLLSCAN | 0 | 200 | 7 | à mesurer |
| `inscriptions { formationId: ... }` | IXSCAN `formationId_1` | 7 | 7 | 7 | à mesurer |
| `inscriptions { etudiantId: ..., formationId: ... }` | COLLSCAN | 0 | 200 | 1 | à mesurer |
| `inscriptions { etudiantId: ..., formationId: ... }` | IXSCAN compose `{ etudiantId: 1, formationId: 1 }` | 1 | 1 | 1 | à mesurer |

## Analyse

Sur les petites collections de demonstration, le gain absolu peut rester faible,
mais les plans montrent la propriete attendue :

- `categorie_1` restreint la lecture des formations a 8 documents.
- `formationId_1` restreint les inscriptions de 200 a 7 documents pour une
  formation.
- `{ etudiantId: 1, formationId: 1 }` transforme une lecture complete de la
  collection en une unique cle composee. Il couvre aussi les recherches portant
  uniquement sur `etudiantId`, grace au prefixe gauche de l'indice.

Ces comparaisons ne justifient aucun nouvel index : aucun index n'est cree,
modifie ou supprime par cette tâche. Les index analyses sont ceux de
`db/init/01-init.js`.

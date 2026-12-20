# 7. Index MongoDB et mesure des plans

Les index de production locale sont créés par `db/init/01-init.js` au premier
démarrage sur un volume vide. La tâche de mesure ne les modifie pas. Les
annotations des documents Java déclarent les index correspondant aux mêmes
champs.

## Index en place

| Collection | Index | Usage |
| --- | --- | --- |
| `utilisateurs` | `{ email: 1 }`, unique | Recherche d'un compte et unicité des e-mails tous rôles confondus. |
| `etudiants` | `{ email: 1 }`, unique | Unicité et recherche d'e-mail du profil. |
| `formateurs` | `{ email: 1 }`, unique | Unicité et recherche d'e-mail du profil. |
| `formations` | `{ categorie: 1 }` | Filtre de catégorie et agrégations par catégorie. |
| `formations` | `{ formateurId: 1 }` | Formations attribuées à un formateur. |
| `inscriptions` | `{ formationId: 1 }` | Inscriptions d'une formation. |
| `inscriptions` | `{ etudiantId: 1, formationId: 1 }`, unique | Unicité étudiant/formation et recherche par préfixe étudiant. |

Toutes les collections ont également leur index `_id` standard.

## Méthode de comparaison

`db/queries/explain.js` exécute trois requêtes avec
`explain("executionStats")`. Pour chaque filtre, il compare un parcours complet
forcé par `.hint({ $natural: 1 })` avec l'index existant forcé par son hint.
Il imprime le stage, les résultats (`nReturned`), les clés et documents examinés
et le temps mesuré (`executionTimeMillis`). Le troisième cas mesure l'index
composé. Le script ne contient aucune écriture.

Les nombres ci-dessous sont ceux consignés dans
[`docs/index-performances.md`](../index-performances.md), sur le jeu de
démonstration : 30 formations et 200 inscriptions. Les comptes d'examens sont
déterministes pour ces fixtures ; le temps en millisecondes dépend de
l'environnement et n'est pas repris comme valeur fixe.

| Requête | Plan | Clés examinées | Documents examinés | Résultats |
| --- | --- | ---: | ---: | ---: |
| `formations { categorie: "Data" }` | `COLLSCAN` | 0 | 30 | 8 |
| `formations { categorie: "Data" }` | `IXSCAN categorie_1` | 8 | 8 | 8 |
| `inscriptions { formationId: ... }` | `COLLSCAN` | 0 | 200 | 7 |
| `inscriptions { formationId: ... }` | `IXSCAN formationId_1` | 7 | 7 | 7 |
| `inscriptions { etudiantId: ..., formationId: ... }` | `COLLSCAN` | 0 | 200 | 1 |
| `inscriptions { etudiantId: ..., formationId: ... }` | `IXSCAN etudiantId_1_formationId_1` | 1 | 1 | 1 |

## Interprétation et limites

Le filtre de catégorie examine 8 documents au lieu de 30 ; le filtre
`formationId` en examine 7 au lieu de 200 ; la recherche sur la paire
étudiant/formation examine une seule clé et un seul document. L'index composé
est unique : il sert donc à la fois la performance de la recherche et la règle
qui interdit à un étudiant deux inscriptions à une même formation.

Le jeu d'essai reste petit ; le temps absolu peut être inférieur à la résolution
de mesure et les résultats de latence varient. Les nombres de clés et documents
parcourus illustrent mieux l'effet des index ici. Le script est rejouable sur le
seed et sert à mesurer un plan sans ajouter d'index ni modifier de données.

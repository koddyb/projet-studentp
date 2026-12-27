# 11. Tests réalisés

Les tests vérifient deux niveaux : les règles de l'API avec JUnit, et le parcours
dans le navigateur avec Playwright. Les résultats cités sont ceux de la CI GitHub
sur le commit `3088f53` de `main`
([exécution 52161336826](https://github.com/koddyb/projet-studentp/actions/runs/52161336826)).

| Suite | Tests exécutés | Réussis | Échecs |
| --- | ---: | ---: | ---: |
| JUnit (backend) | 203 | 203 | 0 |
| Playwright (application complète) | 58 | 58 | 0 |

Les commandes de comptage se lancent sur le commit `3088f53` :

```bash
# Results, read from the CI log
gh run view 52161336826 --log | grep -E "Tests run: 203|58 passed"
# JUnit test methods: 120 (a parameterized method runs several times)
grep -rhE '^\s*@(Test|ParameterizedTest)\b' backend/src/test --include='*.java' | wc -l
# Playwright tests: 58
cd e2e && npm ci && npx playwright test --list | tail -1
```

## Tests JUnit

Les 19 classes de test sont dans `backend/src/test`. La plupart démarrent
l'application Spring et envoient des requêtes à l'API, avec un vrai MongoDB. Les
autres testent une classe isolée ou l'accès aux collections.

Le document [tests-regles.md](../tests-regles.md) relie chaque règle essentielle
aux méthodes qui la vérifient. Par exemple,
`concurrentRequestsCannotExceedTheLastPlace` envoie deux demandes simultanées pour
la dernière place et vérifie qu'une seule est acceptée. `studentsOnlySeeTheirOwnGrades`
vérifie qu'un étudiant reçoit `403` pour les notes d'un autre.

## Tests Playwright

Les tests de `e2e/tests` pilotent le navigateur Chromium. Deux approches se
complètent :

| Fichiers | Sujet | API réelle | API simulée |
| --- | --- | ---: | ---: |
| `regles/` (4 fichiers) | Comptes, inscriptions, notes et suppressions | 19 | 0 |
| `auth`, `smoke`, `formations`, `personnes` | Connexion, création de compte, accès par rôle | 8 | 0 |
| `inscriptions` | Écrans des inscriptions et des notes | 2 | 8 |
| `dashboard` | Tableau de bord | 1 | 5 |
| `navigation` | Menu, clavier, petits écrans et notifications | 0 | 15 |
| **Total** | | **30** | **28** |

Les scénarios de `regles/` rejouent les règles de gestion sur l'application
complète : double inscription, dernière place, annulation après le début, note
hors bornes, ou suppression d'une formation qui a des inscriptions. Les sélecteurs
communs sont regroupés dans des objets de page (`e2e/pages`).

## Données et nettoyage

- **JUnit** : la CI crée une base vide, avec les index uniques sur l'email. Les
  tests qui écrivent retirent ce qu'ils ont créé ; ceux des statistiques
  s'exécutent dans une transaction annulée à la fin.
- **Playwright, `regles/`** : chaque scénario crée ses comptes et ses formations
  avec un nom unique, puis les supprime par l'API, même après un échec. Les
  notes du jeu de démonstration modifiées par un test sont remises à leur valeur.

## Intégration continue

Après les tests du backend et le contrôle du frontend, la CI construit
l'application avec Docker Compose, charge le jeu de démonstration (`make seed`),
puis lance Playwright. Un test Playwright en échec est relancé une fois ; aucune
relance n'a été nécessaire dans l'exécution citée.

## Limites

- Les 28 tests avec API simulée vérifient l'interface, pas l'accord avec l'API
  réelle.
- Au commit de référence, cinq anciens tests Playwright laissent chacun un compte
  fictif dans la base (issue #72).
- Sans `TEST_MONGODB_URI`, `make test` écrit dans la base de développement
  (issue #79).
- Seul Chromium est testé. La couverture du code et la tenue en charge ne sont
  pas mesurées.

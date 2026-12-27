# 9. Travail en équipe et utilisation de Git

Les chiffres de cette section sont arrêtés au **27 décembre 2026**, au commit
`3088f53` de `main` (fusion de la PR #83). Les commandes utilisées figurent en
fin de section.

## Organisation

Le code est hébergé dans le dépôt GitHub `koddyb/projet-studentp`. Le travail a
été découpé en 32 fiches (`docs/taches/`), qui précisent le périmètre, les
dépendances et les critères d'acceptation. Toutes sauf T-001 et T-003 ont une
issue GitHub, qui indique le responsable et l'état de la tâche. Les 12 autres
issues (#69 à #80) décrivent des améliorations relevées pendant les revues et les
tests.

L'équipe suit GitHub Flow : une branche par tâche (`feat/`, `fix/`, `docs/` ou
`chore/`), puis une pull request (PR) vers `main`. Les messages suivent les
Conventional Commits, par exemple `feat(backend): add enrollment response`.

| Élément | Nombre |
| --- | --- |
| Issues | 42 : 30 tâches, dont 28 fermées, et 12 améliorations ouvertes |
| Pull requests | 41 : 40 fusionnées, 1 fermée sans fusion (#56) |
| Commits sur `main` | 227 : 176 hors fusions et 51 commits de fusion |
| Exécutions du workflow de CI | 91 : 87 réussies, 4 en échec |

Le squelette initial (10 commits du 9 décembre) a été déposé directement sur
`main`. Tous les changements suivants sont passés par une PR.

L'équipe s'est aidée d'outils d'intelligence artificielle pour écrire une partie du code, des tests et de la documentation, dont ce rapport, et pour relire des pull requests. Les choix, la validation et la fusion des changements sont restés sous la responsabilité de l'équipe.

## Intégration continue et revues

Le workflow `.github/workflows/ci.yml` s'exécute sur les PR et sur `main`. Il
lance trois contrôles : les tests du backend, le lint et la compilation du
frontend, puis les tests Playwright sur l'application démarrée avec Docker
Compose ([section 11](./11-tests.md)). La PR #57 a été fusionnée alors que son
test Playwright échouait ; la correction a suivi dans la PR #58 ([section
10](./10-difficultes.md)).

Le guide `CONTRIBUTING.md` prévoit l'approbation de chaque PR par un autre
membre. **Aucune PR n'a été approuvée avant sa fusion.** GitHub n'enregistre
qu'une approbation, celle de la PR #82, donnée environ deux minutes après la
fusion. Les autres revues visibles sont des commentaires : 14 PR ont reçu une
revue automatique de GitHub Copilot, et la PR #34 un commentaire de son auteur.
La branche `main` n'est pas protégée, donc la règle n'était pas imposée par
l'outil. Certaines remarques automatiques ont conduit à des corrections, comme
celles de la PR #43, traitées dans la PR #45.

## Calendrier

| Fusion | PR fusionnées | Contenu principal |
| --- | --- | --- |
| 9 déc. | Aucune, commits directs | Squelette du projet, Docker Compose, CI |
| 16 déc. | 3 (#1 à #3) | Fiches de tâches, cahier des charges, suivi par issues |
| 17 déc. | 15 (#34 à #48) | Modèle de données, contrat d'API, socles, authentification, seed, API des formations et des étudiants |
| 18 déc. | 5 (#49 à #53) | API des formateurs et des inscriptions, sécurité, connexion dans l'interface |
| 19 déc. | 2 (#54, #55) | API des statistiques et des notes |
| 25 déc. | 1 (#57) | Pages des formations |
| 26 déc. | 7 (#58 à #64) | Corrections d'audit, pages des profils, tableau de bord, tests des règles |
| 27 déc. | 7 (#65 à #68, #81 à #83) | Pages des inscriptions et des notes, navigation, scénarios Playwright des règles, dates du jeu de données, sections du rapport |

## Participation de chaque membre

| Membre | Parties réalisées | PR ouvertes | Commits hors fusions |
| --- | --- | --- | --- |
| KADJI YI TAGOUO Borman Junior Koddy (`koddyb`) | Squelette initial avec Docker et CI ; fiches et cahier des charges ; socle de l'interface ; page de création de compte ; API des comptes et corrections de la suppression contrôlée ; pages des inscriptions et des notes ; navigation ; tests des règles (JUnit et Playwright) ; niveaux et dates du jeu de données ; README ; sections 1, 2, 4, 5 et 8 à 12 du rapport, corrections des sections 3, 6 et 7 | 20, toutes fusionnées : #1 à #3, #42, #44, #46, #47, #58 à #68, #81, #83 | 67 |
| MONGUE TEUKEU Leo (`leo2Teuk`) | Modèle de données, cas d'utilisation et contrat d'API ; socle du backend ; replica set MongoDB ; authentification et sécurité ; API des formations, étudiants, formateurs et inscriptions ; connexion dans l'interface ; pages des formations et des profils ; tableau de bord ; sections 3, 6 et 7 du rapport | 15, toutes fusionnées : #34 à #38, #41, #43, #45, #48 à #52, #57, #82 | 100 |
| MBOUDOU Adalbert (`AdalbertMboudou01`) | Jeu de données de démonstration ; index et plans d'exécution ; API des statistiques et des notes | 6, dont 5 fusionnées : #39, #40, #53 à #55 ; #56 fermée | 9 |

Quatre précisions aident à lire ce tableau :

- Les PR #61 et #62, ouvertes par `koddyb`, reprennent et corrigent des pages
  écrites par `leo2Teuk`. Elles contiennent 20 commits de `leo2Teuk` et 6 de
  `koddyb`, comptés chacun pour leur auteur.
- Les sections 3, 6 et 7 du rapport ont été écrites par `leo2Teuk` (PR #82), puis
  corrigées par `koddyb` (PR #83). Les sections 5 et 9 à 12 sont rédigées après le
  commit de référence : elles ne sont pas dans les totaux.
- Les 2 commits de la PR #56 d'Adalbert ne sont pas dans `main`, donc pas dans le
  total. La partie encore utile a été recréée dans la PR #60.
- Un nombre de commits dépend des habitudes de découpage. Il ne mesure ni la
  taille ni la difficulté du travail.

## Commandes utilisées

```bash
export TZ=Europe/Paris
git rev-list --count 3088f53             # total commits
git rev-list --count --merges 3088f53    # merge commits
git shortlog -sn --no-merges 3088f53     # commits per author
git log --first-parent --merges --date=local 3088f53   # merge calendar
# GitHub data: keep the items created before 2026-12-27T19:45:00Z
gh pr list --state all --limit 200 --json number,author,state,reviews,createdAt
gh issue list --state all --limit 200 --json number,state,createdAt
gh run list --workflow ci.yml --limit 300 --json conclusion,createdAt
```

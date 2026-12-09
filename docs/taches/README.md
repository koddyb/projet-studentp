# Suivi des tâches de l'équipe

Une fiche par tâche : cochez les cases au fil de l'avancement et passez le statut du tableau à « En cours » puis « Terminé ».

## Profils recommandés

- **Membre 1** : BDD et backend.
- **Membre 2** : application et sécurité.
- **Membre 3** : interface et statistiques.

Chaque tâche a un propriétaire à choisir par l'équipe ; le profil indiqué n'est qu'une recommandation.

## Revues croisées par défaut

- Membre 1 → relu par Membre 2
- Membre 2 → relu par Membre 3
- Membre 3 → relu par Membre 1

## Index des tâches

Les vagues indiquent l'ordre : une tâche démarre quand ses dépendances sont terminées.

| ID | Titre | Propriétaire | Vague | Statut |
|----|-------|--------------|-------|--------|
| [T-001](T-001-task-sheets.md) | Fiches de suivi d'équipe | à choisir (reco. Membre 3) | 0 | À faire |
| [T-002](T-002-mongo-data-model.md) | Modèle de données MongoDB | à choisir (reco. Membre 1) | 1 | À faire |
| [T-003](T-003-functional-spec.md) | Cahier des charges fonctionnel | à choisir (reco. Membre 2) | 1 | À faire |
| [T-004](T-004-use-case-diagram.md) | Diagramme de cas d'utilisation | à choisir (reco. Membre 3) | 1 | À faire |
| [T-005](T-005-api-contract.md) | Contrat d'API | à choisir (reco. Membre 2) | 1 | À faire |
| [T-006](T-006-backend-foundation.md) | Socle backend | à choisir (reco. Membre 2) | 1 | À faire |
| [T-007](T-007-frontend-foundation.md) | Socle frontend | à choisir (reco. Membre 3) | 1 | À faire |
| [T-008](T-008-mongo-documents.md) | Documents et repositories Mongo | à choisir (reco. Membre 1) | 1 | À faire |
| [T-009](T-009-seed.md) | Jeu de données de démonstration (seed) | à choisir (reco. Membre 1) | 2 | À faire |
| [T-010](T-010-auth-backend.md) | Authentification JWT backend | à choisir (reco. Membre 2) | 2 | À faire |
| [T-011](T-011-auth-frontend.md) | Authentification et routes frontend | à choisir (reco. Membre 3) | 2 | À faire |
| [T-012](T-012-api-formations.md) | API formations | à choisir (reco. Membre 1) | 3 | À faire |
| [T-013](T-013-api-etudiants.md) | API étudiants | à choisir (reco. Membre 1) | 3 | À faire |
| [T-014](T-014-api-formateurs.md) | API formateurs | à choisir (reco. Membre 1) | 3 | À faire |
| [T-015](T-015-ui-formations.md) | Pages formations | à choisir (reco. Membre 3) | 3 | À faire |
| [T-016](T-016-ui-personnes.md) | Pages étudiants et formateurs | à choisir (reco. Membre 3) | 3 | À faire |
| [T-017](T-017-api-inscriptions.md) | API inscriptions | à choisir (reco. Membre 2) | 4 | À faire |
| [T-018](T-018-api-notes.md) | API notes | à choisir (reco. Membre 2) | 4 | À faire |
| [T-019](T-019-controlled-delete.md) | Suppression contrôlée | à choisir (reco. Membre 1) | 4 | À faire |
| [T-020](T-020-api-stats.md) | API statistiques | à choisir (reco. Membre 1) | 4 | À faire |
| [T-021](T-021-ui-inscriptions.md) | Pages inscriptions et notes | à choisir (reco. Membre 3) | 4 | À faire |
| [T-022](T-022-ui-dashboard.md) | Dashboard et graphiques | à choisir (reco. Membre 3) | 4 | À faire |
| [T-023](T-023-index-performance.md) | Index et plans d'exécution (explain) | à choisir (reco. Membre 1) | 5 | À faire |
| [T-024](T-024-security-hardening.md) | Sécurité transverse | à choisir (reco. Membre 2) | 5 | À faire |
| [T-025](T-025-ui-polish.md) | Responsive, navigation et messages | à choisir (reco. Membre 3) | 5 | À faire |
| [T-026](T-026-rules-tests.md) | Tests JUnit des règles de gestion | à choisir (reco. Membre 2) | 6 | À faire |
| [T-027](T-027-e2e-scenarios.md) | Scénarios Playwright | à choisir (reco. Membre 3) | 6 | À faire |
| [T-028](T-028-readme-demo.md) | README et comptes de démo | à choisir (reco. Membre 2) | 6 | À faire |
| [T-029](T-029-report-m1.md) | Rapport : sections Membre 1 | à choisir (reco. Membre 1) | 7 | À faire |
| [T-030](T-030-report-m2.md) | Rapport : sections Membre 2 | à choisir (reco. Membre 2) | 7 | À faire |
| [T-031](T-031-report-m3.md) | Rapport : sections Membre 3 et assemblage | à choisir (reco. Membre 3) | 7 | À faire |
| [T-032](T-032-defense-slides.md) | Présentation de soutenance | à choisir (reco. Membre 1) | 7 | À faire |

## Règles Git de l'équipe

- GitHub Flow : `main` est toujours stable, tout passe par une branche et une PR.
- Branches : `feat/*`, `fix/*`, `docs/*`, `chore/*`.
- Commits : conventional commits en anglais (`feat`, `fix`, `chore`, `refactor`, `test`, `docs`), sujet de moins de 72 caractères, scope `backend`, `frontend`, `db`, `e2e` ou `docker`. Exemple : `feat(backend): add enrollment capacity check`.
- Chaque PR demande 1 review d'un autre membre, et la CI doit être verte avant le merge.
- Jamais de push direct sur `main`.
- Jamais de secret (mot de passe, `JWT_SECRET`, fichier `.env`) dans le code, les tests, les logs ou les commits. Données fictives uniquement.
- Fichiers sensibles (`package.json`, `pom.xml`, CI, Docker) : à modifier seulement par la tâche prévue, après accord de l'équipe.

# Suivi des tâches de l'équipe

Une fiche par tâche : contexte, critères d'acceptation, fichiers concernés.

**Le statut et le propriétaire d'une tâche vivent uniquement dans les [issues GitHub](https://github.com/koddyb/projet-studentp/issues)** (une issue par tâche, l'assigné en est le propriétaire). Chacun choisit librement ses tâches : voir [CONTRIBUTING.md](../../CONTRIBUTING.md).

Tâches terminées avant la mise en place des issues (faites par koddyb) : T-001 (PR #1) et T-003 (PR #2).

## Profils recommandés

- **Membre 1** : BDD et backend.
- **Membre 2** : application et sécurité.
- **Membre 3** : interface et statistiques.

Le profil indiqué sur une tâche n'est qu'une recommandation.

## Revues croisées par défaut

Suggestion entre profils ; tout autre membre que l'auteur peut relire.

- Membre 1 → relu par Membre 2
- Membre 2 → relu par Membre 3
- Membre 3 → relu par Membre 1

## Index des tâches

Les vagues indiquent l'ordre : une tâche démarre quand ses dépendances sont terminées.

| ID | Titre | Profil recommandé | Vague | Dépendances |
|----|-------|-------------------|-------|-------------|
| [T-001](T-001-task-sheets.md) | Fiches de suivi d'équipe (terminée) | Membre 3 | 0 | aucune |
| [T-002](T-002-mongo-data-model.md) | Modèle de données MongoDB | Membre 1 | 1 | aucune |
| [T-003](T-003-functional-spec.md) | Cahier des charges fonctionnel (terminée) | Membre 2 | 1 | aucune |
| [T-004](T-004-use-case-diagram.md) | Diagramme de cas d'utilisation | Membre 3 | 1 | aucune |
| [T-005](T-005-api-contract.md) | Contrat d'API | Membre 2 | 1 | T-002 |
| [T-006](T-006-backend-foundation.md) | Socle backend | Membre 2 | 1 | aucune |
| [T-007](T-007-frontend-foundation.md) | Socle frontend | Membre 3 | 1 | aucune |
| [T-008](T-008-mongo-documents.md) | Documents et repositories Mongo | Membre 1 | 1 | T-002 |
| [T-009](T-009-seed.md) | Jeu de données de démonstration (seed) | Membre 1 | 2 | T-002 |
| [T-010](T-010-auth-backend.md) | Authentification JWT backend | Membre 2 | 2 | T-006, T-008 |
| [T-011](T-011-auth-frontend.md) | Authentification et routes frontend | Membre 3 | 2 | T-005, T-007 |
| [T-012](T-012-api-formations.md) | API formations | Membre 1 | 3 | T-008, T-010 |
| [T-013](T-013-api-etudiants.md) | API étudiants | Membre 1 | 3 | T-008, T-010 |
| [T-014](T-014-api-formateurs.md) | API formateurs | Membre 1 | 3 | T-008, T-010 |
| [T-015](T-015-ui-formations.md) | Pages formations | Membre 3 | 3 | T-011, T-012 |
| [T-016](T-016-ui-personnes.md) | Pages étudiants et formateurs | Membre 3 | 3 | T-011, T-013, T-014 |
| [T-017](T-017-api-inscriptions.md) | API inscriptions | Membre 2 | 4 | T-012, T-013 |
| [T-018](T-018-api-notes.md) | API notes | Membre 2 | 4 | T-017 |
| [T-019](T-019-controlled-delete.md) | Suppression contrôlée | Membre 1 | 4 | T-012, T-013, T-014, T-017 |
| [T-020](T-020-api-stats.md) | API statistiques | Membre 1 | 4 | T-008, T-009, T-010 |
| [T-021](T-021-ui-inscriptions.md) | Pages inscriptions et notes | Membre 3 | 4 | T-015, T-017, T-018 |
| [T-022](T-022-ui-dashboard.md) | Dashboard et graphiques | Membre 3 | 4 | T-011, T-020 |
| [T-023](T-023-index-performance.md) | Index et plans d'exécution (explain) | Membre 1 | 5 | T-009 |
| [T-024](T-024-security-hardening.md) | Sécurité transverse | Membre 2 | 5 | T-010, T-012, T-013, T-014, T-017 |
| [T-025](T-025-ui-polish.md) | Responsive, navigation et messages | Membre 3 | 5 | T-015, T-016, T-021 |
| [T-026](T-026-rules-tests.md) | Tests JUnit des règles de gestion | Membre 2 | 6 | T-017, T-018, T-019, T-024 |
| [T-027](T-027-e2e-scenarios.md) | Scénarios Playwright | Membre 3 | 6 | T-009, T-021, T-022, T-025 |
| [T-028](T-028-readme-demo.md) | Comptes de démo et vérification de l'installation | Membre 2 | 6 | T-009, T-010 |
| [T-029](T-029-report-m1.md) | Rapport : sections Membre 1 | Membre 1 | 7 | T-023 |
| [T-030](T-030-report-m2.md) | Rapport : sections Membre 2 | Membre 2 | 7 | T-024 |
| [T-031](T-031-report-m3.md) | Rapport : sections Membre 3 et assemblage | Membre 3 | 7 | T-029, T-030 |
| [T-032](T-032-defense-slides.md) | Présentation de soutenance | Membre 1 | 7 | T-031 |

## Règles Git de l'équipe

- GitHub Flow : `main` est toujours stable, tout passe par une branche et une PR.
- Branches : `feat/*`, `fix/*`, `docs/*`, `chore/*`.
- Commits : conventional commits en anglais (`feat`, `fix`, `chore`, `refactor`, `test`, `docs`), sujet de moins de 72 caractères, scope `backend`, `frontend`, `db`, `e2e` ou `docker`. Exemple : `feat(backend): add enrollment capacity check`.
- Chaque PR demande 1 review d'un autre membre, et la CI doit être verte avant le merge.
- Jamais de push direct sur `main`.
- `main` n'est pas protégée sur GitHub : la revue, la CI verte et l'absence de push direct sont des conventions que chacun respecte.
- Jamais de secret (mot de passe, `JWT_SECRET`, fichier `.env`) dans le code, les tests, les logs ou les commits. Données fictives uniquement.
- Fichiers sensibles (`package.json`, `pom.xml`, CI, Docker) : à modifier seulement par la tâche prévue, après accord de l'équipe.

# Contribuer au projet

Équipe : `koddyb`, `leo2Teuk`, `AdalbertMboudou01`. Chacun choisit librement ses tâches.

Les [fiches](docs/taches/README.md) décrivent le travail. Les [issues GitHub](https://github.com/koddyb/projet-studentp/issues) disent qui fait quoi et où on en est : une issue ouverte sans assigné est libre, assignée elle est en cours, fermée elle est terminée.

> `main` **n'est pas protégée** sur GitHub (dépôt privé, offre gratuite) : rien n'empêche techniquement un push direct ou une fusion sans revue. Les règles ci-dessous sont des **conventions** que chaque membre s'engage à respecter.

## 1. Choisir une tâche

- Prendre une issue ouverte et non assignée.
- Vérifier que **toutes ses dépendances sont terminées** (issues fermées ; T-001 et T-003 sont terminées, sans issue).
- À choix égal, préférer la vague la plus basse. Le profil recommandé est indicatif.
- Label `zone-sensible` (authentification, rôles, règles de gestion, données, secrets) : prévenir l'équipe ; la revue vérifie aussi le métier, pas seulement le code.

## 2. Réserver la tâche

**S'assigner l'issue avant de coder** :

```bash
gh issue list --search "no:assignee" --limit 40
gh issue edit <n> --add-assignee @me
```

Si vous abandonnez la tâche, retirez-vous (`--remove-assignee @me`) et laissez un commentaire sur l'état du travail.

## 3. Créer la branche

Partir d'un `main` à jour, avec le nom de branche indiqué dans la fiche (`feat/*`, `fix/*`, `docs/*`, `chore/*`) :

```bash
git switch main && git pull
git switch -c feat/ma-tache
```

## 4. Commiter

Conventional commits **en anglais**, sujet de moins de 72 caractères : `type(scope): subject`.

- Types : `feat`, `fix`, `chore`, `refactor`, `test`, `docs`.
- Scopes : `backend`, `frontend`, `db`, `e2e`, `docker`.
- Exemple : `feat(backend): add enrollment capacity check`.

Jamais de secret (mot de passe, `JWT_SECRET`, fichier `.env`) dans le code, les tests, les logs ou les commits. Données fictives uniquement.

## 5. Ouvrir la PR

```bash
git push -u origin feat/ma-tache
gh pr create
```

Écrire `Closes #n` (numéro de l'issue) dans la **description** de la PR : l'issue se ferme à la fusion dans `main`.

Les fichiers sensibles (`package.json`, `pom.xml`, CI, Docker) ne se modifient que dans la tâche prévue, après accord de l'équipe.

## 6. Revue croisée

- Un **autre membre** relit et approuve la PR avant toute fusion.
- Le relecteur vérifie les critères d'acceptation de la fiche et laisse une review sur GitHub (pas seulement un message ailleurs).
- La **CI doit être verte** avant la fusion.

## 7. Définition de « terminé »

- Les critères d'acceptation de la fiche sont remplis et cochés (dans la PR).
- Les tests sont écrits avec le code ; aucun test supprimé ou désactivé.
- La PR est approuvée par un autre membre et la CI est verte.
- La PR est fusionnée dans `main`, sans secret ni donnée réelle, et l'issue est fermée.

## 8. Voir les contributions de chacun

```bash
gh issue list --assignee <login> --state all --limit 50       # tasks taken
gh pr list --author <login> --state merged --limit 50         # merged PRs
gh pr list --search "reviewed-by:<login>" --state all         # reviews given
git fetch && git shortlog -sne --no-merges origin/main        # commits on main
```

Sur GitHub : onglet **Insights > Contributors**. Vérifiez que votre `git config user.email` est rattaché à votre compte GitHub, sinon vos commits ne vous sont pas attribués.

## Créer les issues (une seule fois)

Après la fusion des fiches dans `main`, une seule personne lance :

```bash
scripts/create-issues.sh --dry-run   # preview
scripts/create-issues.sh
```

Le script utilise la session `gh` locale et ne recrée pas une issue existante, même fermée.

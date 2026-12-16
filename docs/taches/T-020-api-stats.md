# T-020 · API statistiques

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 1 (BDD et backend)
- **Branche** : `feat/api-stats`
- **Dépendances** : T-008, T-009, T-010
- **Vague** : 4
- **Revue croisée par défaut** : Membre 2
- **Statut** : À faire

## Contexte

Les statistiques sont calculées côté base et exposées par l'API.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] 7 statistiques : totaux, inscriptions par formation, formations par catégorie, prix moyen, moyenne générale, top 5 formations, top 5 étudiants
- [ ] Pipelines avec match, group, project, sort, limit, lookup, unwind
- [ ] Réservé ADMIN, vue réduite FORMATEUR
- [ ] Pipelines commentés pour le rapport

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/stats/**`
- `backend/src/test/java/fr/iris/formation/stats/**`

**Hors périmètre** : graphiques.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

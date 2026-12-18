# T-020 · API statistiques

- **Profil recommandé** : Membre 1 (BDD et backend)
- **Branche** : `feat/api-stats`
- **Dépendances** : T-008, T-009, T-010
- **Vague** : 4
- **Revue croisée par défaut** : Membre 2

## Contexte

Les statistiques sont calculées côté base et exposées par l'API.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [x] 7 statistiques : totaux, inscriptions par formation, formations par catégorie, prix moyen, moyenne générale, top 5 formations, top 5 étudiants
- [x] Pipelines avec match, group, project, sort, limit, lookup, unwind
- [x] Réservé ADMIN, vue réduite FORMATEUR
- [x] Pipelines commentés pour le rapport

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/stats/**`
- `backend/src/test/java/fr/iris/formation/stats/**`

**Hors périmètre** : graphiques.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

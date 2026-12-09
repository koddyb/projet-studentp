# T-023 · Index et plans d'exécution (explain)

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 1 (BDD et backend)
- **Branche** : `docs/index-performances`
- **Dépendances** : T-009
- **Vague** : 5
- **Revue croisée par défaut** : Membre 2
- **Statut** : À faire

## Contexte

Les gains d'index sont mesurés et documentés.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Au moins 2 requêtes comparées COLLSCAN vs IXSCAN (executionStats) avec chiffres
- [ ] Le script ne modifie aucune donnée ni index
- [ ] Index composé expliqué

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `db/queries/explain.js`
- `docs/index-performances.md`

**Hors périmètre** : nouveaux index (db/init protégé).

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

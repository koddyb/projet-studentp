# T-022 · Dashboard et graphiques

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 3 (interface et statistiques)
- **Branche** : `feat/ui-dashboard`
- **Dépendances** : T-011, T-020
- **Vague** : 4
- **Revue croisée par défaut** : Membre 1
- **Statut** : À faire

## Contexte

Le dashboard affiche les statistiques clés.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Compteurs et top 5 affichés
- [ ] Au moins 3 graphiques
- [ ] Contenu selon le rôle
- [ ] États chargement et erreur

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `frontend/src/app/dashboard/**`
- `frontend/src/components/charts/**`
- `frontend/package.json et package-lock.json (éventuellement, accord obtenu)`

**Hors périmètre** : nouvelles statistiques.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

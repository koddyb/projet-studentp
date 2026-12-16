# T-025 · Responsive, navigation et messages

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 3 (interface et statistiques)
- **Branche** : `feat/ui-polish`
- **Dépendances** : T-015, T-016, T-021
- **Vague** : 5
- **Revue croisée par défaut** : Membre 1
- **Statut** : À faire

## Contexte

L'interface est cohérente et accessible.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Menu selon le rôle
- [ ] Affichage correct à 375, 768 et 1280 px
- [ ] Toasts uniformes
- [ ] lint et build passent

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `frontend/src/components/layout/** (navbar par rôle)`
- `frontend/src/components/ui/**`
- `frontend/src/app/layout.tsx`
- `frontend/src/app/globals.css`

**Hors périmètre** : pages métier.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

# T-007 · Socle frontend

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 3 (interface et statistiques)
- **Branche** : `feat/frontend-foundation`
- **Dépendances** : T-005
- **Vague** : 1
- **Revue croisée par défaut** : Membre 1
- **Statut** : À faire

## Contexte

Le socle frontend compile (lint et build) et sert de base aux pages.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Client API avec credentials include et erreurs normalisées
- [ ] Types TS identiques aux DTO du contrat
- [ ] npm run lint et npm run build passent
- [ ] Composants réutilisables

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `frontend/src/lib/api.ts`
- `frontend/src/lib/types.ts`
- `frontend/src/components/ui/** (Button, Input, Table, Alert, Toast)`
- `frontend/src/app/layout.tsx`
- `frontend/src/app/globals.css`

**Hors périmètre** : pages métier, authentification.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

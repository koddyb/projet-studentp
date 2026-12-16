# T-007 · Socle frontend

- **Profil recommandé** : Membre 3 (interface et statistiques)
- **Branche** : `feat/frontend-foundation`
- **Dépendances** : aucune
- **Vague** : 1
- **Revue croisée par défaut** : Membre 1

## Contexte

Le socle frontend compile (lint et build) et sert de base aux pages.
Cette tâche ne touche pas de zone sensible.
Elle peut démarrer sans attendre d'autre tâche.

## Checklist

### Critères d'acceptation

- [ ] Client API avec credentials include et erreurs normalisées
- [ ] Types TS communs seulement (erreur, pagination) ; les types des DTO sont portés par les tâches de pages
- [ ] npm run lint et npm run build passent
- [ ] Composants réutilisables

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

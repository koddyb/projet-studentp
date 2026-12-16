# T-016 · Pages étudiants et formateurs

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 3 (interface et statistiques)
- **Branche** : `feat/ui-personnes`
- **Dépendances** : T-011, T-013, T-014
- **Vague** : 3
- **Revue croisée par défaut** : Membre 1
- **Statut** : À faire

## Contexte

Étudiants et formateurs sont gérables depuis l'interface.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Listes avec recherche et filtre niveau
- [ ] Formulaires
- [ ] Doublon d'email : message clair
- [ ] Pages réservées aux rôles autorisés

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `frontend/src/app/etudiants/**`
- `frontend/src/app/formateurs/**`
- `frontend/src/components/personnes/**`

**Hors périmètre** : notes.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

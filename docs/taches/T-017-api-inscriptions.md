# T-017 · API inscriptions

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 2 (application et sécurité)
- **Branche** : `feat/api-inscriptions`
- **Dépendances** : T-012, T-013
- **Vague** : 4
- **Revue croisée par défaut** : Membre 3
- **Statut** : À faire

## Contexte

Les règles d'inscription sont appliquées côté serveur.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Inscrire et annuler
- [ ] Double inscription = 409
- [ ] Formation pleine refusée
- [ ] Lister par étudiant et par formation
- [ ] Un étudiant n'agit que sur lui-même

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/inscription/** (sauf notes)`
- `backend/src/test/java/fr/iris/formation/inscription/** (sauf notes)`

**Hors périmètre** : notes.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

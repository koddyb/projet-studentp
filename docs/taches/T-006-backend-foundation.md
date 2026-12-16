# T-006 · Socle backend

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 2 (application et sécurité)
- **Branche** : `feat/backend-foundation`
- **Dépendances** : T-005
- **Vague** : 1
- **Revue croisée par défaut** : Membre 3
- **Statut** : À faire

## Contexte

Le socle backend démarre en Docker et sert de base aux autres API.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Une exception métier renvoie un JSON d'erreur conforme au contrat
- [ ] Une erreur de validation renvoie 400 avec les champs fautifs
- [ ] Tests JUnit du handler d'erreurs
- [ ] mvnw verify vert

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/common/**`
- `backend/src/test/java/fr/iris/formation/common/**`

**Hors périmètre** : sécurité, entités.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

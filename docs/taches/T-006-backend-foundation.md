# T-006 · Socle backend

- **Profil recommandé** : Membre 2 (application et sécurité)
- **Branche** : `feat/backend-foundation`
- **Dépendances** : aucune
- **Vague** : 1
- **Revue croisée par défaut** : Membre 3

## Contexte

Le socle backend démarre en Docker et sert de base aux autres API.
Cette tâche ne touche pas de zone sensible.
Elle peut démarrer sans attendre d'autre tâche.

## Checklist

### Critères d'acceptation

- [ ] Une exception métier renvoie un JSON d'erreur au format unique défini par ce socle, décrit dans la PR et repris par le contrat (T-005)
- [ ] Une erreur de validation renvoie 400 avec les champs fautifs
- [ ] Tests JUnit du handler d'erreurs
- [ ] mvnw verify vert

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/common/**`
- `backend/src/test/java/fr/iris/formation/common/**`

**Hors périmètre** : sécurité, entités.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

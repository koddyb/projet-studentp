# T-026 · Tests JUnit des règles de gestion

- **Profil recommandé** : Membre 2 (application et sécurité)
- **Branche** : `feat/rules-tests`
- **Dépendances** : T-017, T-018, T-019, T-024
- **Vague** : 6
- **Revue croisée par défaut** : Membre 3

## Contexte

Les règles de gestion sont couvertes par des tests.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [x] Un test par règle RG (email unique x2, double inscription, capacité, note 0-20, notes visibles, formateur/étudiant, suppression admin, suppression contrôlée)
- [x] make test vert (vérifié avec `./mvnw -B verify` sur un MongoDB jetable ; la CI fait foi)
- [x] Aucun test désactivé

## Fichiers concernés

- `backend/src/test/java/fr/iris/formation/rules/**`

**Hors périmètre** : code applicatif.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

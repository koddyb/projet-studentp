# T-024 · Sécurité transverse

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 2 (application et sécurité)
- **Branche** : `feat/security-hardening`
- **Dépendances** : T-010, T-012, T-013, T-014, T-017
- **Vague** : 5
- **Revue croisée par défaut** : Membre 3
- **Statut** : À faire

## Contexte

Les accès non autorisés sont refusés partout.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] CORS limité à l'origine du front
- [ ] Opérateur Mongo injecté refusé
- [ ] En-têtes de sécurité
- [ ] securite.md explique l'équivalent de htmlspecialchars (échappement React + validation)
- [ ] Tests d'injection

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/config/SecurityConfig.java`
- `backend/src/main/java/fr/iris/formation/config/CorsConfig.java`
- `backend/src/main/java/fr/iris/formation/security/InputSanitizer.java`
- `backend/src/test/java/fr/iris/formation/security/**`
- `docs/securite.md`

**Hors périmètre** : contrôleurs des autres tâches.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

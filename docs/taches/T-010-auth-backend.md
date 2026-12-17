# T-010 · Authentification JWT backend

- **Profil recommandé** : Membre 2 (application et sécurité)
- **Branche** : `feat/auth-backend`
- **Dépendances** : T-006, T-008
- **Vague** : 2
- **Revue croisée par défaut** : Membre 3

## Contexte

Un utilisateur peut se connecter et ses rôles sont contrôlés côté serveur.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [x] POST /auth/login pose un cookie httpOnly SameSite ; logout l'expire
- [x] Route sans cookie = 401, mauvais rôle = 403
- [x] PreAuthorize actif pour les tâches suivantes
- [x] Secret lu depuis JWT_SECRET
- [x] Tests pour les 3 rôles

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/security/**`
- `backend/src/main/java/fr/iris/formation/config/SecurityConfig.java`
- `backend/src/main/java/fr/iris/formation/auth/**`
- `backend/src/main/resources/application.properties`
- `backend/pom.xml (accord obtenu)`
- `backend/src/test/java/fr/iris/formation/security/**`

**Hors périmètre** : CORS fin (T-024), CRUD.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

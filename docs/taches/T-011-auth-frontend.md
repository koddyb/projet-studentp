# T-011 · Authentification et routes frontend

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 3 (interface et statistiques)
- **Branche** : `feat/auth-frontend`
- **Dépendances** : T-005, T-007
- **Vague** : 2
- **Revue croisée par défaut** : Membre 1
- **Statut** : À faire

## Contexte

La navigation privée dépend du rôle, l'autorisation réelle restant côté backend.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] La page de connexion affiche les erreurs
- [ ] Route privée sans session redirige vers /login
- [ ] Déconnexion disponible
- [ ] Rôle exposé aux composants

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `frontend/src/app/login/page.tsx`
- `frontend/src/proxy.ts`
- `frontend/src/lib/session.tsx`
- `frontend/src/app/page.tsx`

**Hors périmètre** : pages métier.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

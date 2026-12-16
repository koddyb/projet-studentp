# T-013 · API étudiants

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 1 (BDD et backend)
- **Branche** : `feat/api-etudiants`
- **Dépendances** : T-008, T-010
- **Vague** : 3
- **Revue croisée par défaut** : Membre 2
- **Statut** : À faire

## Contexte

Les étudiants sont gérables via l'API avec les bons droits.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] CRUD étudiants
- [ ] Doublon d'email = 409
- [ ] Recherche nom/email et filtre niveau
- [ ] Seul ADMIN supprime ou crée un compte

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/etudiant/**`
- `backend/src/test/java/fr/iris/formation/etudiant/**`

**Hors périmètre** : suppression contrôlée (T-019).

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

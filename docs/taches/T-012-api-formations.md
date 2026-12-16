# T-012 · API formations

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 1 (BDD et backend)
- **Branche** : `feat/api-formations`
- **Dépendances** : T-008, T-010
- **Vague** : 3
- **Revue croisée par défaut** : Membre 2
- **Statut** : À faire

## Contexte

Les formations sont gérables via l'API avec les bons droits.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] CRUD formations
- [ ] Recherche (regex échappée), filtre catégorie et niveau, tri
- [ ] Seul ADMIN supprime (403 sinon)
- [ ] Validation des dates, du prix et de la capacité

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/formation/**`
- `backend/src/test/java/fr/iris/formation/formation/**`

**Hors périmètre** : suppression contrôlée (T-019), inscriptions.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

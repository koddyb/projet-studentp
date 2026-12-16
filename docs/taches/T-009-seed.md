# T-009 · Jeu de données de démonstration (seed)

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 1 (BDD et backend)
- **Branche** : `feat/seed`
- **Dépendances** : T-002
- **Vague** : 2
- **Revue croisée par défaut** : Membre 2
- **Statut** : À faire

## Contexte

Une base vide peut être remplie avec des données de démo cohérentes.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Après make seed : 100 étudiants, 20 formateurs, 30 formations, 200 inscriptions
- [ ] 3 comptes de démo : admin, formateur, étudiant
- [ ] Mots de passe hachés BCrypt
- [ ] Données fictives, emails uniques, capacité jamais dépassée
- [ ] Rejouable sans drop non confirmé

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `db/seed/seed.js`
- `db/seed/data/**`
- `Makefile (cible seed)`

**Hors périmètre** : db/init.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

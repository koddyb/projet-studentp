# T-005 · Contrat d'API

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 2 (application et sécurité)
- **Branche** : `docs/contrat-api`
- **Dépendances** : T-002
- **Vague** : 1
- **Revue croisée par défaut** : Membre 3
- **Statut** : À faire

## Contexte

Backend et frontend peuvent travailler en parallèle à partir du contrat.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Chaque endpoint a méthode, chemin, rôles, DTO requête/réponse, codes d'erreur
- [ ] Couvre auth, CRUD, inscriptions, notes, stats
- [ ] Format d'erreur, pagination et tri définis
- [ ] Validé par commentaire de PR de M1 et M3

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `docs/api-contract.md`

**Hors périmètre** : implémentation.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

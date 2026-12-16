# T-019 · Suppression contrôlée

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 1 (BDD et backend)
- **Branche** : `feat/controlled-delete`
- **Dépendances** : T-012, T-013, T-014, T-017
- **Vague** : 4
- **Revue croisée par défaut** : Membre 2
- **Statut** : À faire

## Contexte

Aucune suppression ne laisse de données orphelines.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Supprimer une formation avec inscriptions = 409 explicite
- [ ] Même traitement pour un étudiant ou un formateur avec dépendances
- [ ] Suppression sans dépendance réussie
- [ ] Un test par cas

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/formation/FormationService.java`
- `backend/src/main/java/fr/iris/formation/etudiant/EtudiantService.java`
- `backend/src/main/java/fr/iris/formation/formateur/FormateurService.java`
- `backend/src/test/java/fr/iris/formation/deletion/**`

**Hors périmètre** : suppression en cascade.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

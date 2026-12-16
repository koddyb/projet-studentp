# T-018 · API notes

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 2 (application et sécurité)
- **Branche** : `feat/api-notes`
- **Dépendances** : T-017
- **Vague** : 4
- **Revue croisée par défaut** : Membre 3
- **Statut** : À faire

## Contexte

La saisie et la consultation des notes respectent les droits.
Cette tâche touche une zone sensible (authentification, rôles, règles de gestion, données ou secrets) : une relecture attentive du métier est demandée en plus de la relecture du code.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Note hors 0-20 = 400
- [ ] Un formateur ne note que ses étudiants (403 sinon)
- [ ] Un étudiant ne voit que ses notes
- [ ] Moyenne d'un étudiant calculée

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/inscription/NoteService*`
- `backend/src/main/java/fr/iris/formation/inscription/NoteController*`
- `backend/src/test/java/fr/iris/formation/inscription/Note*`

**Hors périmètre** : statistiques globales.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

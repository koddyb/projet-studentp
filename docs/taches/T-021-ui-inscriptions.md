# T-021 · Pages inscriptions et notes

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 3 (interface et statistiques)
- **Branche** : `feat/ui-inscriptions`
- **Dépendances** : T-015, T-017, T-018
- **Vague** : 4
- **Revue croisée par défaut** : Membre 1
- **Statut** : À faire

## Contexte

Inscriptions et notes sont utilisables de bout en bout.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] L'étudiant s'inscrit et annule
- [ ] Erreurs « complet » et « déjà inscrit » lisibles
- [ ] Le formateur saisit des notes 0-20 pour ses étudiants
- [ ] L'étudiant voit ses notes et sa moyenne

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `frontend/src/app/inscriptions/**`
- `frontend/src/app/mes-notes/**`
- `frontend/src/components/inscriptions/**`

**Hors périmètre** : statistiques.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

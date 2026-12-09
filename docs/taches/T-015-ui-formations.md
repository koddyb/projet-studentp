# T-015 · Pages formations

- **Propriétaire** : à choisir par l'équipe — profil recommandé : Membre 3 (interface et statistiques)
- **Branche** : `feat/ui-formations`
- **Dépendances** : T-011, T-012
- **Vague** : 3
- **Revue croisée par défaut** : Membre 1
- **Statut** : À faire

## Contexte

Les formations sont consultables et gérables depuis l'interface.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Liste avec recherche, filtres, tri
- [ ] Page détail
- [ ] Formulaire d'ajout et de modification avec erreurs de validation
- [ ] Bouton supprimer visible pour ADMIN seulement

### Avancement

- [ ] Coder
- [ ] Tests
- [ ] Revue de PR croisée par un autre membre
- [ ] Merge

## Fichiers concernés

- `frontend/src/app/formations/**`
- `frontend/src/components/formations/**`

**Hors périmètre** : inscription.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

# T-015 · Pages formations

- **Profil recommandé** : Membre 3 (interface et statistiques)
- **Branche** : `feat/ui-formations`
- **Dépendances** : T-011, T-012
- **Vague** : 3
- **Revue croisée par défaut** : Membre 1

## Contexte

Les formations sont consultables et gérables depuis l'interface.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [x] Liste avec recherche, filtres, tri
- [x] Page détail
- [x] Formulaire d'ajout et de modification avec erreurs de validation
- [x] Bouton supprimer visible pour ADMIN seulement
- [x] Types TS des DTO de ces pages ajoutés à `frontend/src/lib/types.ts`, conformes au contrat (T-005)

## Fichiers concernés

- `frontend/src/lib/types.ts`
- `frontend/src/app/formations/**`
- `frontend/src/components/formations/**`

**Hors périmètre** : inscription.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

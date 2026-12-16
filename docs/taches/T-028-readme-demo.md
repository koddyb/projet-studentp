# T-028 · Comptes de démo et vérification de l'installation

- **Profil recommandé** : Membre 2 (application et sécurité)
- **Branche** : `docs/readme`
- **Dépendances** : T-009, T-010
- **Vague** : 6
- **Revue croisée par défaut** : Membre 3

## Contexte

Un nouveau venu peut lancer le projet avec le README et se connecter avec un compte de démo. Le README racine de base est rédigé par T-034 ; cette tâche le complète.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Installation de zéro vérifiée par un autre membre
- [ ] Comptes de démo listés
- [ ] make seed documenté
- [ ] Aucun secret

## Fichiers concernés

- `README.md (racine)` : comptes de démo et `make seed`

**Hors périmètre** : rapport.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

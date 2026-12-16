# T-027 · Scénarios Playwright

- **Profil recommandé** : Membre 3 (interface et statistiques)
- **Branche** : `feat/e2e-scenarios`
- **Dépendances** : T-009, T-021, T-022, T-025
- **Vague** : 6
- **Revue croisée par défaut** : Membre 1

## Contexte

Les parcours clés sont vérifiés automatiquement.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Un scénario par règle et par rôle
- [ ] Connexion des 3 comptes de démo
- [ ] make e2e vert sur stack seedée
- [ ] Étape de seed en CI

## Fichiers concernés

- `e2e/tests/**`
- `e2e/pages/**`
- `.github/workflows/ci.yml (éventuellement, accord obtenu)`

**Hors périmètre** : e2e/package*.json.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

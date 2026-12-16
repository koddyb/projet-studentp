# T-008 · Documents et repositories Mongo

- **Profil recommandé** : Membre 1 (BDD et backend)
- **Branche** : `feat/mongo-documents`
- **Dépendances** : T-002
- **Vague** : 1
- **Revue croisée par défaut** : Membre 2

## Contexte

Les documents et repositories correspondent au modèle de données.
Cette tâche ne touche pas de zone sensible.
Elle ne démarre qu'une fois ses dépendances terminées.

## Checklist

### Critères d'acceptation

- [ ] Mapping conforme à modele-donnees.md et noms de collections en français
- [ ] @Indexed et @Document ne contredisent pas db/init
- [ ] Un test de persistance par repository
- [ ] mvnw verify vert

## Fichiers concernés

- `backend/src/main/java/fr/iris/formation/domain/** (Utilisateur, Etudiant, Formateur, Formation, Inscription, enums Role, Niveau, Statut)`
- `backend/src/main/java/fr/iris/formation/repository/**`
- `backend/src/test/java/fr/iris/formation/repository/**`

**Hors périmètre** : controllers, services.

## Définition de « terminé »

- Tous les critères d'acceptation sont cochés.
- La PR a reçu l'approbation d'un autre membre et la CI est verte.
- La branche est fusionnée dans `main` via la PR, sans secret ni donnée réelle.

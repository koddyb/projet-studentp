# 12. Conclusion et perspectives

## Bilan

Le projet aboutit à une application web qui gère les étudiants, les formateurs,
les formations, les inscriptions et les notes, avec un espace adapté à chacun des
trois rôles. Les règles de gestion et les droits sont appliqués par l'API, quel
que soit le client. L'installation est reproductible avec Docker Compose et un
jeu de données fictives. Les tests JUnit et Playwright vérifient les règles
principales à chaque PR ([section 11](./11-tests.md)).

Le projet montre surtout que MongoDB laisse à l'application une partie du travail
d'une base relationnelle. Les services vérifient les références et contrôlent les
suppressions, avec l'aide d'index uniques et de transactions.

Côté méthode, les branches, les PR et la CI ont donné un historique lisible, mais
la revue croisée n'a pas fonctionné comme prévu. Aucune PR n'a été approuvée
avant sa fusion. GitHub n'enregistre qu'une approbation, celle de la PR #82,
donnée environ deux minutes après la fusion ([section 9](./09-equipe-git.md)).

## Limites

- **Interface.** Certaines actions passent uniquement par l'API
  ([section 2](./02-cahier-des-charges.md#écarts-entre-lapi-et-linterface)), et le
  formateur voit ses étudiants par référence, et non par nom.
- **Sécurité.** Les tentatives de connexion ne sont pas limitées et la
  déconnexion ne révoque pas le jeton
  ([section 8](./08-securite.md#limites-connues)).
- **Tests.** Près de la moitié des tests Playwright simulent l'API
  ([section 11](./11-tests.md#limites)).

## Perspectives

Une partie des améliorations est suivie dans les issues #69 à #80 du dépôt. Par
ordre de priorité :

1. **Avant une mise en production** : limiter les tentatives de connexion,
   révoquer les jetons à la déconnexion et ajouter une politique
   `Content-Security-Policy` aux pages de l'interface.
2. **Compléter l'interface** avec les écrans manquants, sans changer l'API :
   gestion des comptes, suppression des profils, et inscription ou notation par
   l'administrateur (issues #75 et #77).
3. **Afficher le nom des étudiants au formateur**, ce qui demande de compléter la
   réponse de l'API (issue #76).
4. **Renforcer le travail en équipe** : protéger `main` pour imposer une
   approbation et une CI réussie avant chaque fusion.

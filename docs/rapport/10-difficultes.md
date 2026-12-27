# 10. Difficultés rencontrées et solutions apportées

Les difficultés suivantes ont laissé une trace dans l'historique du dépôt. Pour
chacune, la PR et le commit principal sont indiqués.

## Deux demandes pour la dernière place

**Problème.** Compter les inscrits puis insérer une inscription laisse passer
deux demandes simultanées. Une transaction seule ne règle pas ce cas, car les
deux demandes insèrent des documents différents.

**Solution.** Chaque opération sensible modifie d'abord un compteur technique sur
la formation, ce qui force MongoDB à détecter le conflit
([section 4](./04-architecture.md)). La suppression d'une formation utilise le
même compteur, pour ne pas laisser d'inscription orpheline. Des tests lancent
réellement les demandes en parallèle (PR #50, commits `bb8dd0c` et `c2611a0`).

## Des transactions impossibles sur un MongoDB isolé

**Problème.** La création d'un compte écrit dans deux collections, `utilisateurs`
et `etudiants`, et doit réussir ou échouer en entier. Or MongoDB n'accepte les
transactions que sur un replica set, alors que le projet démarrait un serveur
simple.

**Solution.** Docker Compose lance MongoDB comme un replica set à un seul membre,
initialisé par `db/init-replica.js`. La CI fait de même pour les tests du backend
(PR #41, commit `801deb6`).

## Un email en double accepté pendant les tests

**Problème.** Deux tests attendaient un refus `409` pour un email déjà utilisé,
mais l'API répondait `201`. L'index unique est créé par `db/init`, qui n'est pas
exécuté sur la base vide des tests.

**Solution.** La préparation du test crée maintenant les mêmes index que
l'installation réelle (PR #46, commit `48ae6ef`). Cet incident montre que
l'unicité dépend de l'index : une base installée sans `db/init` n'est pas
protégée.

## Le statut d'une formation et celui de ses inscriptions

**Problème.** Dans la première version de l'API, annuler ou terminer une
formation ne changeait que la formation. Ses inscriptions restaient en attente ou
confirmées, contrairement aux règles RG-30 et RG-32. Une revue automatique de la
PR #43 l'a signalé.

**Solution.** Le changement de statut met à jour les inscriptions concernées dans
la même transaction (PR #45, commit `e204eec`). Un test provoque un échec
d'enregistrement et vérifie que tout est annulé (`4cb0099`).

## Une panne présentée comme une session expirée

**Problème.** Lors d'une erreur inattendue, par exemple une base arrêtée, l'API
répondait `401`. L'interface pouvait croire que l'utilisateur était déconnecté.

**Solution.** Le problème, décrit dans la PR #56 fermée sans fusion, a été corrigé
en deux temps : un format commun aux erreurs (PR #59, commit `90db932`), puis les
erreurs levées pendant la lecture de la session (PR #60, commit `c5b8740`). Une
panne donne maintenant `500`, sans détail technique.

## Un test Playwright qui allait trop vite

**Problème.** Le test des formations changeait de page avant la fin de la
connexion. Il a échoué sur la PR #57, puis sur `main` après sa fusion.

**Solution.** Le test attend maintenant la redirection qui suit la connexion
(PR #58, commit `60bbd8b`). Les scénarios des
règles utilisent des objets de page, qui attendent que la page soit prête avant de
remplir le formulaire de connexion (PR #68, commit `6ff7a60`).

## Des données de démonstration devenues trop anciennes

**Problème.** Les formations fictives avaient des dates fixes et aucun niveau.
Aucune n'était encore à venir : l'annulation avant le début ne pouvait pas être
montrée avec ces données, et le filtre par niveau ne trouvait rien.

**Solution.** Le script calcule maintenant les dates à partir du jour de son
chargement et donne un niveau à chaque formation (PR #81, commit `55b6e99`). Les
formations à venir le restent 45 jours ; il faut ensuite relancer le script.

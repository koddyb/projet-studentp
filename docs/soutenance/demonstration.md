# Script de démonstration (15 minutes)

| Partie | Qui | Durée | Fenêtres utilisées |
| --- | --- | ---: | --- |
| [Leo](#leo--5-minutes) | Leo | 5 min | 1 et 2 |
| [Koddy](#koddy--6-minutes) | Koddy | 6 min | 1, 2 et 3 |
| [Adalbert](#adalbert--4-minutes) | Adalbert | 4 min | 1 et terminal |

Une seule histoire relie les trois parties : Leo crée une formation avec **une seule
place**, deux étudiants la demandent, le gagnant reçoit une note, et il entre dans
le Top 5 du tableau de bord.

## Les trois fenêtres

Le cookie de session est partagé entre les onglets d'un même navigateur. Il faut
donc trois fenêtres **vraiment séparées** :

| Fenêtre | Navigateur | Compte |
| --- | --- | --- |
| **1** | Navigateur principal | `admin@demo.test` (connexion faite en direct) |
| **2** | Même navigateur, fenêtre privée | `etudiant021@demo.test` |
| **3** | Un autre navigateur | `etudiant022@demo.test`, puis `formateur01@demo.test` |

Il n'y a donc qu'**un seul changement de compte** pendant la démonstration, à
l'étape K5. Deux fenêtres privées du même navigateur ne conviennent pas : elles
partagent leurs cookies.

Les mots de passe sont dans le [README, « Comptes de démo »](../../README.md#comptes-de-démo).
Tous les étudiants du jeu de démonstration ont le même mot de passe que
`etudiant001`.

**Pourquoi `etudiant021` ?** Il a une inscription à « Formation Demo 21 », à venir,
qu'il peut annuler. `etudiant001` ne peut rien annuler : ses deux formations ont
déjà commencé. `etudiant021` a aussi déjà une note de 10 : avec 20, sa moyenne passe
à 15 et il entre dans le Top 5.

## Avant le passage

À faire le jour même, environ 30 minutes avant, dans cet ordre :

1. `make up`, puis vérifier que <http://localhost:3000> répond.
2. Lancer le test de la dernière place, puis **garder ce terminal ouvert** sur le
   résultat (environ 30 secondes, après le premier téléchargement de Maven) :

   ```bash
   docker compose run --rm --no-deps backend ./mvnw -B test \
     -Dtest='InscriptionIntegrationTest#concurrentRequestsCannotExceedTheLastPlace'
   ```

   Résultat attendu : `Tests run: 5, Failures: 0` (le test est répété cinq fois).
3. Ouvrir un second terminal avec le shell MongoDB (commande dans
   [questions.md](questions.md#ouvrir-le-shell-mongodb)), et un troisième, à la
   racine du dépôt, où les variables sont chargées : `set -a; . ./.env; set +a`.
4. Si une répétition a déjà eu lieu : [remettre à zéro](#remettre-à-zéro-après-une-répétition)
   dans le shell MongoDB.
5. `make seed` : les dates des formations partent du jour du chargement.
6. Connecter la fenêtre 2 (`etudiant021`) et la fenêtre 3 (`etudiant022`).
   Laisser la fenêtre 1 sur la page de connexion.
7. Ouvrir dans la fenêtre 1 un onglet sur les *Actions* et un onglet sur les *Pull
   requests* du dépôt GitHub.
8. Ouvrir le PDF de la présentation, et l'éditeur de code sur
   `etudiant/EtudiantController.java`, méthode `list` (étape L2). Zoom du navigateur à
   125 %, grande police dans le terminal, notifications coupées.

Ne jamais ouvrir le fichier `.env` à l'écran.

## Leo : 5 minutes

### L1. Connexion (0:50)

- **Compte** : aucun, puis administrateur, fenêtre 1
- **Clics** : saisir `admin@demo.test` avec un mauvais mot de passe, « Se connecter ».
  Recommencer avec le bon mot de passe. Menu « Tableau de bord ».
- **Phrase clé** : « Le message est le même pour un email inconnu et pour un mauvais
  mot de passe : on ne révèle pas quels comptes existent. »
- **Résultat attendu** : « Identifiants invalides ou compte inactif. », puis la page
  d'accueil avec le rôle « Administrateur ». Au tableau de bord : 30 formations, 140
  inscriptions confirmées, moyenne générale 12,23. **Montrer le Top 5 des
  étudiants** : `Etudiant021` n'y est pas.
- **En cas de panne** : diapositive d'annexe « Tableau de bord ».

### L2. Droits (0:50)

- **Compte** : `etudiant021`, fenêtre 2
- **Clics** : montrer le menu. Taper l'adresse `/etudiants`. Passer à
  l'éditeur : `@PreAuthorize("hasRole('ADMIN')")` dans `EtudiantController`.
- **Phrase clé** : « Ici, c'est la page qui refuse : elle n'appelle même pas l'API.
  La vraie protection est cette ligne : appelée directement, l'API répond 403. »
- **Résultat attendu** : le menu n'a pas « Étudiants » ni « Formateurs ». La page
  affiche « La gestion des étudiants est réservée aux administrateurs. »
- **En cas de panne ou de retard** : si la page ne répond pas, montrer seulement
  `EtudiantController` ; si le temps manque, dire la phrase clé sans l'éditeur.

### L3. Catalogue (0:40)

- **Compte** : administrateur, fenêtre 1
- **Clics** : menu « Formations ». Catégorie : `Data`. « Rechercher ».
- **Phrase clé** : « Le filtre et la pagination sont faits par MongoDB, pas dans la
  page. La catégorie a son index. »
- **Résultat attendu** : « 8 formation(s) ».
- **En cas de panne** : annexe « Catalogue des formations ».

### L4. Suppression contrôlée (0:40)

- **Compte** : administrateur, fenêtre 1
- **Clics** : « Réinitialiser », ouvrir « Formation Demo 01 », « Supprimer »,
  confirmer.
- **Phrase clé** : « MongoDB n'a pas de clé étrangère. C'est notre service qui
  protège l'historique. »
- **Résultat attendu** : « La formation possède des inscriptions. » Rien n'est
  supprimé.
- **En cas de panne** : montrer `FormationService.delete`.

### L5. Créer la formation à une place (1:20)

- **Compte** : administrateur, fenêtre 1
- **Clics** : menu « Formations », « Ajouter une formation », remplir, « Enregistrer ».

  | Champ | Valeur |
  | --- | --- |
  | Titre | `Atelier MongoDB` |
  | Catégorie | `Data` |
  | Description | `Atelier de démonstration.` |
  | Niveau | M1 |
  | Prix, durée | 100 €, 7 heures |
  | **Capacité maximale** | **1** |
  | **Formateur** | **Demo Formateur01** |
  | Début, fin | dans un mois, puis le lendemain |
  | **Statut** | **OUVERTE** (BROUILLON par défaut) |

- **Phrase clé** : « Je mets une seule place : Koddy va s'en servir. »
- **Résultat attendu** : la fiche « Atelier MongoDB », « M1 · OUVERTE ».
- **En cas de panne** : montrer `FormationRequest.java` et ses contraintes. Koddy
  utilise alors le résultat du test JUnit à l'étape K1.

### L6. Profils (0:40)

- **Compte** : administrateur, fenêtre 1
- **Clics** : menu « Étudiants ». Recherche : `etudiant021`. « Rechercher ».
- **Phrase clé** : « Le profil et le compte sont deux documents avec le même
  identifiant. Cette liste les joint avec `$lookup`. Koddy, à toi. »
- **Résultat attendu** : « 1 profil(s) », `Demo Etudiant021`, niveau L1.
- **En cas de panne** : dans le shell, `db.etudiants.findOne()`.

## Koddy : 6 minutes

### K1. La dernière place (1:30)

- **Comptes** : `etudiant021` (fenêtre 2) et `etudiant022` (fenêtre 3), côte à côte
- **Clics** : dans chaque fenêtre, menu « Formations », recherche `Atelier`, ouvrir
  « Atelier MongoDB ». Cliquer « S'inscrire » **d'abord dans la fenêtre 2**, puis dans
  la fenêtre 3.
- **Phrase clé** : « Une seule place, deux demandes. Une demande en attente occupe
  déjà la place. »
- **Résultat attendu** : fenêtre 2, « Votre demande est en attente de validation. » ;
  fenêtre 3, « La formation est complète. »
- **Si les clics sont presque simultanés** : le perdant peut lire « Modification
  simultanée, veuillez réessayer. » C'est normal, et c'est même le cas intéressant.
  Un nouveau clic donne « La formation est complète. »
- **Si `etudiant022` gagne** : garder les deux fenêtres, mais annuler sa demande dans
  « Mes inscriptions », puis s'inscrire avec `etudiant021`.
- **En cas de panne** : passer directement à K2, puis annexe « Demande d'inscription ».

### K2. Et au même instant ? (1:00)

- **Compte** : aucun, terminal préparé
- **Clics** : montrer le résultat du test, puis `InscriptionService.create` et
  `lockFormation` dans l'éditeur.
- **Phrase clé** : « À la main, on ne peut pas garantir le même instant. Le test, lui,
  lance deux demandes en parallèle, cinq fois. Chaque demande modifie d'abord un
  compteur sur la formation : MongoDB détecte le conflit et en refuse une. »
- **Résultat attendu** : `Tests run: 5, Failures: 0`.
- **En cas de panne** : diapositive 10, « La dernière place ».

### K3. Validation (0:40)

- **Compte** : administrateur, fenêtre 1
- **Clics** : menu « Inscriptions ». Statut : « En attente ». « Filtrer ». Sur la
  première ligne (Atelier MongoDB, Demo Etudiant021), « Valider ».
- **Phrase clé** : « L'administrateur décide. La règle est revérifiée au moment de la
  validation. »
- **Résultat attendu** : « Inscription validée. » La ligne quitte la liste.
- **En cas de panne** : annexe « Validation des demandes ».

### K4. Annulation (0:50)

- **Compte** : `etudiant021`, fenêtre 2
- **Clics** : menu « Mes inscriptions ». Montrer les trois lignes. Sur **« Formation
  Demo 21 »**, « Annuler », confirmer. Ne pas annuler « Atelier MongoDB ».
- **Phrase clé** : « La formation 01 a commencé et elle est notée : pas de bouton. La
  21 est à venir : je peux annuler. L'inscription n'est pas supprimée, elle change de
  statut. »
- **Résultat attendu** : « Inscription annulée. » La ligne reste, avec le statut
  « Annulée ».
- **En cas de panne** : montrer `InscriptionService.cancel`.

### K5. Note du formateur (1:00)

- **Compte** : fenêtre 3, « Se déconnecter », puis `formateur01`
- **Clics** : menu « Inscriptions ». Sur la ligne « Atelier MongoDB », saisir `25`,
  « Enregistrer ». Puis `20`, « Enregistrer ».
- **Phrase clé** : « Il ne voit que ses formations. La note est vérifiée dans la page,
  puis dans l'API. Et 20 est accepté : la borne est comprise. »
- **Résultat attendu** : « Saisissez une note entre 0 et 20, avec deux décimales au
  plus. », puis « Note enregistrée. »
- **À savoir** : l'étudiant est affiché par référence (`000021`), pas par son nom.
  C'est une limite connue.
- **En cas de panne** : annexe « Saisie des notes ».

### K6. Retour à l'étudiant (0:25)

- **Compte** : `etudiant021`, fenêtre 2
- **Clics** : menu « Mes notes ».
- **Phrase clé** : « L'étudiant voit sa note tout de suite, et seulement les siennes. »
- **Résultat attendu** : notes 20 et 10, moyenne générale 15 / 20.
- **En cas de panne** : annexe « Vues de l'étudiant sur mobile ».

### K7. Tests et Git (0:35)

- **Compte** : aucun, onglets GitHub de la fenêtre 1
- **Clics** : montrer une exécution de la CI, puis la liste des PR fusionnées.
- **Phrase clé** : « Une branche par tâche, une PR, et trois contrôles à chaque fois :
  les tests Java, le lint et la compilation de l'interface, puis Playwright.
  Adalbert, à toi. »
- **Résultat attendu** : les trois contrôles `backend`, `frontend` et `e2e`.
- **En cas de panne** : diapositive 12, « Tests et travail en équipe ».

## Adalbert : 4 minutes

### A1. Le tableau de bord a changé (1:20)

- **Compte** : administrateur, fenêtre 1
- **Clics** : menu « Tableau de bord », « Actualiser » si besoin.
- **Phrase clé** : « Tout ce que mes collègues ont fait est déjà dans les chiffres.
  Etudiant021 est maintenant cinquième du Top 5, avec 15 de moyenne. »
- **Résultat attendu** :

  | Indicateur | Avant | Après |
  | --- | ---: | ---: |
  | Formations | 30 | 31 |
  | Inscriptions confirmées | 140 | 140 |
  | Moyenne générale | 12,23 | 12,34 |
  | Prix moyen | 462,50 € | 450,81 € |
  | Cinquième du Top 5 des étudiants | Etudiant002 (14,88) | Etudiant021 (15) |

  Les inscriptions confirmées restent à 140 : une validation et une annulation.
- **En cas de panne** : annexe « Tableau de bord ».

### A2. Une agrégation en direct (1:05)

- **Compte** : aucun, shell MongoDB
- **Clics** : coller la requête 2 d'Adalbert dans
  [questions.md](questions.md#adalbert-1) (les 3 formations avec la meilleure
  moyenne), puis montrer `StatsService.topEtudiants`.
- **Phrase clé** : « Filtrer, regrouper, trier, joindre : MongoDB fait le calcul, Java
  lit seulement le résultat. »
- **Résultat attendu** : « Atelier MongoDB » (20), « Formation Demo 14 » (16,33), puis
  « Formation Demo 04 » (16).
- **En cas de panne** : rapport, section 6, qui contient les pipelines.

### A3. L'effet des index (1:05)

- **Compte** : aucun, troisième terminal (variables déjà chargées)
- **Clics** : lancer

  ```bash
  docker compose exec -T mongo mongosh --quiet -u "$MONGO_ROOT_USER" -p "$MONGO_ROOT_PASSWORD" --authenticationDatabase admin "$MONGO_DB" < db/queries/explain.js
  ```

- **Phrase clé** : « Pour les inscriptions d'une formation, on passe de 201 documents
  lus à 7. L'index unique sur l'étudiant et la formation sert deux fois : il est
  rapide, et il interdit les doublons. »
- **Résultat attendu** : requête 1, 31 documents puis 9 ; requête 2, 201 puis 7 ;
  requête 3, 201 puis 1. Le rapport donne 30, 8 et 200 : c'est avant la création de
  l'atelier.
- **En cas de panne** : diapositive 11, « Des index mesurés avec explain ».

### A4. Bilan (0:30)

- **Clics** : revenir au PDF, diapositive 8, puis 9 pour les questions.
- **Phrase clé** : « Nous connaissons nos limites, et nous savons par quoi commencer. »

## Pourquoi montrer la dernière place ainsi

| Solution | Ce qu'elle prouve | Risque en direct |
| --- | --- | --- |
| **Deux navigateurs, formation à une place** | La règle, visible par tous | Faible : le second clic est toujours refusé |
| **Test JUnit** | Deux demandes vraiment parallèles, cinq fois | Faible s'il est lancé avant |
| Deux personnes cliquent « en même temps » | Rien de sûr : l'écart dépend des mains | Le message change d'un essai à l'autre |

Nous combinons donc les deux premières. À dire honnêtement : les deux clics ne sont
pas simultanés, c'est le test qui le prouve.

## Si quelque chose bloque

- **Une étape échoue** : une seule nouvelle tentative, puis le plan de secours.
- **Toute l'application est arrêtée** : `docker compose ps`, puis `make up` pendant
  qu'un autre membre commente les annexes du PDF.
- **Retard** : supprimer L6, puis K7, puis A2. Garder K1, K2 et A1.

## Remettre à zéro après une répétition

`make seed` rétablit les données de démonstration, mais garde l'atelier créé en
direct. L'application refuse de le supprimer, car il a une note. Dans le shell
MongoDB de la base **locale** :

```javascript
const ateliers = db.formations.find({ titre: /^Atelier MongoDB/ }).toArray().map((f) => f._id)
db.inscriptions.deleteMany({ formationId: { $in: ateliers } })
db.formations.deleteMany({ _id: { $in: ateliers } })
```

Relancer ensuite `make seed`.

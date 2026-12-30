# Plateforme de formation : Projet M1 MongoDB

Spring Boot 4 (Java 21) + MongoDB 7 + Next.js, le tout orchestré par Docker Compose (monorepo).

```
backend/   API Spring Boot (Maven wrapper)
frontend/  Next.js (App Router, TypeScript, Tailwind)
db/        init/ (utilisateur applicatif, collections, index), seed/ (données de démonstration), queries/
e2e/       tests Playwright
docs/      cahier des charges, architecture, fiches de tâches
```

## Documentation

- [Architecture](docs/architecture.md)
- [Contribuer](CONTRIBUTING.md)
- [Suivi des tâches](docs/taches/README.md)
- [Cahier des charges fonctionnel](docs/cahier-des-charges-fonctionnel.md)

## Prérequis

| Outil | Pour quoi |
| --- | --- |
| Git, `make`, Docker avec Compose v2 | Lancer le projet |
| `bash`, `openssl` | `make secret` |
| JDK 21 (optionnel) | `make test-local` |
| Node.js 24 et npm (optionnel) | `make e2e` |

**Windows** : travailler dans WSL2 (Ubuntu), avec Docker Desktop et son intégration WSL activée pour la distribution. Cloner le dépôt dans le système de fichiers Linux (`~/...`) et non sous `/mnt/c/...` : les accès y sont lents et le rechargement à chaud peut ne pas voir les modifications. Toutes les commandes ci-dessous se lancent dans le terminal WSL.

## Démarrage de zéro

### 1. Cloner le dépôt

```bash
git clone https://github.com/koddyb/projet-studentp.git
cd projet-studentp
```

Toutes les commandes suivantes se lancent depuis la racine du dépôt.

### 2. Créer et compléter `.env`

```bash
make setup    # crée .env à partir de .env.example (ne remplace pas un .env existant)
make secret   # génère un JWT_SECRET aléatoire et l'écrit dans .env
```

Ouvrir ensuite `.env` et remplacer **chaque valeur `CHANGE_ME`** restante :

| Variable | Contenu |
| --- | --- |
| `MONGO_ROOT_USER`, `MONGO_ROOT_PASSWORD` | Administrateur MongoDB |
| `MONGO_APP_USER`, `MONGO_APP_PASSWORD` | Utilisateur MongoDB de l'API |
| `JWT_SECRET` | Déjà rempli par `make secret` ; au moins 32 octets UTF-8 |

Les mots de passe sont insérés tels quels dans une URI MongoDB : éviter les caractères `@ : / ? # %`. Des valeurs hexadécimales conviennent (`openssl rand -hex 12`). Le fichier `.env` n'est jamais commité.

Vérifier qu'aucun `CHANGE_ME` n'a été oublié :

```bash
grep -noE '^[A-Z_]+=CHANGE_ME' .env   # ne doit rien afficher ; sinon, donne la ligne et le nom de chaque variable à compléter
```

### 3. Démarrer la stack

```bash
make up       # construit, démarre et attend que les services soient prêts
```

Le premier lancement est long (images et dépendances à télécharger). S'il échoue sur le backend, voir [Dépannage](#dépannage).

### 4. Charger les données de démonstration

```bash
make seed
```

Prérequis : `.env` complété (étape 2) et stack démarrée par `make up` (étape 3). La commande exécute [`db/seed/seed.js`](db/seed/seed.js) dans le conteneur `mongo` : 100 étudiants, 20 formateurs, 30 formations, 200 inscriptions et des notes, tous fictifs.

Elle est rejouable sans créer de doublons : les documents de démonstration sont remplacés (`replaceOne` avec `upsert`), donc les modifications faites sur eux sont écrasées. Les autres documents ne sont pas touchés.

### 5. Se connecter

Ouvrir http://localhost:3000, puis se connecter avec un des [comptes de démo](#comptes-de-démo). Un étudiant peut aussi créer son compte sur http://localhost:3000/register.

Aux lancements suivants, `make up` suffit : les données sont conservées.

## Comptes de démo

Créés par `make seed`. **Données fictives, à ne jamais réutiliser** : ces mots de passe sont publics et ne doivent servir ni pour un vrai compte, ni sur une instance accessible à d'autres.

| Email | Mot de passe | Rôle | Ce que le rôle peut faire |
| --- | --- | --- | --- |
| `admin@demo.test` | `Admin123!` | `ADMIN` | Voir les statistiques globales ; créer, modifier et supprimer une formation ; créer et modifier un étudiant ou un formateur ; valider ou refuser une demande d'inscription. Supprimer un étudiant ou un formateur (API) ; lister, désactiver ou réactiver les comptes (API) ; inscrire un étudiant ou annuler une inscription (API) ; saisir une note ou consulter le relevé d'un étudiant (API) ; filtrer les inscriptions par étudiant ou par formation, lister les formations d'un formateur (API) |
| `formateur01@demo.test` | `Formateur123!` | `FORMATEUR` | Consulter le catalogue et le tableau de bord de ses formations ; voir les inscriptions à ses formations et noter celles qui sont confirmées. Filtrer ces inscriptions par étudiant ou par formation (API) ; consulter son profil (API) |
| `etudiant001@demo.test` | `Etudiant123!` | `ETUDIANT` | Consulter les formations ouvertes, ses inscriptions, ses notes et sa moyenne ; demander une inscription, ou l'annuler avant le début de la formation. Consulter son profil (API) |

« (API) » : action disponible dans l'API, sans écran dans l'interface pour le moment. Droits détaillés dans le [contrat d'API](docs/api-contract.md).

**Annulation refusée à l'étudiant de démo** : un étudiant ne peut plus annuler une inscription dès que la formation a commencé, ni une inscription déjà notée (l'API répond `409`). Les dates de démo sont relatives au jour où `make seed` est lancé : les formations 01 à 20 sont déjà commencées, les formations 21 à 30 commencent au moins 45 jours plus tard. Les deux inscriptions de `etudiant001@demo.test` portent sur des formations commencées et sont déjà notées : ce refus est donc attendu, et l'interface n'affiche pas le bouton « Annuler ». Pour montrer une annulation acceptée, utiliser `etudiant021@demo.test` (même mot de passe que `etudiant001@demo.test`), inscrit à la formation 21, à venir et sans note. Relancer `make seed` avant une démo : les formations 21 à 30 ne restent à venir que 45 jours après son lancement.

Pages de l'interface :

| Page | URL | Rôle |
| --- | --- | --- |
| Connexion | http://localhost:3000/login | Public |
| Création d'un compte étudiant | http://localhost:3000/register | Public |
| Accueil | http://localhost:3000 | Tous les rôles (connecté) |
| Tableau de bord | http://localhost:3000/dashboard | Tous les rôles (connecté), avec une vue par rôle |
| Formations | http://localhost:3000/formations | Tous les rôles (connecté) |
| Détail d'une formation | `/formations/{id}` | Tous les rôles (connecté) |
| Création d'une formation | http://localhost:3000/formations/nouvelle | `ADMIN` |
| Modification d'une formation | `/formations/{id}/modifier` | `ADMIN` |
| Étudiants | http://localhost:3000/etudiants | `ADMIN` |
| Création d'un étudiant | http://localhost:3000/etudiants/nouveau | `ADMIN` |
| Modification d'un étudiant | `/etudiants/{id}/modifier` | `ADMIN` |
| Formateurs | http://localhost:3000/formateurs | `ADMIN` |
| Création d'un formateur | http://localhost:3000/formateurs/nouveau | `ADMIN` |
| Modification d'un formateur | `/formateurs/{id}/modifier` | `ADMIN` |
| Inscriptions | http://localhost:3000/inscriptions | Tous les rôles (connecté), avec une vue par rôle |
| Mes notes | http://localhost:3000/mes-notes | `ETUDIANT` |

## URLs

| Service | URL |
| --- | --- |
| Frontend | http://localhost:3000 |
| Santé de l'API | http://localhost:8080/actuator/health |
| MongoDB | `localhost:27017` (depuis la machine locale seulement) |
| Mongo Express (optionnel, après `make dev-tools`) | http://localhost:8081 |

La santé et les routes `/auth/csrf`, `/auth/login` et `/auth/register` sont publiques.
Les autres routes exigent une session. Avant chaque requête modifiant les
données, appeler `GET /auth/csrf`, conserver son cookie et transmettre le
`token` dans l'en-tête `X-CSRF-Token`. Renouveler ce jeton après connexion ou
déconnexion. Voir le [contrat d'API](docs/api-contract.md#session-csrf-et-cors).

Mongo Express n'a pas de mot de passe et se connecte avec le compte administrateur : à réserver au poste local.

## Mode dev et mode prod-like

**Dev** (`make up`) : `docker-compose.override.yml` est chargé automatiquement et monte les sources dans les conteneurs.

- Frontend : rechargement à chaud.
- Backend : pas de rechargement automatique ; après une modification, `docker compose restart backend`.

**Prod-like** (images construites, comme dans la CI) :

```bash
docker compose -f docker-compose.yml up --build -d --wait
```

Ce mode exige un `.env` rempli. Les deux modes partagent le même volume de données.
MongoDB utilise un replica set à un seul membre, nécessaire aux transactions.
Le service `mongo-replica-init` l'initialise et attend l'élection du primaire.
Conserver ensemble les volumes `mongo-data` et `mongo-config` : ce dernier
contient la clé interne MongoDB et ne doit pas être partagé ou commité.
Pour une base existante, effectuer une sauvegarde avant la mise à jour et
conserver les identifiants MongoDB existants.

## Commandes courantes

| Commande | Effet |
| --- | --- |
| `make seed` | Charge les données de démonstration |
| `make logs` | Suit les journaux |
| `make down` | Arrête les services, **conserve** les données |
| `make dev-tools` | Démarre Mongo Express |
| `make clean` | ⚠️ Arrête les services et **efface les volumes, donc toutes les données** de la base (et le cache Maven) |

## Démonstration des opérateurs

[`db/queries/crud-operators.js`](db/queries/crud-operators.js) illustre `$lt`, `$lte`, `$gt`, `updateOne`, `updateMany`, `deleteOne` et `deleteMany` sur une collection `_demo_…` qu'il crée puis supprime, sans toucher aux collections métier. Stack démarrée :

```bash
set -a; . ./.env; set +a
docker compose exec -T mongo mongosh --quiet -u "$MONGO_ROOT_USER" -p "$MONGO_ROOT_PASSWORD" --authenticationDatabase admin "$MONGO_DB" < db/queries/crud-operators.js
```

## Tests

| Commande | Ce qu'elle fait | Prérequis |
| --- | --- | --- |
| `make test` | Tests JUnit dans un conteneur backend | Docker, `.env` rempli |
| `make test-local` | Tests JUnit sur la machine | JDK 21, MongoDB démarré |
| `make e2e` | Tests Playwright (`e2e/`) | Stack démarrée, données de démo (`make seed`), Node.js 24, Chromium de Playwright |

`make test` ne démarre pas MongoDB (`--no-deps`) : lancer `make up` avant les
tests de persistance et de transaction. En local, ces tests utilisent
`TEST_MONGODB_URI` si elle est définie, sinon `MONGODB_URI`, ou à défaut
`mongodb://localhost:27017/formation_test`. Il faut un replica set et les
index uniques sur les emails des collections `utilisateurs` et `etudiants`.
Depuis la machine hôte, pour utiliser le MongoDB de Compose, définir
`TEST_MONGODB_URI` avec les identifiants applicatifs de `.env`, la base
configurée et `?directConnection=true` : le nom interne `mongo` n'est pas
résolu par la machine hôte. Utiliser de préférence une base dédiée aux tests ;
les tests ne suppriment que les documents qu'ils créent.

`make e2e` installe les paquets npm mais pas le navigateur. Une première fois :

```bash
cd e2e && npm ci && npx playwright install --with-deps chromium   # peut demander sudo
cd .. && make up && make seed && make e2e
```

Les tests visent `http://localhost:3000` et `http://localhost:8080` ; les variables `E2E_BASE_URL` et `E2E_API_URL` permettent de changer ces adresses.

La CI (GitHub Actions) tourne sur les pull requests et sur `main` : `./mvnw -B verify`
avec un service MongoDB de test, lint et build du frontend, puis E2E sur la stack
prod-like.

## Dépannage

**Un port est déjà utilisé** : définir dans `.env` `FRONTEND_PORT`, `BACKEND_PORT` ou `MONGO_PORT`, puis relancer `make up`.

- Si `FRONTEND_PORT` change, définir aussi `FRONTEND_ORIGIN` avec le même port et sans chemin : `FRONTEND_PORT=3001` va avec `FRONTEND_ORIGIN=http://localhost:3001`. Sinon l'API refuse les requêtes du navigateur (CORS) et la connexion échoue.
- Si `BACKEND_PORT` change, définir aussi `NEXT_PUBLIC_API_URL` (par exemple `http://localhost:8090`) ; en prod-like, cette valeur est fixée à la construction de l'image (`--build`).

Le port 8081 de Mongo Express n'est pas configurable par variable.

**Modification de `db/init` sans effet, ou échec d'authentification après un changement de mot de passe** : MongoDB n'exécute `db/init` et ne crée les comptes qu'au premier démarrage, sur un **volume vide**. Pour repartir de zéro :

```bash
make clean    # ⚠️ EFFACE toutes les données de la base locale
make up
```

**Le premier `make up` échoue sur le backend** : en mode dev, le conteneur télécharge Maven et les dépendances à son démarrage, et `--wait` peut abandonner avant qu'il soit prêt (environ 2 min 30 : 30 s de grâce, puis 12 essais espacés de 10 s). Suivre `make logs` jusqu'à la fin du démarrage, puis relancer `make up` ; les téléchargements sont conservés dans le volume `maven-cache`.

**Un service ne devient pas prêt** : `docker compose ps`, puis `make logs`.

## Workflow Git

GitHub Flow : branches `feat/*`, `fix/*`, `docs/*`, `chore/*`, pull request avec une relecture et une CI verte, commits au format conventional commits (en anglais). Pas de push direct sur `main`, et jamais de secret dans le dépôt. Détails dans [CONTRIBUTING.md](CONTRIBUTING.md).

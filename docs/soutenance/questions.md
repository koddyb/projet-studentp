# Questions du jury : réponses préparées

Durée : 10 minutes, avec des questions individuelles. Le jury peut interroger
chacun sur tout le projet : chaque liste mélange donc sa partie et le reste.

- [Pour tout le groupe](#pour-tout-le-groupe)
- [Adalbert](#adalbert)
- [Leo](#leo)
- [Koddy](#koddy)
- [Requêtes et modifications en direct](#requêtes-et-modifications-en-direct)

**Comment répondre** : une phrase pour la réponse, une phrase pour la raison, puis
ouvrir le fichier cité. Si on ne sait pas : le dire, et montrer où l'on
chercherait.

Dans ce document, « rapport » désigne [rapport.md](../rapport/rapport.md). Les
classes Java sont dans `backend/src/main/java/fr/iris/formation/`, les tests dans
`backend/src/test/java/fr/iris/formation/`.

## Pour tout le groupe

Chacun doit savoir répondre à ces deux questions, avec la même position que le
rapport (section 9).

**Avez-vous utilisé des outils d'intelligence artificielle ?**
« Oui, et nous l'écrivons dans le rapport. L'équipe s'est aidée d'outils
d'intelligence artificielle pour écrire une partie du code, des tests et de la
documentation, dont le rapport, et pour relire des pull requests. Les choix, la
validation et la fusion des changements sont restés sous la responsabilité de
l'équipe. Je peux vous expliquer le code de votre choix. »

**Vos pull requests ont-elles été relues ?**
« Pas comme prévu. Notre guide demande l'approbation d'un autre membre, mais
aucune PR n'a été approuvée avant sa fusion. GitHub enregistre une seule
approbation, sur la PR 82, environ deux minutes après la fusion. 14 PR ont reçu
une revue automatique, et certaines remarques ont donné des corrections. La
branche `main` n'était pas protégée : c'est la première chose que nous
changerions. »

## Adalbert

### Sa partie : besoins, tableau de bord, agrégations, index

**1. Qu'est-ce qu'un pipeline d'agrégation ?**
Une suite d'étapes exécutées par MongoDB. Chaque étape reçoit les documents de la
précédente. Par exemple : filtrer avec `$match`, regrouper avec `$group`, trier
avec `$sort`.
→ `stats/StatsService.java`, méthode `topFormations`

**2. Pourquoi calculer les statistiques dans MongoDB et pas en Java ?**
Pour ne pas charger toutes les inscriptions en mémoire. La base renvoie seulement
le résultat. Il y a une exception : la moyenne d'un étudiant est calculée en Java,
car ses notes sont déjà lues pour l'affichage.
→ rapport, section 6 ; `inscription/NoteService.java`, méthode `studentGrades`

**3. À quoi servent `$lookup` et `$unwind` ?**
`$lookup` joint une autre collection et renvoie un tableau. `$unwind` transforme ce
tableau en un document par élément. Dans le Top 5, on s'en sert pour récupérer le
titre de la formation.
→ `stats/StatsService.java`, méthodes `topFormations` et `topEtudiants`

**4. Pourquoi un étudiant avec une seule note n'est-il pas dans le Top 5 ?**
C'est notre règle RG-24 : il faut au moins deux notes. Sinon, une seule bonne note
suffirait pour être premier. En cas d'égalité, on compare le nombre de notes, puis
le nom.
→ `stats/StatsService.java`, méthode `topEtudiants`, étape `nombreNotes: { $gte: 2 }`

**5. Comment prouvez-vous qu'un index sert ?**
Avec `explain("executionStats")`. Sans index, chercher les inscriptions d'une
formation lit 200 documents. Avec l'index, 7. Le plan passe de `COLLSCAN` à
`IXSCAN`.
→ `db/queries/explain.js` ; rapport, section 7

**6. Pourquoi ne pas indexer tous les champs ?**
Un index accélère la lecture, mais il ralentit chaque écriture et prend de la
place. Avec 30 formations, un index sur le niveau ou le statut n'apporterait pas
de gain mesuré.
→ rapport, section 7, « Interprétation et limites »

### Le reste du projet

**7. Quels sont les trois rôles et leur différence principale ?**
L'administrateur gère tout. Le formateur note les inscrits de ses formations.
L'étudiant voit ses propres données. La règle dépend donc aussi de la donnée, pas
seulement du rôle.
→ rapport, section 2, « Acteurs et droits »

**8. Comment empêchez-vous une double inscription ?**
Deux protections. Le service cherche une inscription existante, et un index unique
sur la paire étudiant et formation bloque le doublon dans la base.
→ `db/init/01-init.js` ; `inscription/InscriptionService.java`, méthode `create`

**9. D'où viennent les données de démonstration ?**
D'un script qui crée 100 étudiants, 20 formateurs, 30 formations et 200
inscriptions, tous fictifs. On peut le relancer sans créer de doublons, car il
remplace les documents par leur identifiant. Les dates partent du jour du
chargement.
→ `db/seed/seed.js`, fonction `upsert`

**10. Où est stocké le mot de passe ?**
Dans la collection `utilisateurs`, jamais en clair. On garde un hachage BCrypt, qui
est lent et contient un sel aléatoire. L'API ne renvoie jamais ce champ.
→ `config/SecurityConfig.java` ; rapport, section 8

## Leo

### Sa partie : modèle, architecture, connexion, droits, formations, profils

**1. Pourquoi des références et pas des documents imbriqués ?**
Les inscriptions ont leur propre cycle de vie, et on les lit dans les deux sens :
par étudiant et par formation. Imbriquées, elles feraient grossir le document et
seraient plus dures à modifier en parallèle.
→ rapport, section 3 ; `domain/Inscription.java`

**2. Pourquoi séparer `utilisateurs` et `etudiants` ?**
Le compte sert à la connexion, le profil contient les données métier. Ils
partagent le même `_id`. L'email est dans les deux, et une transaction garde les
deux valeurs identiques.
→ `domain/Utilisateur.java` ; `etudiant/EtudiantService.java`

**3. MongoDB n'a pas de clé étrangère. Que faites-vous ?**
Nos services vérifient que la référence existe avant d'écrire. Pour les
suppressions, ils refusent s'il reste des inscriptions en cours ou notées, et
répondent 409.
→ `formation/FormationService.java`, méthodes `validateFormateur` et `delete`

**4. Pourquoi un cookie `HttpOnly` et pas `localStorage` ?**
JavaScript ne peut pas lire ce cookie. Si une faille XSS existe, le script ne peut
pas voler le jeton. En échange, le navigateur envoie le cookie tout seul : il faut
donc une protection CSRF, et nous l'avons.
→ `auth/AuthController.java` ; rapport, section 4

**5. Que contient le jeton JWT ?**
L'émetteur, l'identifiant du compte et deux dates : l'émission et l'expiration,
après 8 heures. Ni le rôle, ni l'email. À chaque requête, l'API relit le compte
dans MongoDB : un compte désactivé est donc bloqué tout de suite.
→ `security/JwtTokens.java` ; `security/JwtCookieFilter.java`

**6. Si je tape l'adresse d'une page interdite, que se passe-t-il ?**
La page affiche un refus. Mais ce n'est pas la vraie protection : si on appelle
l'API directement, elle répond 403. C'est elle qui décide.
→ `security/`, `@PreAuthorize` dans les contrôleurs ;
`frontend/src/components/personnes/PersonnesPage.tsx` (étudiants, formateurs) ;
`frontend/src/components/inscriptions/RoleGate.tsx` (inscriptions, notes)

### Le reste du projet

**7. Pourquoi avez-vous besoin d'un replica set avec un seul serveur ?**
MongoDB n'accepte les transactions que sur un replica set. Avec un seul membre, on
a les transactions, mais pas la tolérance aux pannes.
→ `docker-compose.yml`, service `mongo-replica-init` ; `db/init-replica.js`

**8. Comment évitez-vous une injection NoSQL ?**
Le JSON devient un objet Java typé : on ne peut pas envoyer `$ne` à la place d'un
texte. La recherche est traitée comme du texte simple avec `Pattern.quote`, et les
paramètres d'URL dont le nom contient `$` sont refusés.
→ `security/InputSanitizer.java` ; `formation/FormationService.java`

**9. Quel est l'équivalent de `htmlspecialchars()` dans votre projet ?**
React. Tout texte affiché dans une page est échappé automatiquement. Nous
n'utilisons jamais `dangerouslySetInnerHTML`.
→ rapport, section 8, « XSS et équivalent de `htmlspecialchars()` »

**10. Que vaut une inscription en attente pour la capacité ?**
Elle occupe déjà une place. Sinon, l'administrateur pourrait recevoir plus de
demandes que de places. Si la demande est refusée ou annulée, la place se libère.
→ `inscription/InscriptionService.java`, méthode `create` ; règle RG-16

## Koddy

### Sa partie : inscriptions, dernière place, notes, tests, Git

**1. Deux étudiants cliquent en même temps sur la dernière place. Que se passe-t-il ?**
Un seul est inscrit. Chaque demande modifie d'abord un compteur sur la formation.
Les deux transactions écrivent donc le même document : MongoDB en refuse une, et
l'API répond 409.
→ `inscription/InscriptionService.java`, méthodes `create` et `lockFormation`

**2. Une transaction ne suffisait pas ?**
Non. Les deux demandes insèrent deux documents différents : pour MongoDB, il n'y a
pas de conflit. Le compteur crée ce conflit.
→ rapport, section 4, « Transactions et demandes simultanées »

**3. Comment l'avez-vous testé ?**
Un test JUnit lance deux demandes en parallèle, avec un vrai MongoDB. Il vérifie un
succès, un conflit, et une seule inscription dans la base.
→ `inscription/InscriptionIntegrationTest.java`, test
`concurrentRequestsCannotExceedTheLastPlace`

**4. Quand un étudiant peut-il annuler ?**
Avant le début de la formation, et s'il n'a pas de note. L'inscription n'est pas
supprimée : elle passe à « annulée », pour garder l'historique. Il peut refaire une
demande s'il reste une place.
→ `inscription/InscriptionService.java`, méthode `cancel`

**5. Comment un formateur est-il limité à ses étudiants ?**
Le service compare le formateur de la formation avec l'utilisateur connecté. S'ils
sont différents, l'API répond 403. L'inscription doit aussi être confirmée.
→ `inscription/NoteService.java`, méthode `grade`

**6. Pourquoi certains tests Playwright simulent-ils l'API ?**
Pour vérifier des cas difficiles à provoquer, comme une erreur du serveur. Au commit
de référence du rapport (3088f53, 27 décembre), 28 tests sur 58 le font. Ils
vérifient l'interface, pas l'accord avec l'API : c'est une limite. Les 30 autres
utilisent l'API réelle.
→ `e2e/tests/dashboard.spec.ts` ; rapport, section 11

### Le reste du projet

**7. Que se passe-t-il si on supprime une formation qui a des inscriptions ?**
L'API refuse avec une réponse 409 si une inscription est en attente, confirmée ou
notée. S'il ne reste que des inscriptions annulées sans note, elles sont supprimées
avec la formation, dans la même transaction.
→ `formation/FormationService.java`, méthode `delete`

**8. Qu'est-ce que le CSRF et comment vous protégez-vous ?**
Un autre site pourrait lancer une action avec le cookie de l'utilisateur. Chaque
écriture doit donc porter un jeton dans un en-tête. L'autre site ne peut pas lire
ce jeton.
→ `config/SecurityConfig.java` ; `frontend/src/lib/api.ts`

**9. À quoi sert l'index sur `formationId` dans les inscriptions ?**
À compter vite les places occupées, à filtrer les listes et à accélérer les
jointures des statistiques. Sur nos données, on lit 7 documents au lieu de 200.
→ `db/init/01-init.js` ; rapport, section 7

**10. Que faudrait-il faire avant une vraie mise en production ?**
Limiter les tentatives de connexion, révoquer le jeton à la déconnexion, et ajouter
une politique de sécurité du contenu aux pages. Ensuite, compléter les écrans qui
manquent.
→ rapport, sections 8 et 12

## Requêtes et modifications en direct

### Ouvrir le shell MongoDB

Depuis la racine du dépôt, stack démarrée. À ouvrir **avant** la soutenance :

```bash
set -a; . ./.env; set +a
docker compose exec mongo mongosh --quiet -u "$MONGO_ROOT_USER" -p "$MONGO_ROOT_PASSWORD" --authenticationDatabase admin "$MONGO_DB"
```

Ne jamais afficher le fichier `.env` à l'écran.

### Voir l'effet d'une modification

- **Interface** : la page se recharge toute seule avec `make up`.
- **API** : `docker compose restart backend`, puis attendre que
  <http://localhost:8080/actuator/health> réponde. Chronométrer ce délai avant la
  soutenance, et expliquer la modification pendant l'attente.
- **À la fin** : `git restore <fichier>` pour annuler.

### Adalbert

**Requête 1 : combien d'inscriptions par statut ?**

```javascript
db.inscriptions.aggregate([
  { $group: { _id: "$statut", nombre: { $sum: 1 } } },
  { $sort: { nombre: -1 } }
])
```

**Requête 2 : les 3 formations avec la meilleure moyenne**

```javascript
db.inscriptions.aggregate([
  { $match: { statut: "CONFIRMEE", note: { $ne: null } } },
  { $group: { _id: "$formationId", moyenne: { $avg: "$note" }, notes: { $sum: 1 } } },
  { $sort: { moyenne: -1 } },
  { $limit: 3 },
  { $lookup: { from: "formations", localField: "_id", foreignField: "_id", as: "formation" } },
  { $unwind: "$formation" },
  { $project: { _id: 0, titre: "$formation.titre", moyenne: 1, notes: 1 } }
])
```

**Modification : passer du Top 5 au Top 3 des formations**

1. `stats/StatsService.java`, méthode `topFormations` :

   ```java
   "{ $limit: 3 }",
   ```

2. `frontend/src/components/dashboard/Dashboard.tsx`, titre du graphique :
   `Top 3 des formations (inscriptions confirmées)`.

À dire : « Le test `topFormationsKeepsFiveAndBreaksTiesByTitle` attend cinq lignes.
Il échouera : il faut changer la règle, le test et le contrat d'API ensemble. »

### Leo

**Requête 1 : les formations « Data » à moins de 300 €, de la moins chère à la plus chère**

```javascript
db.formations.find(
  { categorie: "Data", prix: { $lt: NumberDecimal("300") } },
  { _id: 0, titre: 1, prix: 1 }
).sort({ prix: 1 })
```

**Requête 2 : les formations de Formateur01, avec son nom**

```javascript
db.formateurs.aggregate([
  { $match: { email: "formateur01@demo.test" } },
  { $lookup: { from: "formations", localField: "_id", foreignField: "formateurId", as: "formations" } },
  { $project: { _id: 0, nom: 1, "formations.titre": 1, "formations.statut": 1 } }
])
```

**Modification : limiter la capacité d'une formation à 200 places**

Dans `formation/FormationRequest.java` :

```java
import jakarta.validation.constraints.Max;
// ...
@Min(1) @Max(200) int capaciteMax,
```

À montrer : créer une formation avec une capacité de 201. L'API refuse, et le
message s'affiche sous le champ. Il est en anglais (« must be less than or equal to
200 ») : c'est le texte par défaut de Bean Validation.

### Koddy

**Requête 1 : les places restantes de chaque formation à venir**

```javascript
db.formations.aggregate([
  { $match: { dateDebut: { $gt: new Date() } } },
  { $lookup: {
      from: "inscriptions", localField: "_id", foreignField: "formationId",
      pipeline: [{ $match: { statut: { $in: ["EN_ATTENTE", "CONFIRMEE"] } } }],
      as: "occupees"
  } },
  { $project: { _id: 0, titre: 1, restantes: { $subtract: ["$capaciteMax", { $size: "$occupees" }] } } },
  { $sort: { restantes: 1, titre: 1 } }
])
```

Le résultat dépend du moment : après la démonstration, « Atelier MongoDB » est à 0.

**Requête 2 : prouver que l'index unique bloque un doublon**

```javascript
const existante = db.inscriptions.findOne()
db.inscriptions.insertOne({ etudiantId: existante.etudiantId, formationId: existante.formationId, statut: "EN_ATTENTE" })
```

Résultat attendu : erreur `E11000 duplicate key`. Rien n'est écrit.

**Modification : interdire l'annulation moins de 48 heures avant le début**

Dans `inscription/InscriptionService.java`, méthode `cancel` :

```java
import java.time.Duration;
// ...
if (user.role() == Role.ETUDIANT
        && !Instant.now().isBefore(formation.dateDebut().minus(Duration.ofDays(2)))) {
    throw conflict("Annulation impossible moins de 48 heures avant le début.");
}
```

À dire : « Le bouton Annuler reste visible, car l'interface compare seulement avec
la date de début. L'API refuse quand même : c'est elle qui décide. Un test existant
annule la veille du début : il échouera, et il faut l'adapter à la nouvelle règle. »

Test concerné : `createDuplicateCancelAndReactivatePreserveIdentityAndCapacity`, dans
`inscription/InscriptionIntegrationTest.java` (ligne 150).

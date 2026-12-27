# 8. Sécurité de l'application

## Principe général

L'interface masque les actions interdites pour le confort de l'utilisateur, mais
elle n'est pas une protection : une requête peut être envoyée sans passer par
elle. Toutes les vérifications sont donc faites dans l'API. Cette section
complète la note [securite.md](../securite.md).

## Mots de passe

Les mots de passe sont hachés avec BCrypt (`SecurityConfig`), un algorithme
volontairement lent qui ajoute un sel aléatoire. Deux comptes ayant le même mot
de passe ont donc des hachages différents. Le mot de passe en clair n'est jamais
enregistré.

- La longueur minimale est de 8 caractères. Au-delà de 72 octets, le mot de
  passe est refusé, car BCrypt ne prend pas en compte la suite.
- Un email inconnu, un mot de passe faux et un compte inactif donnent la même
  réponse `401`. Pour un email inconnu, `AuthService` compare quand même le mot
  de passe à un hachage factice : le temps de réponse révèle ainsi moins
  facilement si un compte existe.

## Session : JWT en cookie

Après la connexion, `JwtTokens` signe un jeton avec l'algorithme HS256. Il
contient l'émetteur, l'identifiant du compte, la date d'émission et une
expiration à 8 heures. Il ne contient ni le rôle ni l'email.

Le jeton est placé dans le cookie `formation_session`, avec ces attributs
(`AuthController`) :

- `HttpOnly` : JavaScript ne peut pas lire le jeton ;
- `SameSite=Lax` : le cookie n'accompagne pas les écritures lancées par un autre
  site ;
- `Secure` : envoi en HTTPS seulement, activé si la requête est en HTTPS, y
  compris derrière un proxy TLS ;
- `Max-Age` : même durée que le jeton.

À chaque requête, `JwtCookieFilter` vérifie la signature, l'émetteur et
l'expiration, puis relit le compte dans MongoDB. Cette lecture a un coût, mais
elle a un avantage important : la désactivation d'un compte ou un changement de
rôle s'applique dès la requête suivante, sans attendre l'expiration du jeton.

La clé de signature vient de la variable `JWT_SECRET`. L'API refuse de démarrer
si elle fait moins de 32 octets.

## Protection CSRF

Comme le navigateur envoie le cookie automatiquement, un site malveillant
pourrait tenter de déclencher une action au nom de l'utilisateur. Toute écriture
exige donc une preuve supplémentaire. Le client appelle d'abord
`GET /auth/csrf` : il reçoit un jeton dans le corps de la réponse et un cookie
CSRF. Il renvoie ensuite le jeton dans l'en-tête `X-CSRF-Token`. L'API compare
l'en-tête et le cookie, et répond `403` si le jeton est absent ou faux.

Un autre site ne peut pas lire le jeton, car CORS lui interdit l'accès à la
réponse. La règle s'applique aussi à la connexion et à la création de compte. Côté
interface, `frontend/src/lib/api.ts` ajoute l'en-tête à chaque écriture.

## Autorisations

Toutes les routes exigent une session, sauf l'état de santé, le jeton CSRF, la
connexion et la création de compte. Le contrôle se fait ensuite à deux niveaux :

1. **Le rôle**, avec `@PreAuthorize` sur les contrôleurs. Par exemple, seul
   `ADMIN` accède aux suppressions.
2. **L'appartenance de la ressource**, dans le contrôleur ou le service :
   - un étudiant qui demande les notes d'un autre reçoit `403`, avant toute
     lecture de ces notes (`NoteController.studentGrades`) ;
   - un formateur ne note que si `formateurId` de la formation est son propre
     identifiant (`NoteService.grade`) ;
   - la liste des inscriptions est filtrée selon l'utilisateur connecté, même
     sans filtre dans la requête (`InscriptionService.list`).

La création de compte publique attribue toujours le rôle `ETUDIANT`. Un champ
`role` ajouté à la requête est refusé, car les propriétés inconnues ne sont pas
acceptées.

Dans l'interface, `proxy.ts` vérifie seulement la présence du cookie, et les
pages réservées à un rôle le contrôlent avant d'afficher leur contenu. Ces deux
contrôles évitent des écrans inutiles, sans remplacer ceux de l'API.

## Validation et injections

La validation est faite dans le formulaire, pour guider l'utilisateur, puis dans
l'API, seule à faire foi, avec des contraintes comme `@NotBlank` ou `@Email` sur
les DTO.

Une injection NoSQL consiste à envoyer un opérateur, comme `$ne`, à la place
d'une valeur. Plusieurs barrières s'y opposent :

- le JSON est converti en DTO typés : un objet ne peut pas remplacer une chaîne,
  et un champ inconnu est refusé
  (`spring.jackson.deserialization.fail-on-unknown-properties`) ;
- les noms de champs des requêtes sont fixés dans le code, et les tris viennent
  d'une liste autorisée ;
- `Pattern.quote` traite la recherche comme un texte littéral, et non comme une
  expression régulière ;
- les identifiants sont vérifiés avant d'être convertis en `ObjectId` ;
- `InputSanitizer` refuse les paramètres d'URL dont le nom contient `$` ou `.`.

## XSS et équivalent de `htmlspecialchars()`

En PHP, `htmlspecialchars()` convertit les caractères spéciaux au moment de
l'affichage. Dans ce projet, **React joue ce rôle** : toute chaîne insérée dans
le JSX est affichée comme du texte. Si le titre d'une formation contient
`<script>alert(1)</script>`, la page affiche ces caractères sans exécuter le
script.

React propose un contournement, `dangerouslySetInnerHTML` ; il n'est utilisé
nulle part dans `frontend/src`. Les données ne sont pas encodées avant leur
enregistrement : l'encodage dépend du contexte d'affichage, et le faire trop tôt
altérerait les données. Enfin, si une faille XSS subsistait, le cookie
`HttpOnly` empêcherait le script de lire le jeton de session, mais pas d'agir
dans la page ouverte.

## CORS et en-têtes HTTP

Avec les cookies, l'API n'accepte qu'une origine, définie par `FRONTEND_ORIGIN`.
`CorsConfig` refuse au démarrage la valeur `*` ou une adresse avec un chemin.

Les réponses de l'API portent aussi des en-têtes de protection. Ils interdisent
l'affichage dans une iframe (`X-Frame-Options`, `Content-Security-Policy`),
empêchent le navigateur de deviner le type du contenu
(`X-Content-Type-Options`) et limitent les informations transmises
(`Referrer-Policy`, `Permissions-Policy`). `Strict-Transport-Security` impose
HTTPS ; il n'est envoyé qu'en HTTPS.

## Secrets et base de données

Les secrets sont fournis par des variables d'environnement. Le fichier `.env`
est ignoré par Git ; seuls des fichiers d'exemple sont versionnés. L'API se
connecte avec un utilisateur MongoDB limité à la lecture et à l'écriture de sa
base (`db/init/01-init.js`), et non avec le compte administrateur. Dans Docker
Compose, le port de MongoDB n'est ouvert que sur la machine locale.

## Vérification

`AuthIntegrationTest` vérifie les sessions, les attributs du cookie de session
(dont `Secure`), le CSRF et la création de compte.
`SecurityHardeningIntegrationTest` vérifie le CORS, les en-têtes, l'attribut
`Secure` du cookie CSRF derrière un proxy TLS et le rejet des opérateurs MongoDB.
Les tests des règles de droits sont listés dans
[tests-regles.md](../tests-regles.md).

## Limites connues

- Les tentatives de connexion ne sont pas limitées : une protection contre la
  force brute serait nécessaire avant une mise en production.
- La déconnexion efface le cookie, mais ne révoque pas le jeton. Une copie
  resterait valable jusqu'à son expiration, sauf désactivation du compte.
- La politique `Content-Security-Policy` protège les réponses de l'API, pas les
  pages servies par Next.js.
- Le cookie est lié à l'hôte de l'API et `proxy.ts` doit pouvoir le lire : le
  frontend et l'API doivent donc partager le même nom d'hôte.

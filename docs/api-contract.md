# Contrat d'API

Contrat **cible**, à valider en revue ; les routes métier ne sont pas encore
implémentées. Il complète le [cahier des charges](cahier-des-charges-fonctionnel.md)
et le [modèle MongoDB](modele-donnees.md). Les autorisations et règles métier
sont vérifiées par l'API, même si l'interface masque certaines actions.

## Conventions

- Les routes métier sont à la racine, conformément aux chemins prévus par les
  fiches T-010 et T-014. La santé existante est exposée sur
  `GET /actuator/health` et ne fait pas partie du contrat métier ci-dessous.
- Requêtes et réponses JSON en UTF-8 ; `Content-Type: application/json` pour
  les corps JSON. Un corps « — » signifie qu'aucun corps n'est envoyé.
- `id`, `etudiantId`, `formateurId` et `formationId` sont des chaînes de
  24 caractères hexadécimaux. Un identifiant mal formé donne `400`.
- Dates : chaînes ISO 8601 avec fuseau, normalisées en UTC dans les réponses.
  `prix` et `note` sont des nombres JSON décimaux ; leur stockage est en
  `Decimal128`. La valeur `null` est autorisée seulement si indiquée ci-dessous.
- Champs inconnus, valeurs manquantes ou invalides : `400`. Les chaînes
  obligatoires ne sont pas vides après suppression des espaces extérieurs.
  Les emails sont normalisés selon le modèle de données.
- `A` = `ADMIN`, `F` = `FORMATEUR`, `E` = `ETUDIANT` ; « public » signifie
  accessible sans session. Les restrictions sur la ressource s'ajoutent aux
  rôles indiqués.
- Chaque ligne indique le succès et les erreurs métier particulières. Les
  erreurs communes de la section suivante s'appliquent également.

## Erreurs

**Proposition pour T-006** : ce format doit être confirmé dans la PR du socle
backend, qui fait autorité pour son implémentation ; le contrat sera ajusté si
l'équipe retient un autre format.

```json
{
  "timestamp": "2026-01-15T10:30:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "La requête est invalide.",
  "path": "/formations",
  "fieldErrors": [
    { "field": "prix", "message": "Doit être supérieur ou égal à zéro." }
  ]
}
```

`timestamp` est en UTC, `status` est le code HTTP, `code` une chaîne stable,
`message` un message lisible, `path` le chemin sans paramètres de requête et
`fieldErrors` un tableau vide en l'absence d'erreurs de champs. Aucun secret,
mot de passe, détail interne ou trace d'exception n'est renvoyé.

| HTTP | Code | Cas |
| --- | --- | --- |
| `400` | `VALIDATION_ERROR` | Corps, paramètre ou identifiant invalide. |
| `401` | `UNAUTHENTICATED` | Session absente, expirée ou invalide ; identifiants de connexion incorrects ou compte inactif. |
| `403` | `FORBIDDEN` | Rôle ou accès à la ressource interdit, ou protection CSRF invalide. |
| `404` | `NOT_FOUND` | Ressource ou route inexistante (avec une session ; sans session, `401`). |
| `405` | `METHOD_NOT_ALLOWED` | Méthode HTTP non prise en charge par la route. |
| `406` | `NOT_ACCEPTABLE` | Format de réponse demandé (en-tête `Accept`) non disponible. |
| `415` | `UNSUPPORTED_MEDIA_TYPE` | Type de contenu de la requête non pris en charge. |
| `409` | `CONFLICT` | Conflit d'unicité ou opération contraire à une règle de gestion. |
| `500` | `INTERNAL_ERROR` | Erreur inattendue, sans détails techniques dans la réponse. |

Une opération simultanée peut aboutir à `409` même si une vérification préalable
a réussi. Les erreurs `401` et `403` utilisent également ce format.

## Session, CSRF et CORS

La connexion utilise un JWT dans un cookie `httpOnly`, `SameSite` et `Secure`
en HTTPS, y compris derrière un proxy TLS qui envoie `X-Forwarded-Proto: https`.
Le navigateur envoie les cookies avec `credentials: include`. Aucun
JWT ni hachage de mot de passe n'est renvoyé dans un DTO. La session est
refusée si son compte est devenu inactif.

Pour protéger les cookies envoyés automatiquement, le client appelle
`GET /auth/csrf`, puis transmet le `token` reçu dans l'en-tête
`X-CSRF-Token` de toute requête `POST`, `PUT`, `PATCH` ou `DELETE`, y compris
l'inscription, la connexion et la déconnexion. Le serveur lie le jeton à un
cookie de protection et vérifie leur correspondance ; la validation ne doit pas
reposer sur un jeton fourni uniquement par le client. Le client renouvelle le
jeton après connexion ou déconnexion. Le cookie JWT reste illisible par
JavaScript. Le mécanisme CSRF et les attributs des cookies sont établis en
T-010 ; la configuration CORS est réalisée en T-024.

CORS autorise uniquement l'origine exacte définie par `FRONTEND_ORIGIN`
(`http://localhost:3000` par défaut) et les credentials ; pas d'origine `*`
avec credentials. En production, définir cette variable sur l'origine HTTPS du
frontend et vérifier les attributs des cookies sans affaiblir la protection
CSRF.

| Méthode et chemin | Rôle | Corps → réponse | Succès | Erreurs particulières |
| --- | --- | --- | --- | --- |
| `GET /auth/csrf` | public | — → `CsrfToken` | `200` | — |
| `POST /auth/register` | public | `InscriptionCompte` → `Etudiant` | `201` | `409` email déjà utilisé |
| `POST /auth/login` | public | `Connexion` → `Session` et cookie JWT | `200` | `401` identifiants invalides ou compte inactif |
| `GET /auth/me` | A, F, E | — → `Session` | `200` | — |
| `POST /auth/logout` | A, F, E | — → — ; expire le cookie JWT | `204` | — |

```text
CsrfToken = { token: string }
Connexion = { email: string, motDePasse: string }
Session = { id: string, email: string, role: Role, statut: StatutCompte }
InscriptionCompte = { nom: string, prenom: string, email: string,
                       motDePasse: string, niveau: Niveau }
```

L'auto-inscription crée un compte `ETUDIANT` actif, sans accepter de rôle ou de
statut fourni par le client. Elle ne connecte pas automatiquement l'utilisateur.
L'administrateur peut également créer un compte étudiant via `POST /etudiants`.
Les mots de passe ne figurent jamais dans les réponses.

## Types communs

```text
Role = "ADMIN" | "FORMATEUR" | "ETUDIANT"
StatutCompte = "ACTIF" | "INACTIF"
Niveau = "L1" | "L2" | "L3" | "M1" | "M2"
StatutFormation = "BROUILLON" | "OUVERTE" | "TERMINEE" | "ANNULEE"
StatutInscription = "EN_ATTENTE" | "CONFIRMEE" | "ANNULEE"
Page<T> = { content: T[], page: integer, size: integer,
            totalElements: integer, totalPages: integer }
```

Les listes paginées acceptent `page` (base 0, défaut `0`) et `size` (défaut
`20`, entre `1` et `100`). `sort` prend la forme `champ,asc` ou `champ,desc`
et ne peut utiliser que les champs listés pour chaque ressource. Un tri par
identifiant ascendant départage les égalités ; un champ, une direction ou une
page invalide renvoie `400`. Une page au-delà du dernier résultat renvoie une
liste vide avec les totaux réels. Les filtres omis ne limitent pas les résultats.
Les recherches textuelles sont littérales et insensibles à la casse ; les
caractères spéciaux des expressions régulières sont échappés.

## Comptes, étudiants et formateurs

```text
Compte = { id: string, email: string, role: Role,
           statut: StatutCompte, dateCreation: string }
StatutCompteUpdate = { statut: StatutCompte }
Etudiant = { id: string, nom: string, prenom: string, email: string,
             niveau: Niveau, statut: StatutCompte, dateCreation: string }
EtudiantCreate = { nom: string, prenom: string, email: string,
                   motDePasse: string, niveau: Niveau }
EtudiantUpdate = { nom: string, prenom: string, email: string, niveau: Niveau }
Formateur = { id: string, nom: string, prenom: string, email: string,
              specialite: string, statut: StatutCompte }
FormateurCreate = { nom: string, prenom: string, email: string,
                    motDePasse: string, specialite: string }
FormateurUpdate = { nom: string, prenom: string, email: string, specialite: string }
```

`PUT` remplace tous les champs du DTO indiqué. Pour modifier le statut,
utiliser exclusivement la route dédiée ; une désactivation conserve les
inscriptions et notes et applique RG-28. La suppression physique des profils
et comptes est contrôlée par RG-20 et RG-21 : `409` seulement s'il existe une
inscription en attente, confirmée ou notée ; sinon les inscriptions annulées
sans note sont purgées avec la ressource. Un formateur auquel une formation est
rattachée ne peut pas être supprimé.

| Méthode et chemin | Rôle | Corps → réponse | Succès | Erreurs particulières |
| --- | --- | --- | --- | --- |
| `GET /utilisateurs` | A | — → `Page<Compte>` | `200` | — |
| `PATCH /utilisateurs/{id}/statut` | A | `StatutCompteUpdate` → `Compte` | `200` | `404` compte absent ; `409` désactivation de son propre compte |
| `GET /etudiants` | A | — → `Page<Etudiant>` | `200` | — |
| `POST /etudiants` | A | `EtudiantCreate` → `Etudiant` | `201` | `409` email déjà utilisé |
| `GET /etudiants/{id}` | A ; E pour lui-même | — → `Etudiant` | `200` | `404` étudiant absent |
| `PUT /etudiants/{id}` | A | `EtudiantUpdate` → `Etudiant` | `200` | `404` absent ; `409` email déjà utilisé |
| `DELETE /etudiants/{id}` | A | — → — | `204` | `404` absent ; `409` dépendances empêchant la suppression |
| `GET /formateurs` | A | — → `Page<Formateur>` | `200` | — |
| `POST /formateurs` | A | `FormateurCreate` → `Formateur` | `201` | `409` email déjà utilisé |
| `GET /formateurs/{id}` | A ; F pour lui-même | — → `Formateur` | `200` | `404` formateur absent |
| `PUT /formateurs/{id}` | A | `FormateurUpdate` → `Formateur` | `200` | `404` absent ; `409` email déjà utilisé |
| `DELETE /formateurs/{id}` | A | — → — | `204` | `404` absent ; `409` dépendances empêchant la suppression |
| `GET /formateurs/{id}/formations` | A ; F pour lui-même | — → `Page<Formation>` | `200` | `404` formateur absent |

Filtres et tris :

| Liste | Filtres | Champs de tri ; défaut |
| --- | --- | --- |
| Utilisateurs | `role`, `statut` | `email`, `dateCreation` ; `email,asc` |
| Étudiants | `q` sur nom, prénom ou email ; `niveau`, `statut` | `nom`, `prenom`, `email`, `dateCreation` ; `nom,asc` |
| Formateurs | `q` sur nom, prénom, email ou spécialité ; `statut` | `nom`, `prenom`, `email`, `specialite` ; `nom,asc` |
| Formations d'un formateur | mêmes filtres que la liste des formations | mêmes tris que la liste des formations |

## Formations

```text
Formation = { id: string, titre: string, description: string, categorie: string,
              niveau: Niveau, prix: number, dureeHeures: integer,
              capaciteMax: integer, formateurId: string, dateDebut: string,
              dateFin: string, statut: StatutFormation }
FormationWrite = { titre: string, description: string, categorie: string,
                   niveau: Niveau, prix: number, dureeHeures: integer,
                   capaciteMax: integer, formateurId: string, dateDebut: string,
                   dateFin: string, statut: StatutFormation }
```

`prix >= 0`, `dureeHeures > 0`, `capaciteMax > 0` et `dateFin > dateDebut`.
Une nouvelle affectation exige un formateur actif. Une capacité ne peut pas
être réduite sous le nombre d'inscriptions en attente ou confirmées. La mise à
jour du statut applique RG-30 et RG-32 ; la suppression applique RG-20 et RG-21.

Un étudiant ne voit que les formations `OUVERTE` : la liste est filtrée (un
filtre `statut` différent donne une liste vide). Le détail d'une autre
formation reste lisible s'il y a une inscription en attente, confirmée ou notée ;
sinon (aucune inscription ou inscription annulée sans note), il répond `404`. `ADMIN` et `FORMATEUR` voient tous les statuts.

| Méthode et chemin | Rôle | Corps → réponse | Succès | Erreurs particulières |
| --- | --- | --- | --- | --- |
| `GET /formations` | A, F, E | — → `Page<Formation>` | `200` | — |
| `POST /formations` | A | `FormationWrite` → `Formation` | `201` | `404` formateur absent ; `409` formateur inactif |
| `GET /formations/{id}` | A, F, E | — → `Formation` | `200` | `404` formation absente, ou non `OUVERTE` pour un étudiant qui n'y est pas inscrit |
| `PUT /formations/{id}` | A | `FormationWrite` → `Formation` | `200` | `404` formation ou formateur absent ; `409` capacité ou affectation impossible |
| `DELETE /formations/{id}` | A | — → — | `204` | `404` absent ; `409` dépendances empêchant la suppression |

La liste accepte `q` sur titre ou description, `categorie`, `niveau`,
`statut` et `formateurId`. Tris : `titre`, `categorie`, `niveau`, `prix`,
`dateDebut` ; défaut `titre,asc`. Le filtre `niveau` concerne le niveau visé
de la formation, ajouté au modèle de données pour répondre à T-012.

## Inscriptions et notes

```text
InscriptionCreate = { etudiantId: string, formationId: string }
Inscription = { id: string, etudiantId: string, formationId: string,
                dateInscription: string, statut: StatutInscription,
                note: number | null }
NoteUpdate = { note: number }
NotesEtudiant = { etudiantId: string, notes: Inscription[], moyenne: number | null }
```

`note` vaut `null` si aucune note n'existe, sinon elle est comprise entre 0 et
20 inclus. La moyenne est calculée sur les notes des inscriptions confirmées,
arrondie à deux décimales ; elle vaut `null` en l'absence de note.

| Méthode et chemin | Rôle | Corps → réponse | Succès | Erreurs particulières |
| --- | --- | --- | --- | --- |
| `POST /inscriptions` | A ; E pour lui-même | `InscriptionCreate` → `Inscription` | `201` création ; `200` réactivation | `404` étudiant ou formation absent ; `409` doublon, capacité ou statut incompatible |
| `GET /inscriptions` | A ; F pour ses formations ; E pour lui-même | — → `Page<Inscription>` | `200` | `403` filtre hors périmètre |
| `GET /inscriptions/{id}` | A ; F responsable ; E concerné | — → `Inscription` | `200` | `404` inscription absente |
| `POST /inscriptions/{id}/valider` | A | — → `Inscription` | `200` | `404` absent ; `409` transition impossible |
| `POST /inscriptions/{id}/refuser` | A | — → `Inscription` | `200` | `404` absent ; `409` transition impossible |
| `POST /inscriptions/{id}/annuler` | A ; E concerné | — → `Inscription` | `200` | `404` absent ; `409` annulation interdite |
| `PUT /inscriptions/{id}/note` | A ; F responsable | `NoteUpdate` → `Inscription` | `200` | `404` absent ; `409` inscription non confirmée |
| `GET /etudiants/{id}/notes` | A ; E concerné | — → `NotesEtudiant` | `200` | `404` étudiant absent |

La liste accepte `etudiantId`, `formationId` et `statut` ; tris `dateInscription`
ou `statut`, par défaut `dateInscription,desc`. Les résultats sont toujours
limités aux ressources autorisées, même sans filtre. La liste par étudiant ou
par formation utilise ces filtres. Un formateur ne voit les inscriptions et
notes que de ses formations ; un étudiant ne voit que les siennes.

Une demande exige un étudiant actif et une formation ouverte. `EN_ATTENTE` et
`CONFIRMEE` occupent une place ; la capacité est garantie même sous demandes
simultanées. Une nouvelle demande après annulation réactive la même inscription.
Validation, refus et annulation respectent RG-15 à RG-19 et RG-31 ; une
inscription notée ne peut pas être annulée.

## Statistiques

```text
Totaux = { etudiants: integer, formateurs: integer,
           formations: integer, inscriptions: integer }
InscriptionsParFormation = { formationId: string, titre: string, nombre: integer }
FormationsParCategorie = { categorie: string, nombre: integer }
PrixMoyen = { prixMoyen: number | null }
MoyenneGenerale = { moyenne: number | null }
TopEtudiant = { etudiantId: string, nom: string, prenom: string,
                moyenne: number, nombreNotes: integer }
```

| Méthode et chemin | Rôle | Corps → réponse | Succès | Erreurs particulières |
| --- | --- | --- | --- | --- |
| `GET /stats/totaux` | A | — → `Totaux` | `200` | — |
| `GET /stats/inscriptions-par-formation` | A | — → `InscriptionsParFormation[]` | `200` | — |
| `GET /stats/formations-par-categorie` | A | — → `FormationsParCategorie[]` | `200` | — |
| `GET /stats/prix-moyen` | A | — → `PrixMoyen` | `200` | — |
| `GET /stats/moyenne-generale` | A | — → `MoyenneGenerale` | `200` | — |
| `GET /stats/top-formations` | A | — → `InscriptionsParFormation[]` | `200` | — |
| `GET /stats/top-etudiants` | A | — → `TopEtudiant[]` | `200` | — |
| `GET /stats/mes-formations` | F | — → `StatistiquesFormation[]` | `200` | — |

```text
StatistiquesFormation = { formationId: string, titre: string,
                           inscriptionsConfirmees: integer, moyenne: number | null }
```

Les nombres d'inscriptions et les moyennes ne comptent que les inscriptions
confirmées. Sans valeur, les moyennes et le prix moyen valent `null`. Les
tableaux vides valent `[]`. Les top 5 respectent RG-24 et RG-25 ; le tableau
du formateur ne contient que ses propres formations.

## Points de validation

- T-006 doit confirmer le format d'erreur proposé avant son utilisation par le
  backend et le client HTTP.
- La stratégie de jeton CSRF et les attributs des cookies sont établis en T-010 ;
  le CORS limité à `FRONTEND_ORIGIN` et les en-têtes HTTP sont configurés en T-024.
- La revue de T-005 doit recueillir un commentaire de validation des membres
  chargés du modèle/backend et de l'interface (M1 et M3).

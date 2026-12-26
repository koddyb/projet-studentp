# Tests des règles de gestion

Ce tableau associe chaque règle de gestion de la fiche [T-026](taches/T-026-rules-tests.md) aux tests JUnit qui la vérifient.
Les numéros RG renvoient au [cahier des charges fonctionnel](cahier-des-charges-fonctionnel.md).
Les chemins sont relatifs à `backend/src/test/java/fr/iris/formation/`.

| Règle | RG | Cas vérifié | Fichier | Méthode |
|---|---|---|---|---|
| Email unique à la création de compte | RG-01, RG-11 | Seconde inscription avec le même email : 409 | `security/AuthIntegrationTest.java` | `registrationCreatesAccountAndProfileAndRejectsRoleInjection` |
| | RG-01 | Email déjà pris par un profil : 409, aucun compte créé | `security/AuthIntegrationTest.java` | `registrationRollsBackAccountIfProfileInsertFails` |
| Email unique à la création et à la modification de profil | RG-01, RG-11 | Étudiant : 409 à la création et à la modification | `etudiant/EtudiantIntegrationTest.java` | `administratorCreatesAndUpdatesConsistentAccountAndRejectsDuplicate` |
| | RG-02, RG-11 | Formateur : 409 à la création, et à la modification avec l'email d'un étudiant | `formateur/FormateurIntegrationTest.java` | `createUpdateAndDeleteKeepAccountAndProfileConsistent` |
| Pas de double inscription | RG-03, RG-19 | Seconde demande : 409 ; après annulation, la même inscription est réactivée | `inscription/InscriptionIntegrationTest.java` | `createDuplicateCancelAndReactivatePreserveIdentityAndCapacity` |
| Capacité maximale | RG-04, RG-16 | Formation complète : 409 | `inscription/InscriptionIntegrationTest.java` | `createDuplicateCancelAndReactivatePreserveIdentityAndCapacity` |
| | RG-04 | Deux demandes simultanées pour la dernière place : une seule acceptée | `inscription/InscriptionIntegrationTest.java` | `concurrentRequestsCannotExceedTheLastPlace` |
| | RG-04 | Demande et baisse de capacité simultanées : pas de dépassement | `inscription/InscriptionIntegrationTest.java` | `enrollmentAndCapacityReductionCannotOverbook` |
| | RG-04, RG-16 | Capacité abaissée sous le nombre d'inscriptions actives : refus | `formation/FormationServiceTest.java` | `updateRejectsCapacityBelowActiveEnrollments` |
| Note entre 0 et 20 | RG-05 | Notes de 0 à 20 (bornes incluses) acceptées | `inscription/NoteIntegrationTest.java` | `acceptsAnyGradeFromZeroToTwentyWithTwoDecimals` |
| | RG-05, RG-10 | Notes hors bornes ou mal formées : 400, rien n'est modifié | `inscription/NoteIntegrationTest.java` | `rejectsInvalidGradesWithoutChangingAnything` |
| Un étudiant ne voit que ses notes | RG-06 | Notes d'un autre étudiant : 403 | `inscription/NoteIntegrationTest.java` | `studentsOnlySeeTheirOwnGrades` |
| | RG-06 | Inscription (qui porte la note) d'un autre étudiant : 403 et absente de sa liste | `inscription/InscriptionIntegrationTest.java` | `rolesAndFiltersLimitAccessToTheAppropriateResources` |
| Un formateur ne note que ses étudiants | RG-07, RG-22 | Formateur d'une autre formation : 403 ; formateur responsable et administrateur : 200 | `inscription/NoteIntegrationTest.java` | `onlyTheAdministratorAndTheResponsibleTrainerCanGrade` |
| Suppression réservée à l'administrateur | RG-08 | Étudiant : 401 sans session, 403 pour un formateur et pour l'étudiant lui-même, rien n'est supprimé | `rules/PersonDeletionRoleIntegrationTest.java` | `onlyTheAdministratorCanDeleteAStudent` |
| | RG-08 | Formateur : 401 sans session, 403 pour un étudiant, rien n'est supprimé | `rules/PersonDeletionRoleIntegrationTest.java` | `onlyTheAdministratorCanDeleteATrainer` |
| | RG-08 | Formateur : 403 pour le formateur lui-même | `formateur/FormateurIntegrationTest.java` | `rolesRestrictCrudAndPersonalResources` |
| | RG-08 | Formation : 401 sans session, 403 pour un formateur (même responsable) et un étudiant | `rules/FormationDeletionIntegrationTest.java` | `onlyTheAdministratorCanDeleteAFormation` |
| Suppression contrôlée d'une formation | RG-09, RG-20 | Avec inscriptions : 409, rien n'est supprimé | `rules/FormationDeletionIntegrationTest.java` | `deletionIsRefusedWhenTheFormationHasInscriptions` |
| | RG-09 | Sans inscription : 204 | `rules/FormationDeletionIntegrationTest.java` | `deletionSucceedsWithoutInscriptions` |
| | RG-21 | Inscriptions annulées sans note seulement : 204, elles sont purgées, pas celles d'une autre formation | `rules/FormationDeletionIntegrationTest.java` | `deletionPurgesCancelledUngradedInscriptions` |
| | RG-20 | Refus pour chaque état bloquant (service) | `inscription/InscriptionIntegrationTest.java` | `pendingEnrollmentBlocksFormationDeletion`, `confirmedEnrollmentBlocksFormationDeletion`, `gradedEnrollmentBlocksFormationDeletion` |
| | RG-20 | Inscription et suppression simultanées : pas d'inscription orpheline | `inscription/InscriptionIntegrationTest.java` | `enrollmentAndFormationDeletionCannotLeaveAnOrphan` |
| Suppression contrôlée d'un étudiant | RG-20 | Avec inscription : 409 ; sans inscription : 204, compte et profil supprimés | `etudiant/EtudiantIntegrationTest.java` | `deleteProtectsDependenciesAndRemovesAccountWithProfile` |
| | RG-20 | 409 pour chaque état bloquant, rien n'est purgé | `etudiant/EtudiantIntegrationTest.java` | `deleteIsRefusedForPendingInscriptionAndPurgesNothing`, `deleteIsRefusedForConfirmedInscriptionAndPurgesNothing`, `deleteIsRefusedForGradedInscriptionAndPurgesNothing` |
| | RG-21 | Inscriptions annulées sans note seulement : 204, elles sont purgées | `etudiant/EtudiantIntegrationTest.java` | `deletePurgesCancelledUngradedInscriptions` |
| Suppression contrôlée d'un formateur | RG-20 | Avec une formation rattachée : 409 | `formateur/FormateurIntegrationTest.java` | `deletionRejectsFormateurWithFormations` |
| | RG-20 | Sans formation : 204, compte et profil supprimés | `formateur/FormateurIntegrationTest.java` | `createUpdateAndDeleteKeepAccountAndProfileConsistent` |

Les index uniques qui protègent aussi RG-01, RG-02, RG-03 et RG-11 sont déclarés dans le modèle Java ; `repository/MongoRepositoryPersistenceTest.java` (`mappedIndexesMatchMongoInitialization`) vérifie cette déclaration.

## Lancer ces tests

Les tests d'intégration utilisent la base indiquée par `TEST_MONGODB_URI`. Elle doit être un replica set (les services utilisent des transactions) et porter les index uniques sur `email` de `utilisateurs` et `etudiants`, comme dans `.github/workflows/ci.yml`.

**Attention :** `make test` fournit au conteneur le `MONGODB_URI` de la base de développement (`docker-compose.yml`). Sans `TEST_MONGODB_URI`, les tests d'intégration se replient sur cette base et y écrivent ; ils ne suppriment que les documents qu'ils créent (voir le [README](../README.md)).

Pour lancer les tests sur un MongoDB jetable (Docker et JDK 21), depuis la racine du dépôt :

```bash
docker run -d --rm --name rules-mongo --tmpfs /data/db -p 127.0.0.1:27053:27053 mongo:7 --port 27053 --replSet rs0 --bind_ip_all
# attendre quelques secondes que MongoDB démarre
docker exec rules-mongo mongosh --quiet --port 27053 --eval 'rs.initiate({_id:"rs0",members:[{_id:0,host:"localhost:27053"}]})'
# attendre quelques secondes l'élection du nœud primaire
docker exec rules-mongo mongosh --quiet --port 27053 formation_test --eval 'db.utilisateurs.createIndex({email:1},{unique:true}); db.etudiants.createIndex({email:1},{unique:true})'
(cd backend && TEST_MONGODB_URI='mongodb://localhost:27053/formation_test?replicaSet=rs0' ./mvnw -B verify)
docker stop rules-mongo
```

Le replica set doit s'annoncer avec le port de l'URI (ici 27053) : avec `localhost:27017`, le pilote se connecterait au MongoDB de développement.

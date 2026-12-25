package fr.iris.formation.inscription;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.MongoException;
import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Inscription;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.domain.StatutInscription;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.formation.FormationRequest;
import fr.iris.formation.formation.FormationService;
import fr.iris.formation.repository.EtudiantRepository;
import fr.iris.formation.repository.FormationRepository;
import fr.iris.formation.repository.InscriptionRepository;
import fr.iris.formation.repository.UtilisateurRepository;
import fr.iris.formation.security.JwtCookieFilter;
import fr.iris.formation.security.JwtTokens;
import jakarta.servlet.http.Cookie;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class InscriptionIntegrationTest {

    private final List<ObjectId> userIds = new ArrayList<>();
    private final List<ObjectId> studentIds = new ArrayList<>();
    private final List<ObjectId> formationIds = new ArrayList<>();
    @Autowired private WebApplicationContext context;
    @Autowired private UtilisateurRepository users;
    @Autowired private EtudiantRepository students;
    @Autowired private FormationRepository formations;
    @Autowired private InscriptionRepository inscriptions;
    @Autowired private InscriptionService service;
    @Autowired private FormationService formationService;
    @Autowired private MongoTemplate mongo;
    @Autowired private JwtTokens tokens;
    private MockMvc mvc;
    private ObjectId admin;
    private ObjectId teacher;
    private ObjectId otherTeacher;
    private ObjectId student;
    private ObjectId otherStudent;
    private ObjectId formation;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = account(Role.ADMIN, StatutCompte.ACTIF);
        teacher = account(Role.FORMATEUR, StatutCompte.ACTIF);
        otherTeacher = account(Role.FORMATEUR, StatutCompte.ACTIF);
        student = student(StatutCompte.ACTIF);
        otherStudent = student(StatutCompte.ACTIF);
        formation = formation(teacher, 2, StatutFormation.OUVERTE, Instant.now().plusSeconds(86400));
    }

    @AfterEach
    void cleanUp() {
        mongo.remove(Query.query(Criteria.where("formationId").in(formationIds)), Inscription.class);
        formationIds.forEach(formations::deleteById);
        studentIds.forEach(students::deleteById);
        userIds.forEach(users::deleteById);
    }

    @Test
    void rolesAndFiltersLimitAccessToTheAppropriateResources() throws Exception {
        ObjectId own = inscription(student, formation, StatutInscription.EN_ATTENTE, null);
        ObjectId other = inscription(otherStudent, formation, StatutInscription.CONFIRMEE, null);
        ObjectId otherFormation = formation(otherTeacher, 2, StatutFormation.OUVERTE,
                Instant.now().plusSeconds(86400));
        ObjectId outside = inscription(otherStudent, otherFormation, StatutInscription.EN_ATTENTE, null);
        mvc.perform(get("/inscriptions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/inscriptions").cookie(cookie(student)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(own.toHexString()));
        mvc.perform(get("/inscriptions").cookie(cookie(student)).param("etudiantId", otherStudent.toHexString()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/inscriptions").cookie(cookie(teacher)).param("formationId", formation.toHexString())
                        .param("statut", "CONFIRMEE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(other.toHexString()));
        mvc.perform(get("/inscriptions").cookie(cookie(teacher)).param("formationId", otherFormation.toHexString()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/inscriptions/" + outside).cookie(cookie(teacher))).andExpect(status().isForbidden());
        mvc.perform(get("/inscriptions/" + other).cookie(cookie(student))).andExpect(status().isForbidden());
        mvc.perform(get("/inscriptions/" + own).cookie(cookie(teacher))).andExpect(status().isOk());
        mvc.perform(get("/inscriptions").cookie(cookie(admin)).param("formationId", formation.toHexString())
                        .param("size", "1").param("sort", "statut,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/inscriptions").cookie(cookie(admin)).param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/inscriptions").cookie(cookie(admin)).param("sort", "note,asc"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/inscriptions").cookie(cookie(admin)).param("formationId", "bad"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/inscriptions").cookie(cookie(student)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(otherStudent, formation)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/inscriptions").cookie(cookie(teacher)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(student, formation)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/inscriptions/" + own + "/valider").cookie(cookie(student)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/inscriptions/" + other + "/annuler").cookie(cookie(student)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void createDuplicateCancelAndReactivatePreserveIdentityAndCapacity() throws Exception {
        MvcResult created = mvc.perform(post("/inscriptions").cookie(cookie(student)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(student, formation)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.statut").value("EN_ATTENTE")).andReturn();
        String id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        mvc.perform(post("/inscriptions").cookie(cookie(student)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(student, formation)))
                .andExpect(status().isConflict());
        mvc.perform(post("/inscriptions/" + id + "/annuler").cookie(cookie(student)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULEE"));
        mvc.perform(post("/inscriptions").cookie(cookie(student)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(student, formation)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"));
        mvc.perform(post("/inscriptions").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(otherStudent, formation)))
                .andExpect(status().isCreated());
        ObjectId thirdStudent = student(StatutCompte.ACTIF);
        mvc.perform(post("/inscriptions").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(thirdStudent, formation)))
                .andExpect(status().isConflict());
    }

    @Test
    void validatesAndRefusesOnlyPendingEnrollmentsForActiveStudentsAndOpenFormations() throws Exception {
        ObjectId pending = inscription(student, formation, StatutInscription.EN_ATTENTE, null);
        mvc.perform(post("/inscriptions/" + pending + "/valider").cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CONFIRMEE"));
        mvc.perform(post("/inscriptions/" + pending + "/refuser").cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isConflict());
        ObjectId inactive = student(StatutCompte.INACTIF);
        ObjectId pendingInactive = inscription(inactive, formation, StatutInscription.EN_ATTENTE, null);
        mvc.perform(post("/inscriptions/" + pendingInactive + "/valider").cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(post("/inscriptions/" + pendingInactive + "/refuser").cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULEE"));
        ObjectId closed = formation(teacher, 2, StatutFormation.TERMINEE, Instant.now().plusSeconds(86400));
        ObjectId pendingClosed = inscription(student, closed, StatutInscription.EN_ATTENTE, null);
        mvc.perform(post("/inscriptions/" + pendingClosed + "/valider").cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(post("/inscriptions").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(student, closed)))
                .andExpect(status().isConflict());
        mvc.perform(post("/inscriptions").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(inactive, formation)))
                .andExpect(status().isConflict());
    }

    @Test
    void studentReadsANonOpenFormationOnlyWithALiveInscription() throws Exception {
        ObjectId finished = formation(teacher, 3, StatutFormation.TERMINEE, Instant.now().minusSeconds(86400));
        String path = "/formations/" + finished;
        mvc.perform(get(path).cookie(cookie(student))).andExpect(status().isNotFound());
        inscription(student, finished, StatutInscription.CONFIRMEE, null);
        inscription(otherStudent, finished, StatutInscription.ANNULEE, null);
        mvc.perform(get(path).cookie(cookie(student))).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(finished.toHexString()));
        mvc.perform(get(path).cookie(cookie(otherStudent))).andExpect(status().isNotFound());
        mvc.perform(get("/formations").cookie(cookie(student)).param("statut", "TERMINEE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void studentListsOnlyOpenFormations() throws Exception {
        ObjectId draft = formation(otherTeacher, 1, StatutFormation.BROUILLON, Instant.now().plusSeconds(86400));
        ObjectId open = formation(otherTeacher, 1, StatutFormation.OUVERTE, Instant.now().plusSeconds(86400));
        mvc.perform(get("/formations").cookie(cookie(student)).param("formateurId", otherTeacher.toHexString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(open.toHexString()));
        mvc.perform(get("/formations").cookie(cookie(admin)).param("formateurId", otherTeacher.toHexString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/formations/" + draft).cookie(cookie(student))).andExpect(status().isNotFound());
        mvc.perform(get("/formations/" + open).cookie(cookie(student))).andExpect(status().isOk());
    }

    @Test
    void cancellationHonorsStartDateAndGrades() throws Exception {
        ObjectId started = formation(teacher, 2, StatutFormation.OUVERTE, Instant.now().minusSeconds(60));
        ObjectId enrollment = inscription(student, started, StatutInscription.CONFIRMEE, null);
        mvc.perform(post("/inscriptions/" + enrollment + "/annuler").cookie(cookie(student)).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(post("/inscriptions/" + enrollment + "/annuler").cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isOk());
        ObjectId graded = inscription(student, formation, StatutInscription.CONFIRMEE, BigDecimal.TEN);
        mvc.perform(post("/inscriptions/" + graded + "/annuler").cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isConflict());
        assertThat(inscriptions.findById(graded).orElseThrow().statut()).isEqualTo(StatutInscription.CONFIRMEE);
    }

    @Test
    void deletingFormationRequiresNoActiveOrGradedEnrollments() {
        ObjectId empty = formation(teacher, 1, StatutFormation.OUVERTE, Instant.now().plusSeconds(86400));
        formationService.delete(empty);
        assertThat(formations.findById(empty)).isEmpty();
        assertThatThrownBy(() -> formationService.delete(empty))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        ObjectId cancelled = inscription(student, formation, StatutInscription.ANNULEE, null);
        formationService.delete(formation);
        assertThat(formations.findById(formation)).isEmpty();
        assertThat(inscriptions.findById(cancelled)).isEmpty();
    }

    @Test
    void pendingEnrollmentBlocksFormationDeletion() {
        assertFormationDeletionRefused(StatutInscription.EN_ATTENTE, null);
    }

    @Test
    void confirmedEnrollmentBlocksFormationDeletion() {
        assertFormationDeletionRefused(StatutInscription.CONFIRMEE, null);
    }

    @Test
    void gradedEnrollmentBlocksFormationDeletion() {
        assertFormationDeletionRefused(StatutInscription.ANNULEE, BigDecimal.TEN);
    }

    private void assertFormationDeletionRefused(StatutInscription statut, BigDecimal note) {
        ObjectId blocking = inscription(student, formation, statut, note);
        ObjectId cancelled = inscription(otherStudent, formation, StatutInscription.ANNULEE, null);
        assertThatThrownBy(() -> formationService.delete(formation))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(formations.findById(formation)).isPresent();
        assertThat(inscriptions.findById(blocking)).isPresent();
        assertThat(inscriptions.findById(cancelled)).isPresent();
    }

    @RepeatedTest(5)
    void concurrentRequestsCannotExceedTheLastPlace() throws Exception {
        ObjectId lastPlace = formation(teacher, 1, StatutFormation.OUVERTE, Instant.now().plusSeconds(86400));
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Démarrage concurrent impossible.");
                }
                return service.create(student, lastPlace);
            });
            var second = executor.submit(() -> {
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Démarrage concurrent impossible.");
                }
                return service.create(otherStudent, lastPlace);
            });
            start.countDown();
            int successes = 0;
            int conflicts = 0;
            for (var result : List.of(first, second)) {
                try {
                    result.get(20, TimeUnit.SECONDS);
                    successes++;
                } catch (ExecutionException exception) {
                    assertThat(exception.getCause()).isInstanceOf(BusinessException.class);
                    assertThat(((BusinessException) exception.getCause()).getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    conflicts++;
                }
            }
            assertThat(successes).isEqualTo(1);
            assertThat(conflicts).isEqualTo(1);
        }
        assertThat(mongo.count(Query.query(Criteria.where("formationId").is(lastPlace)
                .and("statut").in(StatutInscription.EN_ATTENTE, StatutInscription.CONFIRMEE)),
                Inscription.class)).isEqualTo(1);
    }

    @RepeatedTest(5)
    void enrollmentAndFormationDeletionCannotLeaveAnOrphan() throws Exception {
        ObjectId target = formation(teacher, 1, StatutFormation.OUVERTE, Instant.now().plusSeconds(86400));
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var create = executor.submit(() -> {
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Démarrage concurrent impossible.");
                }
                service.create(student, target);
                return true;
            });
            var remove = executor.submit(() -> {
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Démarrage concurrent impossible.");
                }
                formationService.delete(target);
                return true;
            });
            start.countDown();
            int successes = 0;
            for (var result : List.of(create, remove)) {
                if (completedOrConflict(result)) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);
        }
        long count = mongo.count(Query.query(Criteria.where("formationId").is(target)), Inscription.class);
        assertThat(count == 0 || formations.existsById(target)).isTrue();
    }

    @RepeatedTest(5)
    void enrollmentAndCapacityReductionCannotOverbook() throws Exception {
        ObjectId target = formation(teacher, 2, StatutFormation.OUVERTE, Instant.now().plusSeconds(86400));
        inscription(student, target, StatutInscription.EN_ATTENTE, null);
        Formation existing = formations.findById(target).orElseThrow();
        FormationRequest request = new FormationRequest(existing.titre(), existing.description(), existing.categorie(),
                existing.niveau(), existing.prix(), existing.dureeHeures(), 1, teacher.toHexString(),
                existing.dateDebut(), existing.dateFin(), existing.statut());
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var create = executor.submit(() -> {
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Démarrage concurrent impossible.");
                }
                service.create(otherStudent, target);
                return true;
            });
            var reduce = executor.submit(() -> {
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Démarrage concurrent impossible.");
                }
                formationService.update(target, request);
                return true;
            });
            start.countDown();
            int successes = 0;
            for (var result : List.of(create, reduce)) {
                if (completedOrConflict(result)) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);
        }
        long count = mongo.count(Query.query(Criteria.where("formationId").is(target)
                .and("statut").in(StatutInscription.EN_ATTENTE, StatutInscription.CONFIRMEE)), Inscription.class);
        assertThat(count).isLessThanOrEqualTo(formations.findById(target).orElseThrow().capaciteMax());
    }

    private boolean completedOrConflict(Future<Boolean> result) throws Exception {
        try {
            return result.get(20, TimeUnit.SECONDS);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof BusinessException business) {
                assertThat(business.getStatus()).isIn(HttpStatus.CONFLICT, HttpStatus.NOT_FOUND);
                return false;
            }
            while (cause != null && !(cause instanceof MongoException)) {
                cause = cause.getCause();
            }
            assertThat(cause).isInstanceOf(MongoException.class);
            assertThat(((MongoException) cause).getCode()).isEqualTo(112);
            return false;
        }
    }

    private ObjectId account(Role role, StatutCompte statut) {
        ObjectId id = new ObjectId();
        userIds.add(id);
        users.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, statut, Instant.now()));
        return id;
    }

    private ObjectId student(StatutCompte statut) {
        ObjectId id = account(Role.ETUDIANT, statut);
        studentIds.add(id);
        students.insert(new Etudiant(id, "Doe", "Jane", id + "@example.test", Niveau.M1));
        return id;
    }

    private ObjectId formation(ObjectId formateurId, int capacity, StatutFormation statut, Instant start) {
        ObjectId id = new ObjectId();
        formationIds.add(id);
        formations.insert(new Formation(id, "Formation", "Description", "Test", Niveau.M1, BigDecimal.TEN,
                10, capacity, formateurId, start, start.plusSeconds(3600), statut));
        return id;
    }

    private ObjectId inscription(ObjectId etudiantId, ObjectId formationId, StatutInscription statut,
            BigDecimal note) {
        ObjectId id = new ObjectId();
        inscriptions.insert(new Inscription(id, etudiantId, formationId, Instant.now(), statut, note));
        return id;
    }

    private Cookie cookie(ObjectId id) {
        return new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(id));
    }

    private String body(ObjectId etudiantId, ObjectId formationId) {
        return "{\"etudiantId\":\"" + etudiantId + "\",\"formationId\":\"" + formationId + "\"}";
    }
}

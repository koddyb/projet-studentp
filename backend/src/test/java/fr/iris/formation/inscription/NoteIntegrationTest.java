package fr.iris.formation.inscription;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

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
import fr.iris.formation.security.CurrentUser;
import fr.iris.formation.security.JwtCookieFilter;
import fr.iris.formation.security.JwtTokens;
import jakarta.servlet.http.Cookie;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class NoteIntegrationTest {

    private static final Instant ENROLLED = Instant.parse("2026-01-15T10:00:00Z");

    private final List<ObjectId> userIds = new ArrayList<>();
    private final List<ObjectId> formationIds = new ArrayList<>();
    @Autowired private WebApplicationContext context;
    @Autowired private MongoTemplate mongo;
    @Autowired private JwtTokens tokens;
    @Autowired private InscriptionService enrollmentService;
    @Autowired private NoteService noteService;
    @Autowired private FormationService formationService;
    @Autowired private PlatformTransactionManager transactionManager;
    private MockMvc mvc;
    private ObjectId admin;
    private ObjectId teacher;
    private ObjectId student;
    private ObjectId formation;
    private ObjectId enrollment;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = account(Role.ADMIN);
        teacher = account(Role.FORMATEUR);
        student = student();
        formation = formation(teacher);
        enrollment = enrollment(student, formation, StatutInscription.CONFIRMEE, null, ENROLLED);
    }

    @AfterEach
    void cleanUp() {
        mongo.remove(Query.query(Criteria.where("formationId").in(formationIds)), Inscription.class);
        mongo.remove(Query.query(Criteria.where("_id").in(formationIds)), Formation.class);
        mongo.remove(Query.query(Criteria.where("_id").in(userIds)), Etudiant.class);
        mongo.remove(Query.query(Criteria.where("_id").in(userIds)), Utilisateur.class);
    }

    // --- PUT /inscriptions/{id}/note

    @ParameterizedTest
    @ValueSource(strings = {"0", "20", "0.01", "19.99", "14.5", "20.00", "2e1"})
    void acceptsAnyGradeFromZeroToTwentyWithTwoDecimals(String note) throws Exception {
        grade(enrollment, teacher, "{\"note\":" + note + "}").andExpect(status().isOk())
                .andExpect(jsonPath("$.note").value(new BigDecimal(note).doubleValue()));
        assertThat(storedNote(enrollment)).isEqualByComparingTo(note);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"note\":-0.01}", "{\"note\":20.01}", "{\"note\":-1}", "{\"note\":21}",
            "{\"note\":14.125}", "{\"note\":0.001}", "{\"note\":1e999999}", "{\"note\":1e-999999}", "{}",
            "{\"note\":null}", "{\"note\":\"15\"}", "{\"note\":\"\"}", "{\"note\":\"abc\"}", "{\"note\":true}",
            "{\"note\":[15]}", "{\"note\":{\"$gt\":0}}", "{\"note\":NaN}", "{\"note\":15,\"statut\":\"ANNULEE\"}",
            "15", "null", "", "{\"note\":"})
    void rejectsInvalidGradesWithoutChangingAnything(String body) throws Exception {
        Document before = raw("inscriptions", enrollment);
        grade(enrollment, teacher, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(raw("inscriptions", enrollment)).isEqualTo(before);
    }

    @Test
    void onlyTheAdministratorAndTheResponsibleTrainerCanGrade() throws Exception {
        ObjectId otherTeacher = account(Role.FORMATEUR);
        formation(otherTeacher);
        Document enrollmentBefore = raw("inscriptions", enrollment);
        Document formationBefore = raw("formations", formation);
        String body = "{\"note\":15}";
        mvc.perform(put("/inscriptions/" + enrollment + "/note").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        mvc.perform(put("/inscriptions/" + enrollment + "/note").cookie(cookie(teacher))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        grade(enrollment, student, body).andExpect(status().isForbidden());
        grade(enrollment, otherTeacher, body).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        assertThat(raw("inscriptions", enrollment)).isEqualTo(enrollmentBefore);
        assertThat(raw("formations", formation)).isEqualTo(formationBefore);

        grade(enrollment, teacher, body).andExpect(status().isOk());
        grade(enrollment, admin, "{\"note\":16}").andExpect(status().isOk());
        assertThat(storedNote(enrollment)).isEqualByComparingTo("16");
    }

    @Test
    void checksExistenceThenResponsibilityThenStatus() throws Exception {
        ObjectId otherTeacher = account(Role.FORMATEUR);
        ObjectId pending = enrollment(student(), formation, StatutInscription.EN_ATTENTE, null, ENROLLED);
        String body = "{\"note\":15}";
        grade(new ObjectId(), otherTeacher, body).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        grade(pending, otherTeacher, body).andExpect(status().isForbidden());
        grade(pending, teacher, body).andExpect(status().isConflict());
        mvc.perform(put("/inscriptions/bad/note").cookie(cookie(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @EnumSource(value = StatutInscription.class, names = "CONFIRMEE", mode = EnumSource.Mode.EXCLUDE)
    void onlyConfirmedEnrollmentsCanBeGraded(StatutInscription statut) throws Exception {
        ObjectId target = enrollment(student(), formation, statut, null, ENROLLED);
        Document before = raw("inscriptions", target);
        for (ObjectId user : List.of(teacher, admin)) {
            grade(target, user, "{\"note\":15}").andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }
        assertThat(raw("inscriptions", target)).isEqualTo(before);
    }

    @Test
    void gradingAndCorrectingOnlyChangeTheGradeStoredAsDecimal128() throws Exception {
        // Unknown to the Java model: would be lost if the whole document were rewritten
        mongo.updateFirst(byId(enrollment), Update.update("_autre", "conservé"), "inscriptions");
        Document expected = raw("inscriptions", enrollment);

        for (String note : List.of("12.50", "7.25")) {
            grade(enrollment, teacher, "{\"note\":" + note + "}").andExpect(status().isOk())
                    .andExpect(content().json("""
                            {"id":"%s","etudiantId":"%s","formationId":"%s","dateInscription":"2026-01-15T10:00:00Z",
                             "statut":"CONFIRMEE","note":%s}""".formatted(enrollment, student, formation, note),
                            JsonCompareMode.STRICT));
            expected.put("note", Decimal128.parse(note));
            assertThat(raw("inscriptions", enrollment)).isEqualTo(expected);
        }
    }

    // --- GET /etudiants/{id}/notes

    @Test
    void studentsOnlySeeTheirOwnGrades() throws Exception {
        ObjectId other = student();
        mvc.perform(get("/etudiants/" + student + "/notes")).andExpect(status().isUnauthorized());
        grades(student, student).andExpect(status().isOk());
        grades(student, admin).andExpect(status().isOk());
        grades(student, teacher).andExpect(status().isForbidden());
        String existing = grades(other, student).andExpect(status().isForbidden()).andReturn().getResponse()
                .getContentAsString();
        ObjectId unknown = new ObjectId();
        String missing = grades(unknown, student).andExpect(status().isForbidden()).andReturn().getResponse()
                .getContentAsString();
        // Same answer whether the other student exists or not
        assertThat(withoutVariableParts(existing, other)).isEqualTo(withoutVariableParts(missing, unknown));
        grades(unknown, admin).andExpect(status().isNotFound());
        grades(teacher, admin).andExpect(status().isNotFound());
        mvc.perform(get("/etudiants/bad/notes").cookie(cookie(admin))).andExpect(status().isBadRequest());
    }

    @Test
    void withoutGradeTheListIsEmptyAndTheAverageIsNull() throws Exception {
        grades(student, student).andExpect(status().isOk()).andExpect(content().json(
                "{\"etudiantId\":\"" + student + "\",\"notes\":[],\"moyenne\":null}", JsonCompareMode.STRICT));
    }

    @Test
    void listsOnlyGradedConfirmedEnrollmentsLatestFirstThenById() throws Exception {
        ObjectId oldest = enrollment(student, formation(teacher), StatutInscription.CONFIRMEE, "10",
                ENROLLED.minusSeconds(60));
        ObjectId firstTie = enrollment(student, formation(teacher), StatutInscription.CONFIRMEE, "12", ENROLLED);
        ObjectId secondTie = enrollment(student, formation(teacher), StatutInscription.CONFIRMEE, "0", ENROLLED);
        ObjectId latest = enrollment(student, formation(teacher), StatutInscription.CONFIRMEE, "14",
                ENROLLED.plusSeconds(60));
        // Not reachable through the API, but such grades must stay hidden and out of the average
        enrollment(student, formation(teacher), StatutInscription.ANNULEE, "20", ENROLLED);
        enrollment(student, formation(teacher), StatutInscription.EN_ATTENTE, "20", ENROLLED);
        enrollment(student(), formation, StatutInscription.CONFIRMEE, "20", ENROLLED);

        grades(student, student).andExpect(status().isOk())
                .andExpect(jsonPath("$.notes[*].id", contains(latest.toHexString(), firstTie.toHexString(),
                        secondTie.toHexString(), oldest.toHexString())))
                .andExpect(jsonPath("$.notes[0].formationId").exists())
                .andExpect(jsonPath("$.notes[0].statut").value("CONFIRMEE"))
                .andExpect(jsonPath("$.moyenne").value(9));
    }

    @Test
    void averageIsRoundedHalfUpToTwoDecimals() throws Exception {
        enrollment(student, formation(teacher), StatutInscription.CONFIRMEE, "14.25", ENROLLED);
        enrollment(student, formation(teacher), StatutInscription.CONFIRMEE, "14", ENROLLED);
        grades(student, student).andExpect(jsonPath("$.moyenne").value(14.13));
    }

    @Test
    void averageMatchesTheStatisticsFormula() {
        Random random = new Random(18);
        for (int set = 0; set < 25; set++) {
            ObjectId target = student();
            for (int i = 0; i <= random.nextInt(8); i++) {
                enrollment(target, formation(teacher), StatutInscription.CONFIRMEE,
                        BigDecimal.valueOf(random.nextInt(2001), 2).toPlainString(), ENROLLED);
            }
            // Same rounding expression as the /stats pipelines
            Document expected = mongo.aggregate(Aggregation.newAggregation(
                    Aggregation.match(Criteria.where("etudiantId").is(target)),
                    Aggregation.stage("{ $group: { _id: null, moyenne: { $avg: '$note' } } }"),
                    Aggregation.stage("{ $project: { moyenne: { $divide: [{ $floor: { $add: "
                            + "[{ $multiply: ['$moyenne', 100] }, 0.5] } }, 100] } } }")),
                    "inscriptions", Document.class).getUniqueMappedResult();
            assertThat(noteService.studentGrades(target).moyenne())
                    .isEqualByComparingTo(expected.get("moyenne", Decimal128.class).bigDecimalValue());
        }
    }

    // --- Concurrency: one transaction is held open while the other request runs, so each order is certain

    @Test
    void twoStudentsOfTheSameFormationCanBeGradedAtTheSameTime() {
        ObjectId other = enrollment(student(), formation, StatutInscription.CONFIRMEE, null, ENROLLED);
        transaction().executeWithoutResult(status -> {
            gradeAsTeacher();
            inAnotherThread(() -> noteService.grade(other, new BigDecimal("12"), user(teacher, Role.FORMATEUR)));
        });
        assertEnrollment(StatutInscription.CONFIRMEE, "15");
        assertThat(storedNote(other)).isEqualByComparingTo("12");
    }

    @Test
    void gradingDuringACancellationIsAConflict() {
        transaction().executeWithoutResult(status -> {
            enrollmentService.cancel(enrollment, user(admin, Role.ADMIN));
            assertConflict(failureInAnotherThread(this::gradeAsTeacher));
        });
        assertEnrollment(StatutInscription.ANNULEE, null);
    }

    @Test
    void cancellingDuringAGradingIsAConflict() {
        transaction().executeWithoutResult(status -> {
            gradeAsTeacher();
            assertConflict(failureInAnotherThread(
                    () -> enrollmentService.cancel(enrollment, user(admin, Role.ADMIN))));
        });
        assertEnrollment(StatutInscription.CONFIRMEE, "15");
    }

    @Test
    void gradingFromAStaleReadAfterACancellationIsAConflict() {
        Throwable failure = failureOf(() -> transaction().execute(status -> {
            assertThat(enrollmentService.findInscription(enrollment).statut()).isEqualTo(StatutInscription.CONFIRMEE);
            inAnotherThread(() -> enrollmentService.cancel(enrollment, user(admin, Role.ADMIN)));
            return gradeAsTeacher();
        }));
        assertConflict(failure);
        assertEnrollment(StatutInscription.ANNULEE, null);
    }

    @Test
    void gradingDuringTheCancellationOfTheFormationIsAConflict() {
        transaction().executeWithoutResult(status -> {
            cancelFormation();
            assertConflict(failureInAnotherThread(this::gradeAsTeacher));
        });
        assertEnrollment(StatutInscription.ANNULEE, null);
    }

    @Test
    void gradingFromAStaleReadAfterTheCancellationOfTheFormationIsAConflict() {
        Throwable failure = failureOf(() -> transaction().execute(status -> {
            enrollmentService.findInscription(enrollment);
            inAnotherThread(this::cancelFormation);
            return gradeAsTeacher();
        }));
        assertConflict(failure);
        assertEnrollment(StatutInscription.ANNULEE, null);
    }

    @Test
    void cancellingTheFormationDuringAGradingFailsAndKeepsTheGrade() {
        transaction().executeWithoutResult(status -> {
            gradeAsTeacher();
            assertWriteConflict(failureInAnotherThread(this::cancelFormation));
        });
        assertEnrollment(StatutInscription.CONFIRMEE, "15");
        // The administrator can try again: graded enrollments are kept (RG-30)
        cancelFormation();
        assertEnrollment(StatutInscription.CONFIRMEE, "15");
    }

    @RepeatedTest(10)
    void simultaneousGradingAndCancellationNeverLeaveAGradeOnACancelledEnrollment() {
        race(() -> enrollmentService.cancel(enrollment, user(admin, Role.ADMIN)));
    }

    @RepeatedTest(10)
    void simultaneousGradingAndFormationCancellationNeverLeaveAGradeOnACancelledEnrollment() {
        race(this::cancelFormation);
    }

    private void race(Callable<?> cancellation) {
        CyclicBarrier start = new CyclicBarrier(2);
        CompletableFuture<Throwable> grading = async(() -> {
            start.await(10, TimeUnit.SECONDS);
            return gradeAsTeacher();
        });
        CompletableFuture<Throwable> cancelling = async(() -> {
            start.await(10, TimeUnit.SECONDS);
            return cancellation.call();
        });
        Throwable gradingFailure = grading.orTimeout(20, TimeUnit.SECONDS).join();
        Throwable cancellationFailure = cancelling.orTimeout(20, TimeUnit.SECONDS).join();

        if (gradingFailure == null) {
            assertEnrollment(StatutInscription.CONFIRMEE, "15");
            return;
        }
        assertConflict(gradingFailure);
        // One of the two requests always succeeds
        assertThat(cancellationFailure).isNull();
        assertEnrollment(StatutInscription.ANNULEE, null);
    }

    private InscriptionResponse gradeAsTeacher() {
        return noteService.grade(enrollment, new BigDecimal("15"), user(teacher, Role.FORMATEUR));
    }

    private Object cancelFormation() {
        Formation current = mongo.findById(formation, Formation.class);
        return formationService.update(formation, new FormationRequest(current.titre(), current.description(),
                current.categorie(), current.niveau(), current.prix(), current.dureeHeures(), current.capaciteMax(),
                teacher.toHexString(), current.dateDebut(), current.dateFin(), StatutFormation.ANNULEE));
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private Throwable failureOf(Callable<?> action) {
        try {
            action.call();
            return null;
        } catch (Exception exception) {
            return exception;
        }
    }

    private CompletableFuture<Throwable> async(Callable<?> action) {
        return CompletableFuture.supplyAsync(() -> failureOf(action));
    }

    private Throwable failureInAnotherThread(Callable<?> action) {
        return async(action).orTimeout(20, TimeUnit.SECONDS).join();
    }

    private void inAnotherThread(Callable<?> action) {
        Throwable failure = failureInAnotherThread(action);
        if (failure != null) {
            throw new CompletionException(failure);
        }
    }

    private void assertConflict(Throwable failure) {
        assertThat(failure).isInstanceOf(BusinessException.class);
        assertThat(((BusinessException) failure).getStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    private void assertWriteConflict(Throwable failure) {
        Throwable cause = failure;
        while (cause != null && !(cause instanceof MongoException)) {
            cause = cause.getCause();
        }
        assertThat(cause).isInstanceOf(MongoException.class);
        assertThat(((MongoException) cause).getCode()).isEqualTo(112);
    }

    private void assertEnrollment(StatutInscription statut, String note) {
        Inscription result = mongo.findById(enrollment, Inscription.class);
        assertThat(result.statut()).isEqualTo(statut);
        if (note == null) {
            assertThat(result.note()).isNull();
        } else {
            assertThat(result.note()).isEqualByComparingTo(note);
        }
    }

    // --- Helpers

    private ResultActions grade(ObjectId id, ObjectId user, String body) throws Exception {
        return mvc.perform(put("/inscriptions/" + id + "/note").cookie(cookie(user)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions grades(ObjectId etudiantId, ObjectId user) throws Exception {
        return mvc.perform(get("/etudiants/" + etudiantId + "/notes").cookie(cookie(user)));
    }

    private String withoutVariableParts(String json, ObjectId id) {
        return json.replace(id.toHexString(), "ID").replaceAll("\"timestamp\":\"[^\"]*\"", "");
    }

    private Query byId(ObjectId id) {
        return Query.query(Criteria.where("_id").is(id));
    }

    private Document raw(String collection, ObjectId id) {
        return mongo.findOne(byId(id), Document.class, collection);
    }

    private BigDecimal storedNote(ObjectId id) {
        return raw("inscriptions", id).get("note", Decimal128.class).bigDecimalValue();
    }

    private Cookie cookie(ObjectId id) {
        return new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(id));
    }

    private CurrentUser user(ObjectId id, Role role) {
        return new CurrentUser(id, id + "@example.test", role);
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        userIds.add(id);
        mongo.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, StatutCompte.ACTIF, Instant.now()));
        return id;
    }

    private ObjectId student() {
        ObjectId id = account(Role.ETUDIANT);
        mongo.insert(new Etudiant(id, "Doe", "Jane", id + "@example.test", Niveau.M1));
        return id;
    }

    private ObjectId formation(ObjectId formateurId) {
        ObjectId id = new ObjectId();
        formationIds.add(id);
        Instant start = Instant.parse("2027-01-15T09:00:00Z");
        mongo.insert(new Formation(id, "Formation", "Description", "Test", Niveau.M1, BigDecimal.TEN, 10, 20,
                formateurId, start, start.plusSeconds(3600), StatutFormation.OUVERTE));
        return id;
    }

    private ObjectId enrollment(ObjectId etudiantId, ObjectId formationId, StatutInscription statut, String note,
            Instant date) {
        ObjectId id = new ObjectId();
        mongo.insert(new Inscription(id, etudiantId, formationId, date, statut,
                note == null ? null : new BigDecimal(note)));
        return id;
    }
}

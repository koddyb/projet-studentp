package fr.iris.formation.common;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Formateur;
import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.repository.FormationRepository;
import fr.iris.formation.repository.UtilisateurRepository;
import fr.iris.formation.security.JwtCookieFilter;
import fr.iris.formation.security.JwtTokens;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

/** Uses a real server: MockMvc does not run the servlet container's error page, where the wrong 401 came from. */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class ErrorHandlingIntegrationTest {

    private static final String DETAIL = "detail-interne mongo:27017";

    private final HttpClient client = HttpClient.newHttpClient();
    private final List<ObjectId> ids = new ArrayList<>();
    @Value("${local.server.port}") private int port;
    @Autowired private MongoTemplate mongo;
    @Autowired private JwtTokens tokens;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoSpyBean private FormationRepository formations;
    @MockitoSpyBean private UtilisateurRepository users;
    private String admin;
    private String trainer;

    @BeforeEach
    void setUp() {
        admin = tokens.issue(account(Role.ADMIN));
        trainer = tokens.issue(account(Role.FORMATEUR));
    }

    @AfterEach
    void cleanUp() {
        Query created = Query.query(Criteria.where("_id").in(ids));
        for (Class<?> type : List.of(Formation.class, Etudiant.class, Formateur.class, Utilisateur.class)) {
            mongo.remove(created, type);
        }
    }

    @Test
    void unexpectedErrorInAControllerIsA500WithoutInternalDetails(CapturedOutput logs) throws Exception {
        doThrow(new IllegalStateException(DETAIL)).when(formations).findById(any());
        String path = "/formations/" + new ObjectId();
        assertInternalError(send("GET", path, admin, null), path);
        assertThat(logs).contains(DETAIL).contains("IllegalStateException").contains("\tat ");
    }

    @Test
    void unexpectedErrorWhileReadingTheSessionIsA500WithoutInternalDetails(CapturedOutput logs) throws Exception {
        doThrow(new DataAccessResourceFailureException(DETAIL)).when(users).findById(any());
        assertInternalError(send("GET", "/formations", admin, null), "/formations");
        assertThat(logs).contains(DETAIL).doesNotContain(admin);
    }

    @Test
    void unexpectedErrorOnAPublicRouteIsA500() throws Exception {
        doThrow(new DataAccessResourceFailureException(DETAIL)).when(users).findByEmail(any());
        assertInternalError(send("POST", "/auth/login", null,
                "{\"email\":\"a@example.test\",\"motDePasse\":\"Password1!\"}"), "/auth/login");
    }

    /** The test keeps a transaction open on the same document, so the request always meets a real write conflict. */
    @ParameterizedTest
    @CsvSource({"PUT, formations", "DELETE, formations", "DELETE, etudiants", "DELETE, formateurs"})
    void writeConflictIsA409(String method, String collection) {
        ObjectId trainerId = account(Role.FORMATEUR);
        mongo.insert(new Formateur(trainerId, "Doe", "Jane", trainerId + "@example.test", "Java"));
        ObjectId studentId = account(Role.ETUDIANT);
        mongo.insert(new Etudiant(studentId, "Doe", "Jane", studentId + "@example.test", Niveau.M1));
        ObjectId formationId = new ObjectId();
        ids.add(formationId);
        ObjectId otherTrainer = new ObjectId();
        Instant start = Instant.parse("2027-01-15T09:00:00Z");
        mongo.insert(new Formation(formationId, "Formation", "Description", "Test", Niveau.M1, BigDecimal.TEN, 10, 20,
                otherTrainer, start, start.plusSeconds(3600), StatutFormation.OUVERTE));
        ObjectId target = switch (collection) {
            case "formations" -> formationId;
            case "etudiants" -> studentId;
            default -> trainerId;
        };
        String body = method.equals("DELETE") ? null : """
                {"titre":"Formation","description":"Description","categorie":"Test","niveau":"M1","prix":10,
                 "dureeHeures":10,"capaciteMax":20,"formateurId":"%s","dateDebut":"2027-01-15T09:00:00Z",
                 "dateFin":"2027-01-15T10:00:00Z","statut":"ANNULEE"}""".formatted(otherTrainer);
        String path = "/" + collection + "/" + target;

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            mongo.updateFirst(Query.query(Criteria.where("_id").is(target)), Update.update("_verrou", 1), collection);
            HttpResponse<String> response = send(method, path, admin, body);
            assertError(response, 409, "CONFLICT", path);
            assertThat(JsonPath.<String>read(response.body(), "$.message"))
                    .isEqualTo("Modification simultanée, veuillez réessayer.");
        });
        assertThat(mongo.exists(Query.query(Criteria.where("_id").is(target)), collection)).isTrue();
    }

    @Test
    void frameworkErrorsKeepTheirStatusForAnAuthenticatedUser() {
        assertError(send("GET", "/inconnu", admin, null), 404, "NOT_FOUND", "/inconnu");
        HttpResponse<String> notAllowed = send("PATCH", "/formations", admin, "{}");
        assertError(notAllowed, 405, "METHOD_NOT_ALLOWED", "/formations");
        assertThat(notAllowed.headers().firstValue("Allow").orElseThrow()).contains("GET", "POST");
        assertError(send("POST", "/formations", admin, "abc", "Content-Type", "text/plain"), 415,
                "UNSUPPORTED_MEDIA_TYPE", "/formations");
        assertError(send("GET", "/formations", admin, null, "Accept", "application/xml"), 406, "NOT_ACCEPTABLE",
                "/formations");
        assertError(send("POST", "/formations", admin, "{"), 400, "VALIDATION_ERROR", "/formations");
        assertError(send("POST", "/formations", admin, "{}"), 400, "VALIDATION_ERROR", "/formations");
        assertError(send("GET", "/formations?niveau=X", admin, null), 400, "VALIDATION_ERROR", "/formations");
        assertError(send("GET", "/auth/login", null, null), 405, "METHOD_NOT_ALLOWED", "/auth/login");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/formations", "/inconnu", "/error", "/actuator/env"})
    void everyPrivateOrUnknownRouteStillRequiresASession(String path) {
        assertError(send("GET", path, null, null), 401, "UNAUTHENTICATED", path);
        assertError(send("POST", path, null, "{}"), 401, "UNAUTHENTICATED", path);
    }

    @Test
    void invalidSessionIsStillA401() {
        assertError(send("GET", "/formations", "not-a-token", null), 401, "UNAUTHENTICATED", "/formations");
        String withoutAccount = tokens.issue(new ObjectId());
        assertError(send("GET", "/formations", withoutAccount, null), 401, "UNAUTHENTICATED", "/formations");
    }

    @Test
    void refusedAccessIsStillA403() {
        // @PreAuthorize, then AccessDeniedException thrown by a controller, then missing CSRF token
        assertError(send("GET", "/etudiants", trainer, null), 403, "FORBIDDEN", "/etudiants");
        String other = "/formateurs/" + new ObjectId();
        assertError(send("GET", other, trainer, null), 403, "FORBIDDEN", other);
        HttpResponse<String> withoutCsrf = exchange(request("/formations", admin, "")
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build());
        assertError(withoutCsrf, 403, "FORBIDDEN", "/formations");
    }

    private void assertInternalError(HttpResponse<String> response, String path) {
        assertError(response, 500, "INTERNAL_ERROR", path);
        assertThat(response.body()).doesNotContain("detail-interne", "mongo", "Exception", "trace");
    }

    private void assertError(HttpResponse<String> response, int status, String code, String path) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/json");
        assertThat(JsonPath.<java.util.Map<String, Object>>read(response.body(), "$")).containsOnlyKeys(
                "timestamp", "status", "code", "message", "path", "fieldErrors")
                .containsEntry("status", status).containsEntry("code", code).containsEntry("path",
                        path.replaceFirst("\\?.*", ""));
    }

    private HttpResponse<String> send(String method, String path, String session, String body, String... headers) {
        String csrfCookie = "";
        String csrfToken = null;
        if (!method.equals("GET")) {
            HttpResponse<String> csrf = exchange(request("/auth/csrf", null, "").GET().build());
            csrfCookie = csrf.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
            csrfToken = JsonPath.read(csrf.body(), "$.token");
        }
        HttpRequest.Builder request = request(path, session, csrfCookie).method(method, body == null
                ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (csrfToken != null) {
            request.header("X-CSRF-Token", csrfToken).setHeader("Content-Type", "application/json");
        }
        for (int i = 0; i < headers.length; i += 2) {
            request.setHeader(headers[i], headers[i + 1]);
        }
        return exchange(request.build());
    }

    private HttpRequest.Builder request(String path, String session, String cookie) {
        String cookies = (session == null ? "" : JwtCookieFilter.COOKIE_NAME + "=" + session + "; ") + cookie;
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        return cookies.isEmpty() ? request : request.header("Cookie", cookies);
    }

    private HttpResponse<String> exchange(HttpRequest request) {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (java.io.IOException | InterruptedException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        ids.add(id);
        mongo.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, StatutCompte.ACTIF, Instant.now()));
        return id;
    }
}

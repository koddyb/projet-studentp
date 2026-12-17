package fr.iris.formation.security;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.spec.SecretKeySpec;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.repository.EtudiantRepository;
import fr.iris.formation.repository.UtilisateurRepository;
import jakarta.servlet.http.Cookie;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
@Import(AuthIntegrationTest.RoleController.class)
class AuthIntegrationTest {
    private static final String SECRET = "test-only-signing-key-with-at-least-32-bytes";
    private static final String PASSWORD = "test-password";
    private final List<ObjectId> userIds = new ArrayList<>();
    private final List<ObjectId> studentIds = new ArrayList<>();
    private final List<String> registeredEmails = new ArrayList<>();

    @Autowired private WebApplicationContext context;
    @Autowired private UtilisateurRepository users;
    @Autowired private EtudiantRepository students;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JwtTokens tokens;
    @Autowired private MongoTemplate mongo;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        // Mirror db/init/01-init.js: bare test Mongo has no unique email indexes.
        mongo.indexOps("utilisateurs").createIndex(new Index().on("email", Sort.Direction.ASC).unique());
        mongo.indexOps("etudiants").createIndex(new Index().on("email", Sort.Direction.ASC).unique());
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void cleanup() {
        registeredEmails.forEach(email -> users.findByEmail(email).ifPresent(user -> {
            students.deleteById(user.id());
            users.deleteById(user.id());
        }));
        studentIds.forEach(students::deleteById);
        userIds.forEach(users::deleteById);
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void loginAuthenticatesEachRoleAndEnforcesMethodSecurity(Role role) throws Exception {
        Utilisateur user = user(role, StatutCompte.ACTIF);
        Csrf csrf = csrf();
        MvcResult login = mvc.perform(post("/auth/login").secure(true).cookie(csrf.cookie())
                        .header("X-CSRF-Token", csrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\" " + user.email().toUpperCase() + " \",\"motDePasse\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(role.name()))
                .andExpect(jsonPath("$.motDePasseHash").doesNotExist())
                .andReturn();
        String header = login.getResponse().getHeaders("Set-Cookie").stream()
                .filter(value -> value.startsWith(JwtCookieFilter.COOKIE_NAME + "=")).findFirst().orElseThrow();
        assertThat(header).contains("HttpOnly", "SameSite=Lax", "Secure", "Max-Age=28800");
        Cookie session = login.getResponse().getCookie(JwtCookieFilter.COOKIE_NAME);
        mvc.perform(get("/auth/me").cookie(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(user.id().toHexString()));
        mvc.perform(get("/test/admin").cookie(session))
                .andExpect(role == Role.ADMIN ? status().isOk() : status().isForbidden());

        Csrf refreshed = csrf();
        MvcResult logout = mvc.perform(post("/auth/logout").cookie(session, refreshed.cookie())
                        .header("X-CSRF-Token", refreshed.token()))
                .andExpect(status().isNoContent()).andReturn();
        assertThat(logout.getResponse().getHeaders("Set-Cookie")).anySatisfy(value ->
                assertThat(value).contains(JwtCookieFilter.COOKIE_NAME + "=", "Max-Age=0", "HttpOnly"));
    }

    @Test
    void rejectsMissingInvalidExpiredAndInactiveSessions() throws Exception {
        Utilisateur active = user(Role.ETUDIANT, StatutCompte.ACTIF);
        Utilisateur inactive = user(Role.ETUDIANT, StatutCompte.INACTIF);
        mvc.perform(get("/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        for (String token : List.of("invalid", signedToken(active.id(), Instant.now().minusSeconds(1)),
                signedToken(active.id(), null), tokens.issue(inactive.id()))) {
            mvc.perform(get("/auth/me").cookie(new Cookie(JwtCookieFilter.COOKIE_NAME, token)))
                    .andExpect(status().isUnauthorized());
        }
        Csrf csrf = csrf();
        mvc.perform(post("/auth/login").cookie(csrf.cookie()).header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + inactive.email() + "\",\"motDePasse\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(post("/auth/login").cookie(csrf.cookie()).header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + active.email() + "\",\"motDePasse\":\"wrong\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void requiresCsrfForPublicAndAuthenticatedWrites() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        Csrf csrf = csrf();
        mvc.perform(post("/auth/login").cookie(csrf.cookie()).header("X-CSRF-Token", "wrong")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void registrationCreatesAccountAndProfileAndRejectsRoleInjection() throws Exception {
        String email = new ObjectId() + "@example.test";
        registeredEmails.add(email);
        Csrf csrf = csrf();
        String body = "{\"nom\":\"Doe\",\"prenom\":\"Jane\",\"email\":\"" + email
                + "\",\"motDePasse\":\"" + PASSWORD + "\",\"niveau\":\"M1\"";
        mvc.perform(post("/auth/register").cookie(csrf.cookie()).header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body + ",\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());
        MvcResult result = mvc.perform(post("/auth/register").cookie(csrf.cookie()).header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body + "}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.statut").value("ACTIF"))
                .andExpect(jsonPath("$.motDePasse").doesNotExist()).andReturn();
        String idValue = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        ObjectId id = new ObjectId(idValue);
        userIds.add(id);
        studentIds.add(id);
        assertThat(users.findById(id)).get().satisfies(user -> {
            assertThat(user.role()).isEqualTo(Role.ETUDIANT);
            assertThat(passwords.matches(PASSWORD, user.motDePasseHash())).isTrue();
        });
        assertThat(students.findById(id)).get().extracting(Etudiant::email).isEqualTo(email);
        mvc.perform(post("/auth/register").cookie(csrf.cookie()).header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body + "}"))
                .andExpect(status().isConflict());
    }

    @Test
    void registrationRollsBackAccountIfProfileInsertFails() throws Exception {
        ObjectId id = new ObjectId();
        String email = id + "@example.test";
        registeredEmails.add(email);
        students.insert(new Etudiant(id, "Doe", "Jane", email, Niveau.M1));
        studentIds.add(id);
        Csrf csrf = csrf();
        mvc.perform(post("/auth/register").cookie(csrf.cookie()).header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Doe\",\"prenom\":\"Jane\",\"email\":\"" + email
                                + "\",\"motDePasse\":\"" + PASSWORD + "\",\"niveau\":\"M1\"}"))
                .andExpect(status().isConflict());
        assertThat(users.findByEmail(email)).isEmpty();
    }

    private Utilisateur user(Role role, StatutCompte statut) {
        ObjectId id = new ObjectId();
        Utilisateur user = new Utilisateur(id, id + "@example.test", passwords.encode(PASSWORD),
                role, statut, Instant.now());
        users.insert(user);
        userIds.add(id);
        return user;
    }

    private Csrf csrf() throws Exception {
        MvcResult result = mvc.perform(get("/auth/csrf")).andExpect(status().isOk()).andReturn();
        return new Csrf(result.getResponse().getCookie("XSRF-TOKEN"),
                JsonPath.read(result.getResponse().getContentAsString(), "$.token"));
    }

    private String signedToken(ObjectId id, Instant expiry) {
        var claims = JwtClaimsSet.builder().issuer("projet-studentp").subject(id.toHexString());
        if (expiry != null) {
            claims.expiresAt(expiry);
        }
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(SECRET.getBytes(UTF_8), "HmacSHA256")));
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

    private record Csrf(Cookie cookie, String token) {
    }

    @RestController
    static class RoleController {
        @GetMapping("/test/admin")
        @PreAuthorize("hasRole('ADMIN')")
        String admin() {
            return "ok";
        }
    }
}

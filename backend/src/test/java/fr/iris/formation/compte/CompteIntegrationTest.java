package fr.iris.formation.compte;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.repository.UtilisateurRepository;
import fr.iris.formation.security.JwtCookieFilter;
import fr.iris.formation.security.JwtTokens;
import jakarta.servlet.http.Cookie;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class CompteIntegrationTest {

    private final List<ObjectId> userIds = new ArrayList<>();
    @Autowired private WebApplicationContext context;
    @Autowired private UtilisateurRepository users;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JwtTokens tokens;
    private MockMvc mvc;
    private ObjectId admin;
    private ObjectId teacher;
    private ObjectId student;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = account(Role.ADMIN);
        teacher = account(Role.FORMATEUR);
        student = account(Role.ETUDIANT);
    }

    @AfterEach
    void cleanUp() {
        userIds.forEach(users::deleteById);
    }

    @Test
    void onlyAdministratorsListAccountsWithoutSecrets() throws Exception {
        mvc.perform(get("/utilisateurs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/utilisateurs").cookie(cookie(teacher))).andExpect(status().isForbidden());
        mvc.perform(get("/utilisateurs").cookie(cookie(student))).andExpect(status().isForbidden());
        mvc.perform(get("/utilisateurs").cookie(cookie(admin)).param("role", "ETUDIANT")
                        .param("statut", "ACTIF").param("sort", "dateCreation,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(student.toHexString()))
                .andExpect(jsonPath("$.content[0].role").value("ETUDIANT"))
                .andExpect(content().string(not(containsString("motDePasse"))));
        mvc.perform(get("/utilisateurs").cookie(cookie(admin)).param("sort", "motDePasseHash,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdministratorsChangeAStatus() throws Exception {
        mvc.perform(patch("/utilisateurs/" + student + "/statut").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"statut\":\"INACTIF\"}"))
                .andExpect(status().isUnauthorized());
        changeStatus(student, teacher, "INACTIF").andExpect(status().isForbidden());
        changeStatus(student, student, "INACTIF").andExpect(status().isForbidden());
        changeStatus(new ObjectId(), admin, "INACTIF").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        changeStatus(student, admin, "SUSPENDU").andExpect(status().isBadRequest());
    }

    @Test
    void inactiveAccountLosesItsSessionAndCannotLogIn() throws Exception {
        mvc.perform(get("/auth/me").cookie(cookie(student))).andExpect(status().isOk());
        changeStatus(student, admin, "INACTIF")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("INACTIF"))
                .andExpect(content().string(not(containsString("motDePasse"))));
        mvc.perform(get("/auth/me").cookie(cookie(student))).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + student + "@example.test\",\"motDePasse\":\"test-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void administratorCannotDeactivateTheirOwnAccount() throws Exception {
        changeStatus(admin, admin, "INACTIF").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        mvc.perform(get("/auth/me").cookie(cookie(admin))).andExpect(status().isOk());
        ObjectId otherAdmin = account(Role.ADMIN);
        changeStatus(otherAdmin, admin, "INACTIF").andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("INACTIF"));
    }

    @Test
    void unknownRouteReturnsJsonNotFoundForASessionOnly() throws Exception {
        mvc.perform(get("/unknown-route").cookie(cookie(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/unknown-route"));
        mvc.perform(get("/unknown-route")).andExpect(status().isUnauthorized());
    }

    private ResultActions changeStatus(ObjectId target, ObjectId actor, String statut) throws Exception {
        return mvc.perform(patch("/utilisateurs/" + target + "/statut").cookie(cookie(actor)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"statut\":\"" + statut + "\"}"));
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        userIds.add(id);
        users.insert(new Utilisateur(id, id + "@example.test", passwords.encode("test-password"), role,
                StatutCompte.ACTIF, Instant.now()));
        return id;
    }

    private Cookie cookie(ObjectId id) {
        return new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(id));
    }
}

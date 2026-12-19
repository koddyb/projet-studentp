package fr.iris.formation.inscription;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.security.JwtCookieFilter;
import fr.iris.formation.security.JwtTokens;
import jakarta.servlet.http.Cookie;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Roles are refused before any read: without the role check, these requests would answer 404 instead of 403. */
@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class NoteRoleIntegrationTest {

    private final List<ObjectId> userIds = new ArrayList<>();
    @Autowired private WebApplicationContext context;
    @Autowired private MongoTemplate mongo;
    @Autowired private JwtTokens tokens;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void cleanUp() {
        mongo.remove(Query.query(Criteria.where("_id").in(userIds)), Utilisateur.class);
    }

    @Test
    void studentsCannotFindOutWhetherAnEnrollmentExistsByGradingIt() throws Exception {
        mvc.perform(put("/inscriptions/" + new ObjectId() + "/note").cookie(cookie(account(Role.ETUDIANT)))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"note\":15}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void trainersCannotReadStudentGradesEvenWithTheirOwnIdentifier() throws Exception {
        ObjectId teacher = account(Role.FORMATEUR);
        mvc.perform(get("/etudiants/" + teacher + "/notes").cookie(cookie(teacher)))
                .andExpect(status().isForbidden());
    }

    private Cookie cookie(ObjectId id) {
        return new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(id));
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        userIds.add(id);
        mongo.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, StatutCompte.ACTIF, Instant.now()));
        return id;
    }
}

package fr.iris.formation.rules;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Formateur;
import fr.iris.formation.domain.Niveau;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RG-08 through DELETE /etudiants/{id} and DELETE /formateurs/{id}. Neither target has a dependency (no 409). */
@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class PersonDeletionRoleIntegrationTest {

    private final List<ObjectId> userIds = new ArrayList<>();
    @Autowired private WebApplicationContext context;
    @Autowired private MongoTemplate mongo;
    @Autowired private JwtTokens tokens;
    private MockMvc mvc;
    private ObjectId teacher;
    private ObjectId student;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        teacher = account(Role.FORMATEUR);
        mongo.insert(new Formateur(teacher, "Doe", "Jane", teacher + "@example.test", "Java"));
        student = account(Role.ETUDIANT);
        mongo.insert(new Etudiant(student, "Roe", "John", student + "@example.test", Niveau.M1));
    }

    @AfterEach
    void cleanUp() {
        Query created = Query.query(Criteria.where("_id").in(userIds));
        mongo.remove(created, Etudiant.class);
        mongo.remove(created, Formateur.class);
        mongo.remove(created, Utilisateur.class);
    }

    @Test
    void onlyTheAdministratorCanDeleteAStudent() throws Exception {
        String path = "/etudiants/" + student;
        mvc.perform(delete(path).with(csrf())).andExpect(status().isUnauthorized());
        deleteAs(teacher, path).andExpect(status().isForbidden());
        deleteAs(student, path).andExpect(status().isForbidden());
        assertThat(mongo.findById(student, Etudiant.class)).isNotNull();
        assertThat(mongo.findById(student, Utilisateur.class)).isNotNull();
    }

    @Test
    void onlyTheAdministratorCanDeleteATrainer() throws Exception {
        String path = "/formateurs/" + teacher;
        mvc.perform(delete(path).with(csrf())).andExpect(status().isUnauthorized());
        deleteAs(student, path).andExpect(status().isForbidden());
        assertThat(mongo.findById(teacher, Formateur.class)).isNotNull();
        assertThat(mongo.findById(teacher, Utilisateur.class)).isNotNull();
    }

    private ResultActions deleteAs(ObjectId user, String path) throws Exception {
        return mvc.perform(delete(path)
                .cookie(new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(user))).with(csrf()));
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        userIds.add(id);
        mongo.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, StatutCompte.ACTIF, Instant.now()));
        return id;
    }
}

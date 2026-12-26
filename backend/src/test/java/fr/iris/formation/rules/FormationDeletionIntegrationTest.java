package fr.iris.formation.rules;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Inscription;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.domain.StatutInscription;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RG-08, RG-09, RG-20 and RG-21 through DELETE /formations/{id}; other rules: docs/tests-regles.md. */
@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class FormationDeletionIntegrationTest {

    private final List<ObjectId> userIds = new ArrayList<>();
    private final List<ObjectId> inscriptionIds = new ArrayList<>();
    @Autowired private WebApplicationContext context;
    @Autowired private MongoTemplate mongo;
    @Autowired private JwtTokens tokens;
    private MockMvc mvc;
    private ObjectId admin;
    private ObjectId teacher;
    private ObjectId student;
    private ObjectId formation;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = account(Role.ADMIN);
        teacher = account(Role.FORMATEUR);
        student = account(Role.ETUDIANT);
        formation = new ObjectId();
        Instant start = Instant.now().plusSeconds(86400);
        mongo.insert(new Formation(formation, "Formation", "Description", "Test", Niveau.M1, BigDecimal.TEN,
                10, 5, teacher, start, start.plusSeconds(3600), StatutFormation.OUVERTE));
    }

    @AfterEach
    void cleanUp() {
        mongo.remove(Query.query(Criteria.where("_id").in(inscriptionIds)), Inscription.class);
        mongo.remove(Query.query(Criteria.where("_id").is(formation)), Formation.class);
        mongo.remove(Query.query(Criteria.where("_id").in(userIds)), Utilisateur.class);
    }

    @Test
    void onlyTheAdministratorCanDeleteAFormation() throws Exception {
        mvc.perform(delete("/formations/" + formation).with(csrf())).andExpect(status().isUnauthorized());
        // Even the trainer responsible for the formation is refused
        deleteAs(teacher).andExpect(status().isForbidden());
        deleteAs(student).andExpect(status().isForbidden());
        assertThat(mongo.findById(formation, Formation.class)).isNotNull();
    }

    @Test
    void deletionIsRefusedWhenTheFormationHasInscriptions() throws Exception {
        ObjectId blocking = inscription(student, StatutInscription.CONFIRMEE);
        ObjectId cancelled = inscription(new ObjectId(), StatutInscription.ANNULEE);
        deleteAs(admin).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
        assertThat(mongo.findById(formation, Formation.class)).isNotNull();
        assertThat(mongo.findById(blocking, Inscription.class)).isNotNull();
        assertThat(mongo.findById(cancelled, Inscription.class)).isNotNull();
    }

    @Test
    void deletionSucceedsWithoutInscriptions() throws Exception {
        deleteAs(admin).andExpect(status().isNoContent());
        assertThat(mongo.findById(formation, Formation.class)).isNull();
        deleteAs(admin).andExpect(status().isNotFound());
    }

    @Test
    void deletionPurgesCancelledUngradedInscriptions() throws Exception {
        ObjectId cancelled = inscription(student, StatutInscription.ANNULEE);
        ObjectId unrelated = inscription(student, new ObjectId(), StatutInscription.ANNULEE);
        deleteAs(admin).andExpect(status().isNoContent());
        assertThat(mongo.findById(formation, Formation.class)).isNull();
        assertThat(mongo.findById(cancelled, Inscription.class)).isNull();
        assertThat(mongo.findById(unrelated, Inscription.class)).isNotNull();
    }

    private ResultActions deleteAs(ObjectId user) throws Exception {
        return mvc.perform(delete("/formations/" + formation)
                .cookie(new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(user))).with(csrf()));
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        userIds.add(id);
        mongo.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, StatutCompte.ACTIF, Instant.now()));
        return id;
    }

    private ObjectId inscription(ObjectId etudiantId, StatutInscription statut) {
        return inscription(etudiantId, formation, statut);
    }

    private ObjectId inscription(ObjectId etudiantId, ObjectId formationId, StatutInscription statut) {
        ObjectId id = new ObjectId();
        inscriptionIds.add(id);
        mongo.insert(new Inscription(id, etudiantId, formationId, Instant.now(), statut, null));
        return id;
    }
}

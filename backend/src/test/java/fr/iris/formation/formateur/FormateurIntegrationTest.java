package fr.iris.formation.formateur;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import fr.iris.formation.domain.Formateur;
import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.repository.FormateurRepository;
import fr.iris.formation.repository.FormationRepository;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class FormateurIntegrationTest {

    private final List<ObjectId> userIds = new ArrayList<>();
    private final List<ObjectId> formateurIds = new ArrayList<>();
    private final List<ObjectId> formationIds = new ArrayList<>();
    @Autowired private WebApplicationContext context;
    @Autowired private UtilisateurRepository users;
    @MockitoSpyBean private FormateurRepository formateurs;
    @Autowired private FormationRepository formations;
    @Autowired private FormateurService service;
    @Autowired private MongoTemplate mongo;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JwtTokens tokens;
    private MockMvc mvc;
    private ObjectId admin;
    private ObjectId teacher;
    private ObjectId other;
    private ObjectId student;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = account(Role.ADMIN);
        teacher = account(Role.FORMATEUR);
        other = account(Role.FORMATEUR);
        student = account(Role.ETUDIANT);
        addFormateur(teacher, "Java");
        addFormateur(other, "Python");
    }

    @AfterEach
    void cleanUp() {
        formationIds.forEach(formations::deleteById);
        formateurIds.forEach(formateurs::deleteById);
        userIds.forEach(users::deleteById);
    }

    @Test
    void rolesRestrictCrudAndPersonalResources() throws Exception {
        mvc.perform(get("/formateurs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/formateurs").cookie(cookie(teacher))).andExpect(status().isForbidden());
        mvc.perform(get("/formateurs/" + teacher).cookie(cookie(teacher))).andExpect(status().isOk());
        mvc.perform(get("/formateurs/" + other).cookie(cookie(teacher))).andExpect(status().isForbidden());
        mvc.perform(get("/formateurs/" + teacher + "/formations").cookie(cookie(student)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/formateurs").cookie(cookie(teacher)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(new ObjectId() + "@example.test")))
                .andExpect(status().isForbidden());
        mvc.perform(put("/formateurs/" + teacher).cookie(cookie(teacher)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody(new ObjectId() + "@example.test")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/formateurs/" + teacher).cookie(cookie(teacher)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/formateurs/invalid").cookie(cookie(admin))).andExpect(status().isBadRequest());
        mvc.perform(get("/formateurs/" + new ObjectId()).cookie(cookie(admin))).andExpect(status().isNotFound());
    }

    @Test
    void createUpdateAndDeleteKeepAccountAndProfileConsistent() throws Exception {
        String email = new ObjectId() + "@example.test";
        MvcResult result = mvc.perform(post("/formateurs").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(email.toUpperCase())))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.statut").value("ACTIF"))
                .andExpect(jsonPath("$.motDePasse").doesNotExist())
                .andExpect(jsonPath("$.motDePasseHash").doesNotExist()).andReturn();
        ObjectId id = new ObjectId((String) JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
        userIds.add(id);
        formateurIds.add(id);
        Utilisateur account = users.findById(id).orElseThrow();
        assertThat(account.role()).isEqualTo(Role.FORMATEUR);
        assertThat(passwords.matches("test-password", account.motDePasseHash())).isTrue();
        assertThat(formateurs.findById(id).orElseThrow().email()).isEqualTo(email);
        mvc.perform(post("/formateurs").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(email)))
                .andExpect(status().isConflict());
        String changedEmail = new ObjectId() + "@example.test";
        mvc.perform(put("/formateurs/" + id).cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody(changedEmail.toUpperCase())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(changedEmail));
        assertThat(users.findById(id).orElseThrow().email()).isEqualTo(changedEmail);
        assertThat(formateurs.findById(id).orElseThrow().email()).isEqualTo(changedEmail);
        mvc.perform(put("/formateurs/" + id).cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(users.findById(student).orElseThrow().email())))
                .andExpect(status().isConflict());
        mvc.perform(delete("/formateurs/" + id).cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(users.findById(id)).isEmpty();
        assertThat(formateurs.findById(id)).isEmpty();
    }

    @Test
    void failedProfileWriteRollsBackAccount() throws Exception {
        String original = users.findById(teacher).orElseThrow().email();
        doThrow(new DuplicateKeyException("test")).when(formateurs).save(any(Formateur.class));
        mvc.perform(put("/formateurs/" + teacher).cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody(new ObjectId() + "@example.test")))
                .andExpect(status().isConflict());
        assertThat(users.findById(teacher).orElseThrow().email()).isEqualTo(original);
        assertThat(formateurs.findById(teacher).orElseThrow().email()).isEqualTo(original);
    }

    @Test
    void failedProfileCreationRollsBackAccount() throws Exception {
        String email = new ObjectId() + "@example.test";
        doThrow(new DuplicateKeyException("test")).when(formateurs).insert(any(Formateur.class));
        mvc.perform(post("/formateurs").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(email)))
                .andExpect(status().isConflict());
        assertThat(users.findByEmail(email)).isEmpty();
    }

    @Test
    void readUsesOneSnapshotWhenAccountAndProfileAreDeleted() throws Exception {
        CountDownLatch profileRead = new CountDownLatch(1);
        CountDownLatch deleted = new CountDownLatch(1);
        doAnswer(invocation -> {
            Optional<Formateur> result = Optional.ofNullable(mongo.findById(teacher, Formateur.class));
            profileRead.countDown();
            if (!deleted.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Suppression concurrente non terminée.");
            }
            return result;
        }).when(formateurs).findById(eq(teacher));
        try (var executor = Executors.newSingleThreadExecutor()) {
            var result = executor.submit(() -> service.get(teacher));
            try {
                assertThat(profileRead.await(10, TimeUnit.SECONDS)).isTrue();
                formateurs.deleteById(teacher);
                users.deleteById(teacher);
            } finally {
                deleted.countDown();
            }
            assertThat(result.get(10, TimeUnit.SECONDS).id()).isEqualTo(teacher.toHexString());
        }
    }

    @Test
    void listSearchesSpecialityLiterallyAndValidatesPagination() throws Exception {
        String literal = new ObjectId() + ".*";
        formateurs.save(new Formateur(teacher, "Doe", "Jane", teacher + "@example.test", literal));
        mvc.perform(get("/formateurs").cookie(cookie(admin)).param("q", literal).param("statut", "ACTIF")
                        .param("sort", "specialite,desc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(teacher.toHexString()));
        mvc.perform(get("/formateurs").cookie(cookie(admin)).param("q", literal).param("statut", "INACTIF"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/formateurs").cookie(cookie(admin)).param("size", "101"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/formateurs").cookie(cookie(admin)).param("sort", "statut,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void formationsAreScopedAndFiltered() throws Exception {
        String category = new ObjectId().toHexString();
        addFormation(teacher, category, "One");
        addFormation(other, category, "Two");
        mvc.perform(get("/formateurs/" + teacher + "/formations").cookie(cookie(teacher))
                        .param("categorie", category).param("sort", "titre,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].titre").value("One"));
        mvc.perform(get("/formateurs/" + teacher + "/formations").cookie(cookie(admin))
                        .param("formateurId", other.toHexString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/formateurs/" + other + "/formations").cookie(cookie(teacher)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/formateurs/" + teacher + "/formations").cookie(cookie(admin))
                        .param("formateurId", "invalid"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/formateurs/" + new ObjectId() + "/formations").cookie(cookie(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletionRejectsFormateurWithFormations() throws Exception {
        addFormation(teacher, "Test", "One");
        mvc.perform(delete("/formateurs/" + teacher).cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isConflict());
        assertThat(formateurs.findById(teacher)).isPresent();
        assertThat(users.findById(teacher)).isPresent();
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        userIds.add(id);
        users.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, StatutCompte.ACTIF, Instant.now()));
        return id;
    }

    private void addFormateur(ObjectId id, String specialite) {
        formateurIds.add(id);
        formateurs.insert(new Formateur(id, "Doe", "Jane", id + "@example.test", specialite));
    }

    private void addFormation(ObjectId formateurId, String categorie, String titre) {
        ObjectId id = new ObjectId();
        formationIds.add(id);
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        formations.insert(new Formation(id, titre, "Description", categorie, Niveau.M1, BigDecimal.TEN,
                10, 20, formateurId, start, start.plusSeconds(3600), StatutFormation.OUVERTE));
    }

    private Cookie cookie(ObjectId id) {
        return new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(id));
    }

    private String createBody(String email) {
        return "{\"nom\":\"Doe\",\"prenom\":\"Jane\",\"email\":\"" + email
                + "\",\"motDePasse\":\"test-password\",\"specialite\":\"Java\"}";
    }

    private String updateBody(String email) {
        return "{\"nom\":\"Doe\",\"prenom\":\"Jane\",\"email\":\"" + email + "\",\"specialite\":\"Java\"}";
    }
}

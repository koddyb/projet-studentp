package fr.iris.formation.etudiant;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Inscription;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutInscription;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.repository.EtudiantRepository;
import fr.iris.formation.repository.InscriptionRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
class EtudiantIntegrationTest {

    private final List<ObjectId> userIds = new ArrayList<>();
    private final List<ObjectId> studentIds = new ArrayList<>();
    private final List<ObjectId> inscriptionIds = new ArrayList<>();
    @Autowired private WebApplicationContext context;
    @Autowired private UtilisateurRepository users;
    @MockitoSpyBean private EtudiantRepository students;
    @Autowired private InscriptionRepository inscriptions;
    @Autowired private JwtTokens tokens;
    private MockMvc mvc;
    private ObjectId admin;
    private ObjectId student;
    private ObjectId other;
    private ObjectId teacher;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = account(Role.ADMIN);
        student = account(Role.ETUDIANT);
        other = account(Role.ETUDIANT);
        teacher = account(Role.FORMATEUR);
        addStudent(student, "Doe", Niveau.M1);
        addStudent(other, "Roe", Niveau.L1);
    }

    @AfterEach
    void cleanUp() {
        inscriptionIds.forEach(inscriptions::deleteById);
        studentIds.forEach(students::deleteById);
        userIds.forEach(users::deleteById);
    }

    @Test
    void rolesRestrictListCreateUpdateDeleteAndStudentAccess() throws Exception {
        mvc.perform(get("/etudiants")).andExpect(status().isUnauthorized());
        mvc.perform(get("/etudiants").cookie(cookie(student))).andExpect(status().isForbidden());
        mvc.perform(get("/etudiants/" + student).cookie(cookie(student))).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(student.toHexString()));
        mvc.perform(get("/etudiants/" + other).cookie(cookie(student))).andExpect(status().isForbidden());
        mvc.perform(get("/etudiants/" + student).cookie(cookie(teacher))).andExpect(status().isForbidden());
        mvc.perform(post("/etudiants").cookie(cookie(student)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(new ObjectId() + "@example.test")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/etudiants/" + student).cookie(cookie(student)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(put("/etudiants/" + student).cookie(cookie(student)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody("new@example.test")))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorCreatesAndUpdatesConsistentAccountAndRejectsDuplicate() throws Exception {
        String email = new ObjectId() + "@example.test";
        MvcResult created = mvc.perform(post("/etudiants").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(email.toUpperCase())))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.motDePasse").doesNotExist()).andReturn();
        String createdId = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        ObjectId id = new ObjectId(createdId);
        userIds.add(id);
        studentIds.add(id);
        assertThat(users.findById(id).orElseThrow().role()).isEqualTo(Role.ETUDIANT);
        assertThat(students.findById(id).orElseThrow().email()).isEqualTo(email);

        mvc.perform(post("/etudiants").cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(email)))
                .andExpect(status().isConflict());
        String changedEmail = new ObjectId() + "@example.test";
        mvc.perform(put("/etudiants/" + id).cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody(changedEmail)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(changedEmail));
        assertThat(users.findById(id).orElseThrow().email()).isEqualTo(changedEmail);
        assertThat(students.findById(id).orElseThrow().email()).isEqualTo(changedEmail);
        mvc.perform(put("/etudiants/" + id).cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(users.findById(student).orElseThrow().email())))
                .andExpect(status().isConflict());
    }

    @Test
    void updateRollsBackAccountWhenProfileSaveFails() throws Exception {
        String original = users.findById(student).orElseThrow().email();
        doThrow(new DuplicateKeyException("test")).when(students).save(any(Etudiant.class));
        mvc.perform(put("/etudiants/" + student).cookie(cookie(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(new ObjectId() + "@example.test")))
                .andExpect(status().isConflict());
        assertThat(users.findById(student).orElseThrow().email()).isEqualTo(original);
        assertThat(students.findById(student).orElseThrow().email()).isEqualTo(original);
    }

    @Test
    void searchEscapesRegexFiltersLevelAndIncludesAccountFields() throws Exception {
        String literal = new ObjectId() + ".*";
        Etudiant existing = students.findById(student).orElseThrow();
        students.save(new Etudiant(student, literal, existing.prenom(), existing.email(), Niveau.M1));
        mvc.perform(get("/etudiants").cookie(cookie(admin)).param("q", literal).param("niveau", "M1")
                        .param("statut", "ACTIF"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(student.toHexString()))
                .andExpect(jsonPath("$.content[0].statut").value("ACTIF"))
                .andExpect(jsonPath("$.content[0].dateCreation").isNotEmpty());
        mvc.perform(get("/etudiants").cookie(cookie(admin)).param("q", literal).param("niveau", "L1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void deleteProtectsDependenciesAndRemovesAccountWithProfile() throws Exception {
        ObjectId id = new ObjectId();
        inscriptionIds.add(id);
        inscriptions.insert(new Inscription(id, student, new ObjectId(), Instant.now(), StatutInscription.EN_ATTENTE, null));
        mvc.perform(delete("/etudiants/" + student).cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(delete("/etudiants/" + other).cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(students.findById(other)).isEmpty();
        assertThat(users.findById(other)).isEmpty();
    }

    @Test
    void deletePurgesCancelledUngradedInscriptions() throws Exception {
        ObjectId cancelled = enrollment(student, StatutInscription.ANNULEE, null);
        ObjectId unrelated = enrollment(other, StatutInscription.ANNULEE, null);
        mvc.perform(delete("/etudiants/" + student).cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(inscriptions.findById(cancelled)).isEmpty();
        assertThat(inscriptions.findById(unrelated)).isPresent();
        assertThat(students.findById(student)).isEmpty();
        assertThat(users.findById(student)).isEmpty();
    }

    @Test
    void deleteIsRefusedForPendingInscriptionAndPurgesNothing() throws Exception {
        assertDeletionRefused(StatutInscription.EN_ATTENTE, null);
    }

    @Test
    void deleteIsRefusedForConfirmedInscriptionAndPurgesNothing() throws Exception {
        assertDeletionRefused(StatutInscription.CONFIRMEE, null);
    }

    @Test
    void deleteIsRefusedForGradedInscriptionAndPurgesNothing() throws Exception {
        assertDeletionRefused(StatutInscription.ANNULEE, BigDecimal.TEN);
    }

    private void assertDeletionRefused(StatutInscription statut, BigDecimal note) throws Exception {
        ObjectId blocking = enrollment(student, statut, note);
        ObjectId cancelled = enrollment(student, StatutInscription.ANNULEE, null);
        mvc.perform(delete("/etudiants/" + student).cookie(cookie(admin)).with(csrf()))
                .andExpect(status().isConflict());
        assertThat(inscriptions.findById(blocking)).isPresent();
        assertThat(inscriptions.findById(cancelled)).isPresent();
        assertThat(students.findById(student)).isPresent();
    }

    private ObjectId enrollment(ObjectId etudiantId, StatutInscription statut, BigDecimal note) {
        ObjectId id = new ObjectId();
        inscriptionIds.add(id);
        inscriptions.insert(new Inscription(id, etudiantId, new ObjectId(), Instant.now(), statut, note));
        return id;
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        userIds.add(id);
        users.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, StatutCompte.ACTIF, Instant.now()));
        return id;
    }

    private void addStudent(ObjectId id, String nom, Niveau niveau) {
        studentIds.add(id);
        students.insert(new Etudiant(id, nom, "Jane", id + "@example.test", niveau));
    }

    private Cookie cookie(ObjectId id) {
        return new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(id));
    }

    private String createBody(String email) {
        return "{\"nom\":\"Doe\",\"prenom\":\"Jane\",\"email\":\"" + email
                + "\",\"motDePasse\":\"test-password\",\"niveau\":\"M1\"}";
    }

    private String updateBody(String email) {
        return "{\"nom\":\"Doe\",\"prenom\":\"Jane\",\"email\":\"" + email + "\",\"niveau\":\"M1\"}";
    }
}

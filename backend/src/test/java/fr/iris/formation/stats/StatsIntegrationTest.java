package fr.iris.formation.stats;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Formateur;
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
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.test.context.transaction.BeforeTransaction;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Global statistics need a known database content. Each test empties the collections and inserts its own data inside
 * a transaction that is always rolled back, so no existing document is ever lost.
 */
@Transactional
@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class StatsIntegrationTest {

    private static final List<String> COLLECTIONS =
            List.of("utilisateurs", "etudiants", "formateurs", "formations", "inscriptions");
    private static final StatutInscription CONFIRMEE = StatutInscription.CONFIRMEE;

    @Autowired private WebApplicationContext context;
    @Autowired private MongoTemplate mongo;
    @Autowired private JwtTokens tokens;
    private Map<String, List<Document>> before;
    private MockMvc mvc;
    private ObjectId admin;
    private ObjectId teacher;

    @BeforeTransaction
    void rememberExistingDocuments() {
        before = snapshot();
    }

    @AfterTransaction
    void existingDocumentsAreUntouched() {
        assertThat(snapshot()).isEqualTo(before);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        COLLECTIONS.forEach(collection -> mongo.remove(new Query(), collection));
        admin = account(Role.ADMIN);
        teacher = account(Role.FORMATEUR);
    }

    @ParameterizedTest
    @ValueSource(strings = {"totaux", "inscriptions-par-formation", "formations-par-categorie", "prix-moyen",
            "moyenne-generale", "top-formations", "top-etudiants"})
    void globalStatisticsAreReservedToAdministrators(String route) throws Exception {
        mvc.perform(get("/stats/" + route)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        stats(route, teacher).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        stats(route, account(Role.ETUDIANT)).andExpect(status().isForbidden());
        stats(route, admin).andExpect(status().isOk());
    }

    @Test
    void trainerStatisticsAreReservedToTrainers() throws Exception {
        mvc.perform(get("/stats/mes-formations")).andExpect(status().isUnauthorized());
        stats("mes-formations", admin).andExpect(status().isForbidden());
        stats("mes-formations", account(Role.ETUDIANT)).andExpect(status().isForbidden());
        stats("mes-formations", teacher).andExpect(status().isOk());
    }

    @Test
    void emptyDatabaseReturnsZerosNullsAndEmptyArrays() throws Exception {
        expectJson("totaux", admin, "{\"etudiants\":0,\"formateurs\":0,\"formations\":0,\"inscriptions\":0}");
        expectJson("prix-moyen", admin, "{\"prixMoyen\":null}");
        expectJson("moyenne-generale", admin, "{\"moyenne\":null}");
        for (String route : List.of("inscriptions-par-formation", "formations-par-categorie", "top-formations",
                "top-etudiants")) {
            expectJson(route, admin, "[]");
        }
        expectJson("mes-formations", teacher, "[]");
    }

    @Test
    void onlyConfirmedEnrollmentsAreCounted() throws Exception {
        mongo.insert(new Formateur(teacher, "Martin", "Paul", teacher + "@example.test", "Java"));
        ObjectId java = formation("Java", "Dev", "100", teacher);
        ObjectId sql = formation("SQL", "Data", "50", teacher);
        ObjectId alice = student("Alice");
        ObjectId bruno = student("Bruno");
        inscription(alice, java, CONFIRMEE, "12");
        inscription(bruno, java, CONFIRMEE, null);
        inscription(student("Chloe"), java, StatutInscription.EN_ATTENTE, null);
        // Not reachable through the API, but a grade must never count outside a confirmed enrollment
        inscription(alice, sql, StatutInscription.ANNULEE, "20");
        inscription(bruno, sql, StatutInscription.EN_ATTENTE, "2");

        expectJson("totaux", admin, "{\"etudiants\":3,\"formateurs\":1,\"formations\":2,\"inscriptions\":2}");
        expectJson("inscriptions-par-formation", admin, "[" + count(java, "Java", 2) + "," + count(sql, "SQL", 0)
                + "]");
        expectJson("top-formations", admin, "[" + count(java, "Java", 2) + "]");
        expectJson("moyenne-generale", admin, "{\"moyenne\":12}");
        expectJson("top-etudiants", admin, "[]");
        expectJson("mes-formations", teacher, "[" + own(java, "Java", 2, "12") + "," + own(sql, "SQL", 0, "null")
                + "]");
    }

    @Test
    void averagesAreRoundedHalfUpToTwoDecimals() throws Exception {
        ObjectId java = formation("Java", "Dev", "10.00", teacher);
        formation("SQL", "Dev", "10.25", teacher);
        ObjectId alice = student("Alice");
        ObjectId sql = formation("Web", "Dev", "10.125", teacher);
        inscription(alice, java, CONFIRMEE, "14.25");
        inscription(alice, sql, CONFIRMEE, "14");
        inscription(student("Bruno"), java, CONFIRMEE, "14");
        inscription(student("Chloe"), java, CONFIRMEE, "14.25");

        // 56.5 / 4 = 14.125 and 30.375 / 3 = 10.125: $round would give 14.12 and 10.12
        expectJson("moyenne-generale", admin, "{\"moyenne\":14.13}");
        expectJson("prix-moyen", admin, "{\"prixMoyen\":10.13}");
        stats("top-etudiants", admin).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].moyenne").value(14.13));
        // 42.5 / 3 = 14.1666...
        stats("mes-formations", teacher).andExpect(jsonPath("$[0].moyenne").value(14.17));
    }

    @Test
    void formationsAreCountedByCategoryInFrenchAlphabeticalOrderOnTies() throws Exception {
        formation("A", "Web", "1", teacher);
        formation("B", "Web", "1", teacher);
        formation("C", "Réseau", "1", teacher);
        formation("D", "Électricité", "1", teacher);
        formation("E", "Data", "1", teacher);
        expectJson("formations-par-categorie", admin, """
                [{"categorie":"Web","nombre":2},{"categorie":"Data","nombre":1},
                 {"categorie":"Électricité","nombre":1},{"categorie":"Réseau","nombre":1}]""");
    }

    @Test
    void topFormationsKeepsFiveAndBreaksTiesByTitle() throws Exception {
        ObjectId alice = student("Alice");
        ObjectId bruno = student("Bruno");
        ObjectId popular = formation("Zoologie", "Test", "1", teacher);
        inscription(alice, popular, CONFIRMEE, null);
        inscription(bruno, popular, CONFIRMEE, null);
        // Inserted out of order: five formations tie with one confirmed enrollment for four places
        for (String titre : List.of("Web", "Électricité", "Data", "Anglais", "Finance")) {
            inscription(alice, formation(titre, "Test", "1", teacher), CONFIRMEE, null);
        }
        ObjectId pending = formation("Algorithmique", "Test", "1", teacher);
        inscription(alice, pending, StatutInscription.EN_ATTENTE, null);
        inscription(bruno, pending, StatutInscription.ANNULEE, null);

        stats("top-formations", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].titre", contains("Zoologie", "Anglais", "Data", "Électricité", "Finance")))
                .andExpect(jsonPath("$[*].nombre", contains(2, 1, 1, 1, 1)));
    }

    @Test
    void topStudentsRequiresTwoGradesKeepsFiveAndBreaksTies() throws Exception {
        List<ObjectId> courses = List.of(formation("A", "Test", "1", teacher), formation("B", "Test", "1", teacher),
                formation("C", "Test", "1", teacher));
        grades("Unique", courses, "20");
        grades("Zoe", courses, "15", "15");
        grades("Émile", courses, "15", "15");
        grades("Yann", courses, "15", "15", "15");
        grades("Bob", courses, "18", "17");
        grades("Fabien", courses, "15", "15");
        // 14.9966... is displayed as 15.00: ranked with the other 15s, then ahead thanks to its third grade
        grades("Xavier", courses, "15", "15", "14.99");

        stats("top-etudiants", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nom", contains("Bob", "Xavier", "Yann", "Émile", "Fabien")))
                .andExpect(jsonPath("$[0].moyenne").value(17.5))
                .andExpect(jsonPath("$[1].moyenne").value(15))
                .andExpect(jsonPath("$[*].nombreNotes", contains(2, 3, 3, 2, 2)));
    }

    @Test
    void topStudentsHasTheContractShape() throws Exception {
        ObjectId alice = grades("Alice", List.of(formation("A", "Test", "1", teacher),
                formation("B", "Test", "1", teacher)), "10", "11");
        expectJson("top-etudiants", admin, "[{\"etudiantId\":\"" + alice
                + "\",\"nom\":\"Alice\",\"prenom\":\"Test\",\"moyenne\":10.5,\"nombreNotes\":2}]");
    }

    @Test
    void trainersOnlySeeTheirOwnFormations() throws Exception {
        ObjectId otherTeacher = account(Role.FORMATEUR);
        ObjectId alice = student("Alice");
        ObjectId mine = formation("Java", "Dev", "1", teacher);
        ObjectId theirs = formation("Anglais", "Langues", "1", otherTeacher);
        inscription(alice, mine, CONFIRMEE, "10");
        inscription(alice, theirs, CONFIRMEE, "18");

        expectJson("mes-formations", teacher, "[" + own(mine, "Java", 1, "10") + "]");
        expectJson("mes-formations", otherTeacher, "[" + own(theirs, "Anglais", 1, "18") + "]");
        // A trainer id sent by the client is ignored
        mvc.perform(get("/stats/mes-formations").param("formateurId", otherTeacher.toHexString())
                        .cookie(cookie(teacher)))
                .andExpect(jsonPath("$[*].formationId", contains(mine.toHexString())));
    }

    private Map<String, List<Document>> snapshot() {
        return COLLECTIONS.stream().collect(Collectors.toMap(collection -> collection,
                collection -> mongo.findAll(Document.class, collection)));
    }

    private ResultActions stats(String route, ObjectId user) throws Exception {
        return mvc.perform(get("/stats/" + route).cookie(cookie(user)));
    }

    /** Strict comparison: no extra field, no missing field, same order. */
    private void expectJson(String route, ObjectId user, String json) throws Exception {
        stats(route, user).andExpect(status().isOk())
                .andExpect(content().json(json, JsonCompareMode.STRICT));
    }

    private String count(ObjectId id, String titre, int nombre) {
        return "{\"formationId\":\"%s\",\"titre\":\"%s\",\"nombre\":%d}".formatted(id, titre, nombre);
    }

    private String own(ObjectId id, String titre, int confirmed, String moyenne) {
        return "{\"formationId\":\"%s\",\"titre\":\"%s\",\"inscriptionsConfirmees\":%d,\"moyenne\":%s}"
                .formatted(id, titre, confirmed, moyenne);
    }

    private Cookie cookie(ObjectId id) {
        return new Cookie(JwtCookieFilter.COOKIE_NAME, tokens.issue(id));
    }

    private ObjectId account(Role role) {
        ObjectId id = new ObjectId();
        mongo.insert(new Utilisateur(id, id + "@example.test", "test-hash", role, StatutCompte.ACTIF, Instant.now()));
        return id;
    }

    private ObjectId student(String nom) {
        ObjectId id = new ObjectId();
        mongo.insert(new Etudiant(id, nom, "Test", id + "@example.test", Niveau.M1));
        return id;
    }

    private ObjectId grades(String nom, List<ObjectId> courses, String... notes) {
        ObjectId id = student(nom);
        for (int i = 0; i < notes.length; i++) {
            inscription(id, courses.get(i), CONFIRMEE, notes[i]);
        }
        return id;
    }

    private ObjectId formation(String titre, String categorie, String prix, ObjectId formateurId) {
        ObjectId id = new ObjectId();
        Instant start = Instant.now();
        mongo.insert(new Formation(id, titre, "Description", categorie, Niveau.M1, new BigDecimal(prix), 10, 20,
                formateurId, start, start.plusSeconds(3600), StatutFormation.OUVERTE));
        return id;
    }

    private void inscription(ObjectId etudiantId, ObjectId formationId, StatutInscription statut, String note) {
        mongo.insert(new Inscription(new ObjectId(), etudiantId, formationId, Instant.now(), statut,
                note == null ? null : new BigDecimal(note)));
    }
}

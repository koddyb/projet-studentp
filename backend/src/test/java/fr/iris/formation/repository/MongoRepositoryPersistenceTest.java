package fr.iris.formation.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.StreamSupport;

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
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.MongoPersistentEntityIndexResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.test.context.TestPropertySource;

import static com.mongodb.client.model.Filters.eq;
import static org.assertj.core.api.Assertions.assertThat;

@DataMongoTest
@TestPropertySource(properties = "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}")
class MongoRepositoryPersistenceTest {

    private final ObjectId id = new ObjectId();
    private final ObjectId formateurId = new ObjectId();
    private final ObjectId formationId = new ObjectId();
    private final Instant date = Instant.parse("2026-01-15T10:30:00Z");
    private final List<Runnable> cleanup = new ArrayList<>();

    @Autowired private UtilisateurRepository utilisateurs;
    @Autowired private EtudiantRepository etudiants;
    @Autowired private FormateurRepository formateurs;
    @Autowired private FormationRepository formations;
    @Autowired private InscriptionRepository inscriptions;
    @Autowired private MongoTemplate mongoTemplate;
    @Autowired private MongoMappingContext mappingContext;

    @AfterEach
    void cleanUpTestDocuments() {
        cleanup.forEach(Runnable::run);
    }

    @Test
    void utilisateurIsPersistedWithAccountFields() {
        Utilisateur utilisateur = new Utilisateur(id, id + "@example.test", "test-hash",
                Role.ETUDIANT, StatutCompte.ACTIF, date);

        utilisateurs.insert(utilisateur);
        cleanup.add(() -> utilisateurs.deleteById(id));

        assertThat(utilisateur.toString()).doesNotContain("test-hash");
        assertThat(utilisateurs.findById(id)).contains(utilisateur);
        Document stored = storedDocument("utilisateurs");
        assertThat(stored.get("_id")).isEqualTo(id);
        assertThat(stored.get("dateCreation")).isEqualTo(Date.from(date));
        assertThat(stored.getString("role")).isEqualTo("ETUDIANT");
    }

    @Test
    void etudiantIsPersistedWithSharedAccountId() {
        Etudiant etudiant = new Etudiant(id, "Doe", "Jane", id + "@example.test", Niveau.M1);

        etudiants.insert(etudiant);
        cleanup.add(() -> etudiants.deleteById(id));

        assertThat(etudiants.findById(id)).contains(etudiant);
        assertThat(storedDocument("etudiants").get("_id")).isEqualTo(id);
        assertThat(storedDocument("etudiants").getString("niveau")).isEqualTo("M1");
    }

    @Test
    void formateurIsPersistedWithSharedAccountId() {
        Formateur formateur = new Formateur(id, "Doe", "John", id + "@example.test", "MongoDB");

        formateurs.insert(formateur);
        cleanup.add(() -> formateurs.deleteById(id));

        assertThat(formateurs.findById(id)).contains(formateur);
        assertThat(storedDocument("formateurs").get("_id")).isEqualTo(id);
        assertThat(storedDocument("formateurs").getString("specialite")).isEqualTo("MongoDB");
    }

    @Test
    void formationPersistsReferencesAndDecimalPrice() {
        Formation formation = new Formation(id, "MongoDB", "Description", "Informatique",
                Niveau.M1, new BigDecimal("19.95"), 12, 20, formateurId,
                date, date.plusSeconds(3600), StatutFormation.OUVERTE);

        formations.insert(formation);
        cleanup.add(() -> formations.deleteById(id));

        assertThat(formations.findById(id)).contains(formation);
        Document stored = storedDocument("formations");
        assertThat(stored.get("formateurId")).isEqualTo(formateurId);
        assertThat(stored.get("prix")).isEqualTo(new Decimal128(new BigDecimal("19.95")));
        assertThat(stored.get("dateDebut")).isEqualTo(Date.from(date));
    }

    @Test
    void inscriptionPersistsReferencesAndOptionalDecimalGrade() {
        Inscription inscription = new Inscription(id, new ObjectId(), formationId, date,
                StatutInscription.CONFIRMEE, new BigDecimal("17.50"));

        inscriptions.insert(inscription);
        cleanup.add(() -> inscriptions.deleteById(id));

        assertThat(inscriptions.findById(id)).contains(inscription);
        Document stored = storedDocument("inscriptions");
        assertThat(stored.get("etudiantId")).isEqualTo(inscription.etudiantId());
        assertThat(stored.get("formationId")).isEqualTo(formationId);
        assertThat(stored.get("note")).isEqualTo(new Decimal128(new BigDecimal("17.50")));
    }

    @Test
    void inscriptionCanBePersistedWithoutGrade() {
        Inscription inscription = new Inscription(id, new ObjectId(), formationId, date,
                StatutInscription.EN_ATTENTE, null);

        inscriptions.insert(inscription);
        cleanup.add(() -> inscriptions.deleteById(id));

        assertThat(inscriptions.findById(id)).contains(inscription);
        assertThat(storedDocument("inscriptions")).doesNotContainKey("note");
    }

    @Test
    void mappedIndexesMatchMongoInitialization() {
        assertIndex(Utilisateur.class, new Document("email", 1), "email_1", true);
        assertIndex(Etudiant.class, new Document("email", 1), "email_1", true);
        assertIndex(Formateur.class, new Document("email", 1), "email_1", true);
        assertIndex(Formation.class, new Document("categorie", 1), "categorie_1", false);
        assertIndex(Formation.class, new Document("formateurId", 1), "formateurId_1", false);
        assertIndex(Inscription.class, new Document("formationId", 1), "formationId_1", false);
        assertIndex(Inscription.class, new Document("etudiantId", 1).append("formationId", 1),
                null, true);
    }

    private void assertIndex(Class<?> type, Document keys, String name, boolean unique) {
        MongoPersistentEntityIndexResolver resolver = new MongoPersistentEntityIndexResolver(mappingContext);
        List<? extends IndexDefinition> indexes = StreamSupport.stream(resolver.resolveIndexFor(type).spliterator(), false)
                .toList();
        assertThat(indexes).anySatisfy(index -> {
            assertThat(index.getIndexKeys()).isEqualTo(keys);
            assertThat(index.getIndexOptions().getString("name")).isEqualTo(name);
            assertThat(index.getIndexOptions().getBoolean("unique", false)).isEqualTo(unique);
        });
    }

    private Document storedDocument(String collection) {
        Document document = mongoTemplate.getCollection(collection).find(eq("_id", id)).first();
        assertThat(document).isNotNull();
        return document;
    }
}

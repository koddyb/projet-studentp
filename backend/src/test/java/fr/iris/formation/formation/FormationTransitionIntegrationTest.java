package fr.iris.formation.formation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Inscription;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.domain.StatutInscription;
import fr.iris.formation.repository.FormationRepository;
import fr.iris.formation.repository.InscriptionRepository;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(properties = {
        "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes",
        "spring.mongodb.uri=${TEST_MONGODB_URI:${MONGODB_URI:mongodb://localhost:27017/formation_test?serverSelectionTimeoutMS=3000}}"
})
class FormationTransitionIntegrationTest {

    private final ObjectId formationId = new ObjectId();
    private final ObjectId otherFormationId = new ObjectId();
    private final ObjectId formateurId = new ObjectId();
    private final Instant start = Instant.parse("2027-01-15T09:00:00Z");
    private final Instant end = Instant.parse("2027-01-16T09:00:00Z");
    private final List<ObjectId> inscriptionIds = new ArrayList<>();

    @Autowired private FormationService service;
    @MockitoSpyBean private FormationRepository formations;
    @Autowired private InscriptionRepository inscriptions;

    @BeforeEach
    void createFormation() {
        formations.insert(new Formation(formationId, "MongoDB", "Description", "Informatique",
                Niveau.M1, new BigDecimal("19.95"), 12, 20, formateurId,
                start, end, StatutFormation.OUVERTE));
    }

    @AfterEach
    void cleanUp() {
        inscriptionIds.forEach(inscriptions::deleteById);
        formations.deleteById(formationId);
    }

    @Test
    void cancellationCancelsOnlyUngradedInscriptionsOfTheFormation() {
        ObjectId pending = inscription(formationId, StatutInscription.EN_ATTENTE, null);
        ObjectId confirmed = inscription(formationId, StatutInscription.CONFIRMEE, null);
        ObjectId graded = inscription(formationId, StatutInscription.CONFIRMEE, new BigDecimal("15"));
        ObjectId other = inscription(otherFormationId, StatutInscription.EN_ATTENTE, null);

        service.update(formationId, request(StatutFormation.ANNULEE));

        assertStatus(pending, StatutInscription.ANNULEE);
        assertStatus(confirmed, StatutInscription.ANNULEE);
        assertStatus(graded, StatutInscription.CONFIRMEE);
        assertThat(inscriptions.findById(graded).orElseThrow().note()).isEqualByComparingTo("15");
        assertStatus(other, StatutInscription.EN_ATTENTE);
        assertThat(formations.findById(formationId).orElseThrow().statut()).isEqualTo(StatutFormation.ANNULEE);
    }

    @Test
    void completionCancelsOnlyPendingInscriptions() {
        ObjectId pending = inscription(formationId, StatutInscription.EN_ATTENTE, null);
        ObjectId confirmed = inscription(formationId, StatutInscription.CONFIRMEE, null);
        ObjectId graded = inscription(formationId, StatutInscription.CONFIRMEE, new BigDecimal("15"));

        service.update(formationId, request(StatutFormation.TERMINEE));

        assertStatus(pending, StatutInscription.ANNULEE);
        assertStatus(confirmed, StatutInscription.CONFIRMEE);
        assertStatus(graded, StatutInscription.CONFIRMEE);
        assertThat(formations.findById(formationId).orElseThrow().statut()).isEqualTo(StatutFormation.TERMINEE);
    }

    @Test
    void failureRollsBackFormationAndInscriptionChanges() {
        ObjectId pending = inscription(formationId, StatutInscription.EN_ATTENTE, null);
        doThrow(new IllegalStateException("test rollback")).when(formations).save(any(Formation.class));

        assertThatThrownBy(() -> service.update(formationId, request(StatutFormation.ANNULEE)))
                .isInstanceOf(IllegalStateException.class);

        assertStatus(pending, StatutInscription.EN_ATTENTE);
        assertThat(formations.findById(formationId).orElseThrow().statut()).isEqualTo(StatutFormation.OUVERTE);
    }

    private ObjectId inscription(ObjectId formation, StatutInscription statut, BigDecimal note) {
        ObjectId id = new ObjectId();
        inscriptionIds.add(id);
        inscriptions.insert(new Inscription(id, new ObjectId(), formation, start, statut, note));
        return id;
    }

    private void assertStatus(ObjectId id, StatutInscription expected) {
        assertThat(inscriptions.findById(id).orElseThrow().statut()).isEqualTo(expected);
    }

    private FormationRequest request(StatutFormation statut) {
        return new FormationRequest("MongoDB", "Description", "Informatique", Niveau.M1,
                new BigDecimal("19.95"), 12, 20, formateurId.toHexString(), start, end, statut);
    }
}

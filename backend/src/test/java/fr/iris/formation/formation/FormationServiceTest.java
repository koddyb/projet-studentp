package fr.iris.formation.formation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Formateur;
import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.repository.FormationRepository;
import fr.iris.formation.repository.FormateurRepository;
import fr.iris.formation.repository.UtilisateurRepository;
import fr.iris.formation.security.CurrentUser;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FormationServiceTest {

    private final FormationRepository formations = mock(FormationRepository.class);
    private final FormateurRepository formateurs = mock(FormateurRepository.class);
    private final UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final FormationService service = new FormationService(formations, formateurs, utilisateurs, mongo);
    private final ObjectId formateurId = new ObjectId();
    private final Instant start = Instant.parse("2027-01-15T09:00:00Z");
    private final Instant end = Instant.parse("2027-01-16T09:00:00Z");

    @Test
    void createRequiresAnExistingActiveFormateur() {
        FormationRequest request = request(20);
        Formateur formateur = new Formateur(formateurId, "Doe", "John", "john@example.test", "MongoDB");
        Utilisateur user = new Utilisateur(formateurId, "john@example.test", "hash",
                Role.FORMATEUR, StatutCompte.ACTIF, start);
        when(formateurs.findById(formateurId)).thenReturn(Optional.of(formateur));
        when(utilisateurs.findById(formateurId)).thenReturn(Optional.of(user));
        when(formations.save(any(Formation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FormationResponse response = service.create(request);

        assertThat(response.formateurId()).isEqualTo(formateurId.toHexString());
        assertThat(response.statut()).isEqualTo(StatutFormation.OUVERTE);
        verify(formations).save(any(Formation.class));
    }

    @Test
    void createRejectsAnInactiveFormateur() {
        when(formateurs.findById(formateurId)).thenReturn(Optional.of(
                new Formateur(formateurId, "Doe", "John", "john@example.test", "MongoDB")));
        when(utilisateurs.findById(formateurId)).thenReturn(Optional.of(
                new Utilisateur(formateurId, "john@example.test", "hash",
                        Role.FORMATEUR, StatutCompte.INACTIF, start)));

        assertThatThrownBy(() -> service.create(request(20)))
                .satisfies(error -> {
                    assertThat(error).isInstanceOf(BusinessException.class);
                    assertThat(((BusinessException) error).getStatus()).isEqualTo(HttpStatus.CONFLICT);
                });
    }

    @Test
    void createValidatesDatesPriceDurationAndCapacity() {
        FormationRequest invalidDate = new FormationRequest("MongoDB", "Description", "Informatique",
                Niveau.M1, new BigDecimal("19.95"), 12, 20, formateurId.toHexString(),
                end, start, StatutFormation.OUVERTE);

        assertThatThrownBy(() -> service.create(invalidDate))
                .satisfies(error -> {
                    assertThat(error).isInstanceOf(BusinessException.class);
                    assertThat(((BusinessException) error).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
    }

    @Test
    void updateRejectsCapacityBelowActiveEnrollments() {
        ObjectId formationId = new ObjectId();
        Formation existing = new Formation(formationId, "MongoDB", "Description", "Informatique",
                Niveau.M1, new BigDecimal("19.95"), 12, 20, formateurId,
                start, end, StatutFormation.OUVERTE);
        when(formations.findById(formationId)).thenReturn(Optional.of(existing));
        when(formateurs.findById(formateurId)).thenReturn(Optional.of(
                new Formateur(formateurId, "Doe", "John", "john@example.test", "MongoDB")));
        when(utilisateurs.findById(formateurId)).thenReturn(Optional.of(
                new Utilisateur(formateurId, "john@example.test", "hash",
                        Role.FORMATEUR, StatutCompte.ACTIF, start)));
        when(mongo.count(any(Query.class), eq("inscriptions"))).thenReturn(25L);

        assertThatThrownBy(() -> service.update(formationId, request(20)))
                .satisfies(error -> {
                    assertThat(error).isInstanceOf(BusinessException.class);
                    assertThat(((BusinessException) error).getStatus()).isEqualTo(HttpStatus.CONFLICT);
                });
    }

    @Test
    void updateAllowsKeepingAnInactiveFormateur() {
        ObjectId formationId = new ObjectId();
        Formation existing = new Formation(formationId, "Ancien titre", "Description", "Informatique",
                Niveau.M1, new BigDecimal("19.95"), 12, 20, formateurId,
                start, end, StatutFormation.OUVERTE);
        when(formations.findById(formationId)).thenReturn(Optional.of(existing));
        when(formateurs.findById(formateurId)).thenReturn(Optional.of(
                new Formateur(formateurId, "Doe", "John", "john@example.test", "MongoDB")));
        when(utilisateurs.findById(formateurId)).thenReturn(Optional.of(
                new Utilisateur(formateurId, "john@example.test", "hash",
                        Role.FORMATEUR, StatutCompte.INACTIF, start)));
        when(formations.save(any(Formation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.update(formationId, request(20)).titre()).isEqualTo("MongoDB");
    }

    @Test
    void updateRejectsNewAssignmentToInactiveFormateur() {
        ObjectId formationId = new ObjectId();
        Formation existing = new Formation(formationId, "MongoDB", "Description", "Informatique",
                Niveau.M1, new BigDecimal("19.95"), 12, 20, new ObjectId(),
                start, end, StatutFormation.OUVERTE);
        when(formations.findById(formationId)).thenReturn(Optional.of(existing));
        when(formateurs.findById(formateurId)).thenReturn(Optional.of(
                new Formateur(formateurId, "Doe", "John", "john@example.test", "MongoDB")));
        when(utilisateurs.findById(formateurId)).thenReturn(Optional.of(
                new Utilisateur(formateurId, "john@example.test", "hash",
                        Role.FORMATEUR, StatutCompte.INACTIF, start)));

        assertThatThrownBy(() -> service.update(formationId, request(20)))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void deleteRejectsFormationWithEnrollments() {
        ObjectId formationId = new ObjectId();
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class),
                eq(Formation.class))).thenReturn(new Formation(formationId, "MongoDB", "Description",
                "Informatique", Niveau.M1, BigDecimal.TEN, 12, 20, formateurId,
                start, end, StatutFormation.OUVERTE));
        when(mongo.count(any(Query.class), eq("inscriptions"))).thenReturn(1L);

        assertThatThrownBy(() -> service.delete(formationId))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void listRejectsInvalidPageSizeAndSort() {
        assertThatThrownBy(() -> service.list(null, null, null, null, null, -1, 20, null))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.list(null, null, null, null, null, 0, 101, null))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.list(null, null, null, null, null, 0, 20, "unknown,asc"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void listEscapesLiteralSearchAndReturnsPagination() {
        Formation formation = new Formation(new ObjectId(), "Mongo.*DB", "Description", "Informatique",
                Niveau.M1, new BigDecimal("19.95"), 12, 20, formateurId,
                start, end, StatutFormation.OUVERTE);
        when(mongo.count(any(Query.class), eq(Formation.class))).thenReturn(1L);
        when(mongo.find(any(Query.class), eq(Formation.class))).thenReturn(List.of(formation));

        PageResponse<FormationResponse> response = service.list(
                "Mongo.*DB", "Informatique", Niveau.M1, StatutFormation.OUVERTE,
                formateurId.toHexString(), 0, 20, "titre,asc");

        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content()).hasSize(1);
        assertThat(response.content().getFirst().titre()).isEqualTo("Mongo.*DB");
    }

    @Test
    void studentsReadANonOpenFormationOnlyWhenEnrolled() {
        ObjectId id = new ObjectId();
        when(formations.findById(id)).thenReturn(Optional.of(new Formation(id, "MongoDB", "Description",
                "Informatique", Niveau.M1, BigDecimal.TEN, 12, 20, formateurId,
                start, end, StatutFormation.BROUILLON)));

        CurrentUser student = viewer(Role.ETUDIANT);

        assertThatThrownBy(() -> service.getVisibleTo(student, id))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.getVisibleTo(viewer(Role.ADMIN), id).statut()).isEqualTo(StatutFormation.BROUILLON);
        assertThat(service.getVisibleTo(viewer(Role.FORMATEUR), id).statut()).isEqualTo(StatutFormation.BROUILLON);
        when(mongo.exists(any(Query.class), eq("inscriptions"))).thenReturn(true);
        assertThat(service.getVisibleTo(student, id).statut()).isEqualTo(StatutFormation.BROUILLON);
    }

    @Test
    void studentListIsRestrictedToOpenFormations() {
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);

        service.listVisibleTo(Role.ETUDIANT, null, null, null, null, null, 0, 20, null);
        PageResponse<FormationResponse> drafts = service.listVisibleTo(
                Role.ETUDIANT, null, null, null, StatutFormation.BROUILLON, null, 0, 20, null);

        verify(mongo, times(2)).find(query.capture(), eq(Formation.class));
        assertThat(query.getAllValues()).allSatisfy(item ->
                assertThat(item.getQueryObject().get("statut")).isEqualTo(StatutFormation.OUVERTE));
        assertThat(drafts.content()).isEmpty();
        assertThat(drafts.totalElements()).isZero();
    }

    private CurrentUser viewer(Role role) {
        return new CurrentUser(new ObjectId(), "viewer@example.test", role);
    }

    private FormationRequest request(int capacity) {
        return new FormationRequest("MongoDB", "Description", "Informatique",
                Niveau.M1, new BigDecimal("19.95"), 12, capacity,
                formateurId.toHexString(), start, end, StatutFormation.OUVERTE);
    }
}

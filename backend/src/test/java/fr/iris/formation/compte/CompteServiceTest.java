package fr.iris.formation.compte;

import java.time.Instant;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CompteServiceTest {

    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final CompteService service = new CompteService(mongo);
    private final ObjectId admin = new ObjectId();

    @Test
    void ownAccountCannotBeDeactivated() {
        assertThatThrownBy(() -> service.changeStatus(admin, StatutCompte.INACTIF, admin))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verifyNoInteractions(mongo);
    }

    @Test
    void anotherAccountCanBeDeactivated() {
        ObjectId other = new ObjectId();
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class),
                eq(Utilisateur.class))).thenReturn(new Utilisateur(other, "other@example.test", "test-hash",
                Role.ADMIN, StatutCompte.INACTIF, Instant.now()));

        assertThat(service.changeStatus(other, StatutCompte.INACTIF, admin).statut())
                .isEqualTo(StatutCompte.INACTIF);
    }
}

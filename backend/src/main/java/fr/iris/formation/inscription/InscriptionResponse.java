package fr.iris.formation.inscription;

import java.math.BigDecimal;
import java.time.Instant;

import fr.iris.formation.domain.Inscription;
import fr.iris.formation.domain.StatutInscription;

public record InscriptionResponse(String id, String etudiantId, String formationId,
        Instant dateInscription, StatutInscription statut, BigDecimal note) {

    static InscriptionResponse from(Inscription inscription) {
        return new InscriptionResponse(inscription.id().toHexString(), inscription.etudiantId().toHexString(),
                inscription.formationId().toHexString(), inscription.dateInscription(),
                inscription.statut(), inscription.note());
    }
}

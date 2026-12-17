package fr.iris.formation.formation;

import java.math.BigDecimal;
import java.time.Instant;

import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.StatutFormation;

public record FormationResponse(
        String id,
        String titre,
        String description,
        String categorie,
        Niveau niveau,
        BigDecimal prix,
        int dureeHeures,
        int capaciteMax,
        String formateurId,
        Instant dateDebut,
        Instant dateFin,
        StatutFormation statut) {

    public static FormationResponse from(Formation formation) {
        return new FormationResponse(
                formation.id().toHexString(), formation.titre(), formation.description(),
                formation.categorie(), formation.niveau(), formation.prix(), formation.dureeHeures(),
                formation.capaciteMax(), formation.formateurId().toHexString(),
                formation.dateDebut(), formation.dateFin(), formation.statut());
    }
}

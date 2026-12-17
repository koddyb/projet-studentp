package fr.iris.formation.formation;

import java.math.BigDecimal;
import java.time.Instant;

import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.StatutFormation;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record FormationRequest(
        @NotBlank String titre,
        @NotBlank String description,
        @NotBlank String categorie,
        @NotNull Niveau niveau,
        @NotNull @DecimalMin("0") BigDecimal prix,
        @Min(1) int dureeHeures,
        @Min(1) int capaciteMax,
        @NotBlank String formateurId,
        @NotNull Instant dateDebut,
        @NotNull Instant dateFin,
        @NotNull StatutFormation statut) {
}

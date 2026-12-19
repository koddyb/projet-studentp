package fr.iris.formation.stats;

import java.math.BigDecimal;

public record StatistiquesFormation(String formationId, String titre, long inscriptionsConfirmees,
        BigDecimal moyenne) {
}

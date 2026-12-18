package fr.iris.formation.stats;

import java.math.BigDecimal;

public record TopEtudiant(String etudiantId, String nom, String prenom, BigDecimal moyenne, long nombreNotes) {
}

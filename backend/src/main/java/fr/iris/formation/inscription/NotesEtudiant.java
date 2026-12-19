package fr.iris.formation.inscription;

import java.math.BigDecimal;
import java.util.List;

public record NotesEtudiant(String etudiantId, List<InscriptionResponse> notes, BigDecimal moyenne) {
}

package fr.iris.formation.formateur;

import fr.iris.formation.domain.Formateur;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;

public record FormateurResponse(String id, String nom, String prenom, String email,
        String specialite, StatutCompte statut) {

    static FormateurResponse from(Formateur formateur, Utilisateur compte) {
        return new FormateurResponse(formateur.id().toHexString(), formateur.nom(), formateur.prenom(),
                formateur.email(), formateur.specialite(), compte.statut());
    }
}

package fr.iris.formation.etudiant;

import java.time.Instant;

import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;

public record EtudiantResponse(String id, String nom, String prenom, String email,
        Niveau niveau, StatutCompte statut, Instant dateCreation) {

    static EtudiantResponse from(Etudiant etudiant, Utilisateur compte) {
        return new EtudiantResponse(etudiant.id().toHexString(), etudiant.nom(), etudiant.prenom(),
                etudiant.email(), etudiant.niveau(), compte.statut(), compte.dateCreation());
    }
}

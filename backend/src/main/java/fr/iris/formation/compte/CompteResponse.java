package fr.iris.formation.compte;

import java.time.Instant;

import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;

public record CompteResponse(String id, String email, Role role, StatutCompte statut, Instant dateCreation) {

    static CompteResponse from(Utilisateur account) {
        return new CompteResponse(account.id().toHexString(), account.email(), account.role(), account.statut(),
                account.dateCreation());
    }
}

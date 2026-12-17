package fr.iris.formation.domain;

import java.time.Instant;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("utilisateurs")
public record Utilisateur(
        @Id ObjectId id,
        @Indexed(name = "email_1", unique = true) String email,
        String motDePasseHash,
        Role role,
        StatutCompte statut,
        Instant dateCreation) {

    @Override
    public String toString() {
        return "Utilisateur[id=" + id + ", role=" + role + ", statut=" + statut + "]";
    }
}

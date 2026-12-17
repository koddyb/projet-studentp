package fr.iris.formation.domain;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("formateurs")
public record Formateur(
        @Id ObjectId id,
        String nom,
        String prenom,
        @Indexed(name = "email_1", unique = true) String email,
        String specialite) {
}

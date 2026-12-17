package fr.iris.formation.domain;

import java.math.BigDecimal;
import java.time.Instant;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Document("formations")
public record Formation(
        @Id ObjectId id,
        String titre,
        String description,
        @Indexed(name = "categorie_1") String categorie,
        Niveau niveau,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal prix,
        int dureeHeures,
        int capaciteMax,
        @Indexed(name = "formateurId_1") ObjectId formateurId,
        Instant dateDebut,
        Instant dateFin,
        StatutFormation statut) {
}

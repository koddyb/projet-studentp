package fr.iris.formation.domain;

import java.math.BigDecimal;
import java.time.Instant;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Document("inscriptions")
@CompoundIndex(def = "{'etudiantId': 1, 'formationId': 1}", unique = true, useGeneratedName = true)
public record Inscription(
        @Id ObjectId id,
        ObjectId etudiantId,
        @Indexed(name = "formationId_1") ObjectId formationId,
        Instant dateInscription,
        StatutInscription statut,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal note) {
}

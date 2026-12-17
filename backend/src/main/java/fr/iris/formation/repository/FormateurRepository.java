package fr.iris.formation.repository;

import fr.iris.formation.domain.Formateur;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface FormateurRepository extends MongoRepository<Formateur, ObjectId> {
}

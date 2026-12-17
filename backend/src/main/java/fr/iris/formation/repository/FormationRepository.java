package fr.iris.formation.repository;

import fr.iris.formation.domain.Formation;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface FormationRepository extends MongoRepository<Formation, ObjectId> {
}

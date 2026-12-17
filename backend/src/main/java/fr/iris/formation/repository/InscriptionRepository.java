package fr.iris.formation.repository;

import fr.iris.formation.domain.Inscription;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface InscriptionRepository extends MongoRepository<Inscription, ObjectId> {
}

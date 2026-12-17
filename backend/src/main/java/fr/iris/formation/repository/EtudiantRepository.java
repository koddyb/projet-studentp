package fr.iris.formation.repository;

import fr.iris.formation.domain.Etudiant;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface EtudiantRepository extends MongoRepository<Etudiant, ObjectId> {
}

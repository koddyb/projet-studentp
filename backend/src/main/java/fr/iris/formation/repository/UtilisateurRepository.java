package fr.iris.formation.repository;

import fr.iris.formation.domain.Utilisateur;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UtilisateurRepository extends MongoRepository<Utilisateur, ObjectId> {
}

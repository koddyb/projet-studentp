package fr.iris.formation.repository;

import java.util.Optional;

import fr.iris.formation.domain.Utilisateur;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UtilisateurRepository extends MongoRepository<Utilisateur, ObjectId> {
    Optional<Utilisateur> findByEmail(String email);
}

package fr.iris.formation.security;

import fr.iris.formation.domain.Role;
import org.bson.types.ObjectId;

public record CurrentUser(ObjectId id, String email, Role role) {
}

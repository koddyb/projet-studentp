package fr.iris.formation.compte;

import java.util.List;
import java.util.Set;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.formation.PageResponse;
import org.bson.types.ObjectId;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class CompteService {

    private static final Set<String> SORT_FIELDS = Set.of("email", "dateCreation");

    private final MongoTemplate mongo;

    public CompteService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public PageResponse<CompteResponse> list(Role role, StatutCompte statut, int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw validation("Pagination invalide.");
        }
        String field = "email";
        Sort.Direction direction = Sort.Direction.ASC;
        if (sort != null) {
            String[] parts = sort.split(",", -1);
            if (parts.length != 2 || !SORT_FIELDS.contains(parts[0])
                    || !(parts[1].equals("asc") || parts[1].equals("desc"))) {
                throw validation("Tri invalide.");
            }
            field = parts[0];
            direction = Sort.Direction.fromString(parts[1]);
        }
        Query query = new Query();
        if (role != null) {
            query.addCriteria(Criteria.where("role").is(role));
        }
        if (statut != null) {
            query.addCriteria(Criteria.where("statut").is(statut));
        }
        long total = mongo.count(Query.of(query), Utilisateur.class);
        PageRequest pageable = PageRequest.of(page, size, Sort.by(direction, field).and(Sort.by("id")));
        List<CompteResponse> content = mongo.find(query.with(pageable), Utilisateur.class).stream()
                .map(CompteResponse::from).toList();
        return PageResponse.from(new PageImpl<>(content, pageable, total));
    }

    /** Only the status changes: sessions and logins of an inactive account are refused by the security layer. */
    public CompteResponse changeStatus(ObjectId id, StatutCompte statut, ObjectId actorId) {
        if (statut == StatutCompte.INACTIF && id.equals(actorId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT",
                    "Vous ne pouvez pas désactiver votre propre compte. Un autre administrateur peut le faire.");
        }
        Utilisateur account = mongo.findAndModify(Query.query(Criteria.where("_id").is(id)),
                Update.update("statut", statut), FindAndModifyOptions.options().returnNew(true), Utilisateur.class);
        if (account == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Compte inexistant.");
        }
        return CompteResponse.from(account);
    }

    private BusinessException validation(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }
}

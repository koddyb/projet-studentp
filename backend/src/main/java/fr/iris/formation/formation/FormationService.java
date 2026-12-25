package fr.iris.formation.formation;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Inscription;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.domain.StatutInscription;
import fr.iris.formation.repository.FormationRepository;
import fr.iris.formation.repository.FormateurRepository;
import fr.iris.formation.repository.UtilisateurRepository;
import fr.iris.formation.security.CurrentUser;
import org.bson.types.ObjectId;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FormationService {

    private static final Map<String, String> SORT_FIELDS = Map.of(
            "titre", "titre",
            "categorie", "categorie",
            "niveau", "niveau",
            "prix", "prix",
            "dateDebut", "dateDebut");

    private final FormationRepository formations;
    private final FormateurRepository formateurs;
    private final UtilisateurRepository utilisateurs;
    private final MongoTemplate mongo;

    public FormationService(FormationRepository formations, FormateurRepository formateurs,
            UtilisateurRepository utilisateurs, MongoTemplate mongo) {
        this.formations = formations;
        this.formateurs = formateurs;
        this.utilisateurs = utilisateurs;
        this.mongo = mongo;
    }

    public PageResponse<FormationResponse> list(String q, String categorie, Niveau niveau,
            StatutFormation statut, String formateurId, int page, int size, String sort) {
        return listForFormateur(null, q, categorie, niveau, statut, formateurId, page, size, sort);
    }

    /** Students only list open formations; administrators and trainers see all of them. */
    public PageResponse<FormationResponse> listVisibleTo(Role viewer, String q, String categorie, Niveau niveau,
            StatutFormation statut, String formateurId, int page, int size, String sort) {
        if (seesAllStatuses(viewer)) {
            return list(q, categorie, niveau, statut, formateurId, page, size, sort);
        }
        PageResponse<FormationResponse> open = list(q, categorie, niveau, StatutFormation.OUVERTE, formateurId,
                page, size, sort);
        if (statut == null || statut == StatutFormation.OUVERTE) {
            return open;
        }
        return PageResponse.from(new PageImpl<>(List.of(), PageRequest.of(page, size), 0));
    }

    /** A student also reads the detail of a formation they are enrolled in, whatever its status. */
    public FormationResponse getVisibleTo(CurrentUser viewer, ObjectId id) {
        FormationResponse formation = get(id);
        if (!seesAllStatuses(viewer.role()) && formation.statut() != StatutFormation.OUVERTE
                && !isEnrolled(viewer.id(), id)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Formation inexistante.");
        }
        return formation;
    }

    private boolean isEnrolled(ObjectId etudiantId, ObjectId formationId) {
        return mongo.exists(Query.query(Criteria.where("etudiantId").is(etudiantId)
                .and("formationId").is(formationId)
                .orOperator(Criteria.where("statut").in(StatutInscription.EN_ATTENTE, StatutInscription.CONFIRMEE),
                        Criteria.where("note").ne(null))), "inscriptions");
    }

    private boolean seesAllStatuses(Role viewer) {
        return viewer == Role.ADMIN || viewer == Role.FORMATEUR;
    }

    public PageResponse<FormationResponse> listForFormateur(ObjectId scope, String q, String categorie, Niveau niveau,
            StatutFormation statut, String formateurId, int page, int size, String sort) {
        if (page < 0) {
            throw validation("La page doit être supérieure ou égale à zéro.");
        }
        if (size < 1 || size > 100) {
            throw validation("La taille doit être comprise entre 1 et 100.");
        }
        Sort.Direction direction = Sort.Direction.ASC;
        String field = "titre";
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",", -1);
            if (parts.length != 2) {
                throw validation("Le tri doit avoir le format champ,direction.");
            }
            field = SORT_FIELDS.get(parts[0]);
            if (field == null) {
                throw validation("Champ de tri invalide.");
            }
            try {
                direction = Sort.Direction.fromString(parts[1]);
            } catch (IllegalArgumentException exception) {
                throw validation("Direction de tri invalide.");
            }
        }

        Query query = new Query();
        if (q != null && !q.isBlank()) {
            String escaped = Pattern.quote(q.strip());
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("titre").regex(escaped, "i"),
                    Criteria.where("description").regex(escaped, "i")));
        }
        if (categorie != null && !categorie.isBlank()) {
            query.addCriteria(Criteria.where("categorie").is(categorie));
        }
        if (niveau != null) {
            query.addCriteria(Criteria.where("niveau").is(niveau));
        }
        if (statut != null) {
            query.addCriteria(Criteria.where("statut").is(statut));
        }
        ObjectId filter = formateurId != null && !formateurId.isBlank() ? parseId(formateurId) : null;
        if (scope != null && filter != null) {
            query.addCriteria(new Criteria().andOperator(Criteria.where("formateurId").is(scope),
                    Criteria.where("formateurId").is(filter)));
        } else if (scope != null || filter != null) {
            query.addCriteria(Criteria.where("formateurId").is(scope != null ? scope : filter));
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, field).and(Sort.by("id")));
        Query countQuery = Query.of(query);
        long total = mongo.count(countQuery, Formation.class);
        query.with(pageable);
        List<FormationResponse> content = mongo.find(query, Formation.class).stream()
                .map(FormationResponse::from).toList();
        return PageResponse.from(new PageImpl<>(content, pageable, total));
    }

    public FormationResponse get(ObjectId id) {
        return FormationResponse.from(formations.findById(id).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Formation inexistante.")));
    }

    public FormationResponse create(FormationRequest request) {
        ObjectId formateurId = validateRequest(request);
        validateFormateur(formateurId);
        Formation formation = formationFromRequest(new ObjectId(), formateurId, request);
        return FormationResponse.from(formations.save(formation));
    }

    @Transactional
    public FormationResponse update(ObjectId id, FormationRequest request) {
        Formation existing = formations.findById(id).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Formation inexistante."));
        ObjectId formateurId = validateRequest(request);
        if (!formateurId.equals(existing.formateurId())) {
            validateFormateur(formateurId);
        }

        long enrolled = mongo.count(new Query(Criteria.where("formationId").is(id)
                        .andOperator(Criteria.where("statut").nin(StatutInscription.ANNULEE))),
                "inscriptions");
        if (request.capaciteMax() < enrolled) {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT",
                    "La capacité ne peut pas être inférieure aux inscriptions en attente ou confirmées.");
        }

        Formation updated = formationFromRequest(id, formateurId, request);
        if (existing.statut() != request.statut()) {
            if (request.statut() == StatutFormation.ANNULEE) {
                Query inscriptions = Query.query(Criteria.where("formationId").is(id).and("note").is(null));
                mongo.updateMulti(inscriptions, Update.update("statut", StatutInscription.ANNULEE),
                        Inscription.class);
            } else if (request.statut() == StatutFormation.TERMINEE) {
                Query inscriptions = Query.query(Criteria.where("formationId").is(id)
                        .and("statut").is(StatutInscription.EN_ATTENTE).and("note").is(null));
                mongo.updateMulti(inscriptions, Update.update("statut", StatutInscription.ANNULEE),
                        Inscription.class);
            }
        }
        return FormationResponse.from(formations.save(updated));
    }

    @Transactional
    public void delete(ObjectId id) {
        Formation existing = mongo.findAndModify(Query.query(Criteria.where("_id").is(id)),
                new Update().inc("_inscriptionRevision", 1),
                FindAndModifyOptions.options().returnNew(true), Formation.class);
        if (existing == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Formation inexistante.");
        }
        // RG-20: pending, confirmed or graded inscriptions block the deletion.
        long dependencies = mongo.count(new Query(Criteria.where("formationId").is(id).orOperator(
                Criteria.where("statut").ne(StatutInscription.ANNULEE),
                Criteria.where("note").ne(null))), "inscriptions");
        if (dependencies > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT",
                    "La formation possède des inscriptions.");
        }
        // RG-21: the remaining cancelled and ungraded inscriptions are purged.
        mongo.remove(new Query(Criteria.where("formationId").is(id)
                .and("statut").is(StatutInscription.ANNULEE).and("note").is(null)), "inscriptions");
        formations.deleteById(id);
    }

    private ObjectId validateRequest(FormationRequest request) {
        if (request.prix() == null || request.prix().signum() < 0) {
            throw validation("Le prix doit être supérieur ou égal à zéro.");
        }
        if (request.dureeHeures() <= 0) {
            throw validation("La durée doit être strictement positive.");
        }
        if (request.capaciteMax() <= 0) {
            throw validation("La capacité doit être strictement positive.");
        }
        if (request.dateDebut() == null || request.dateFin() == null
                || !request.dateFin().isAfter(request.dateDebut())) {
            throw validation("La date de fin doit être postérieure à la date de début.");
        }
        if (!ObjectId.isValid(request.formateurId())) {
            throw validation("Identifiant de formateur invalide.");
        }
        return new ObjectId(request.formateurId());
    }

    private void validateFormateur(ObjectId formateurId) {
        if (formateurs.findById(formateurId).isEmpty()) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Formateur inexistant.");
        }
        boolean active = utilisateurs.findById(formateurId)
                .filter(user -> user.statut() == StatutCompte.ACTIF)
                .isPresent();
        if (!active) {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT", "Le formateur est inactif.");
        }
    }

    private Formation formationFromRequest(ObjectId id, ObjectId formateurId, FormationRequest request) {
        return new Formation(id, request.titre().strip(), request.description().strip(),
                request.categorie().strip(), request.niveau(), request.prix(), request.dureeHeures(),
                request.capaciteMax(), formateurId, request.dateDebut(), request.dateFin(), request.statut());
    }

    private ObjectId parseId(String id) {
        if (!ObjectId.isValid(id)) {
            throw validation("Identifiant invalide.");
        }
        return new ObjectId(id);
    }

    private BusinessException validation(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }
}

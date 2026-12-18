package fr.iris.formation.inscription;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import com.mongodb.MongoException;
import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Inscription;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.domain.StatutInscription;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.formation.PageResponse;
import fr.iris.formation.repository.FormationRepository;
import fr.iris.formation.repository.InscriptionRepository;
import fr.iris.formation.security.CurrentUser;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class InscriptionService {

    private static final Map<String, String> SORT_FIELDS = Map.of(
            "dateInscription", "dateInscription", "statut", "statut");

    private final InscriptionRepository inscriptions;
    private final FormationRepository formations;
    private final MongoTemplate mongo;
    private final TransactionTemplate transactions;

    public InscriptionService(InscriptionRepository inscriptions, FormationRepository formations,
            MongoTemplate mongo, PlatformTransactionManager transactionManager) {
        this.inscriptions = inscriptions;
        this.formations = formations;
        this.mongo = mongo;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public Creation create(ObjectId etudiantId, ObjectId formationId) {
        return write(() -> {
            Formation formation = lockFormation(formationId);
            requireOpen(formation);
            lockActiveStudent(etudiantId);
            Inscription existing = mongo.findOne(Query.query(Criteria.where("etudiantId").is(etudiantId)
                    .and("formationId").is(formationId)), Inscription.class);
            if (existing != null && (existing.statut() != StatutInscription.ANNULEE || existing.note() != null)) {
                throw conflict("Une inscription existe déjà pour cette formation.");
            }
            long occupied = mongo.count(Query.query(Criteria.where("formationId").is(formationId)
                    .and("statut").in(StatutInscription.EN_ATTENTE, StatutInscription.CONFIRMEE)),
                    Inscription.class);
            if (occupied >= formation.capaciteMax()) {
                throw conflict("La formation est complète.");
            }
            Inscription inscription = new Inscription(existing == null ? new ObjectId() : existing.id(),
                    etudiantId, formationId, Instant.now(), StatutInscription.EN_ATTENTE, null);
            if (existing == null) {
                inscriptions.insert(inscription);
            } else {
                inscriptions.save(inscription);
            }
            return new Creation(InscriptionResponse.from(inscription), existing == null);
        });
    }

    public PageResponse<InscriptionResponse> list(CurrentUser user, ObjectId etudiantId, ObjectId formationId,
            StatutInscription statut, int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw validation("Pagination invalide.");
        }
        String field = "dateInscription";
        Sort.Direction direction = Sort.Direction.DESC;
        if (sort != null) {
            String[] parts = sort.split(",", -1);
            if (parts.length != 2 || !SORT_FIELDS.containsKey(parts[0])
                    || !(parts[1].equals("asc") || parts[1].equals("desc"))) {
                throw validation("Tri invalide.");
            }
            field = SORT_FIELDS.get(parts[0]);
            direction = Sort.Direction.fromString(parts[1]);
        }
        List<AggregationOperation> stages = new ArrayList<>();
        if (user.role() == Role.ETUDIANT) {
            if (etudiantId != null && !etudiantId.equals(user.id())) {
                throw new AccessDeniedException("Accès interdit");
            }
            stages.add(Aggregation.match(Criteria.where("etudiantId").is(user.id())));
        } else if (user.role() == Role.FORMATEUR) {
            if (formationId != null && formations.findById(formationId)
                    .filter(formation -> formation.formateurId().equals(user.id())).isEmpty()) {
                throw new AccessDeniedException("Accès interdit");
            }
            stages.add(Aggregation.lookup("formations", "formationId", "_id", "formation"));
            stages.add(Aggregation.unwind("formation"));
            stages.add(Aggregation.match(Criteria.where("formation.formateurId").is(user.id())));
        } else if (user.role() != Role.ADMIN) {
            throw new AccessDeniedException("Accès interdit");
        }
        if (etudiantId != null) {
            stages.add(Aggregation.match(Criteria.where("etudiantId").is(etudiantId)));
        }
        if (formationId != null) {
            stages.add(Aggregation.match(Criteria.where("formationId").is(formationId)));
        }
        if (statut != null) {
            stages.add(Aggregation.match(Criteria.where("statut").is(statut.name())));
        }
        List<AggregationOperation> countStages = new ArrayList<>(stages);
        countStages.add(Aggregation.count().as("total"));
        Document count = mongo.aggregate(Aggregation.newAggregation(countStages), "inscriptions", Document.class)
                .getUniqueMappedResult();
        long total = count == null ? 0 : ((Number) count.get("total")).longValue();
        PageRequest pageable = PageRequest.of(page, size);
        stages.add(Aggregation.sort(Sort.by(direction, field).and(Sort.by(Sort.Direction.ASC, "_id"))));
        stages.add(Aggregation.skip(pageable.getOffset()));
        stages.add(Aggregation.limit(size));
        List<InscriptionResponse> content = mongo.aggregate(Aggregation.newAggregation(stages),
                        "inscriptions", Document.class).getMappedResults().stream()
                .map(document -> InscriptionResponse.from(mongo.getConverter().read(Inscription.class, document)))
                .toList();
        return PageResponse.from(new PageImpl<>(content, pageable, total));
    }

    public InscriptionResponse get(ObjectId id, CurrentUser user) {
        Inscription inscription = findInscription(id);
        authorizeRead(inscription, user);
        return InscriptionResponse.from(inscription);
    }

    public InscriptionResponse validate(ObjectId id) {
        return write(() -> {
            Inscription inscription = findInscription(id);
            Formation formation = lockFormation(inscription.formationId());
            requirePending(inscription);
            requireOpen(formation);
            lockActiveStudent(inscription.etudiantId());
            return changeStatus(inscription, StatutInscription.CONFIRMEE);
        });
    }

    public InscriptionResponse refuse(ObjectId id) {
        return write(() -> {
            Inscription inscription = findInscription(id);
            lockFormation(inscription.formationId());
            requirePending(inscription);
            requireUngraded(inscription);
            return changeStatus(inscription, StatutInscription.ANNULEE);
        });
    }

    public InscriptionResponse cancel(ObjectId id, CurrentUser user) {
        return write(() -> {
            Inscription inscription = findInscription(id);
            if (user.role() != Role.ADMIN
                    && (user.role() != Role.ETUDIANT || !user.id().equals(inscription.etudiantId()))) {
                throw new AccessDeniedException("Accès interdit");
            }
            Formation formation = lockFormation(inscription.formationId());
            if (inscription.statut() == StatutInscription.ANNULEE) {
                throw conflict("L'inscription est déjà annulée.");
            }
            requireUngraded(inscription);
            if (user.role() == Role.ETUDIANT && !Instant.now().isBefore(formation.dateDebut())) {
                throw conflict("La formation a déjà commencé.");
            }
            return changeStatus(inscription, StatutInscription.ANNULEE);
        });
    }

    private Formation lockFormation(ObjectId id) {
        Formation formation = mongo.findAndModify(Query.query(Criteria.where("_id").is(id)),
                new Update().inc("_inscriptionRevision", 1),
                FindAndModifyOptions.options().returnNew(true), Formation.class);
        if (formation == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Formation inexistante.");
        }
        return formation;
    }

    private void lockActiveStudent(ObjectId id) {
        Etudiant student = mongo.findAndModify(Query.query(Criteria.where("_id").is(id)),
                new Update().inc("_inscriptionRevision", 1),
                FindAndModifyOptions.options().returnNew(true), Etudiant.class);
        if (student == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Étudiant inexistant.");
        }
        Utilisateur account = mongo.findAndModify(Query.query(Criteria.where("_id").is(id)),
                new Update().inc("_inscriptionRevision", 1),
                FindAndModifyOptions.options().returnNew(true), Utilisateur.class);
        if (account == null || account.role() != Role.ETUDIANT) {
            throw new IllegalStateException("Compte associé à l'étudiant incohérent.");
        }
        if (account.statut() != StatutCompte.ACTIF) {
            throw conflict("L'étudiant est inactif.");
        }
    }

    private Inscription findInscription(ObjectId id) {
        return inscriptions.findById(id).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Inscription inexistante."));
    }

    private void authorizeRead(Inscription inscription, CurrentUser user) {
        if (user.role() == Role.ADMIN
                || (user.role() == Role.ETUDIANT && user.id().equals(inscription.etudiantId()))) {
            return;
        }
        if (user.role() == Role.FORMATEUR && formations.findById(inscription.formationId())
                .filter(formation -> formation.formateurId().equals(user.id())).isPresent()) {
            return;
        }
        throw new AccessDeniedException("Accès interdit");
    }

    private void requireOpen(Formation formation) {
        if (formation.statut() != StatutFormation.OUVERTE) {
            throw conflict("La formation n'est pas ouverte.");
        }
    }

    private void requirePending(Inscription inscription) {
        if (inscription.statut() != StatutInscription.EN_ATTENTE) {
            throw conflict("L'inscription n'est pas en attente.");
        }
    }

    private void requireUngraded(Inscription inscription) {
        if (inscription.note() != null) {
            throw conflict("Une inscription notée ne peut pas être annulée.");
        }
    }

    private InscriptionResponse changeStatus(Inscription inscription, StatutInscription statut) {
        return InscriptionResponse.from(inscriptions.save(new Inscription(inscription.id(), inscription.etudiantId(),
                inscription.formationId(), inscription.dateInscription(), statut, inscription.note())));
    }

    private <T> T write(Supplier<T> operation) {
        try {
            return Objects.requireNonNull(transactions.execute(status -> operation.get()));
        } catch (DuplicateKeyException exception) {
            throw conflict("Une inscription existe déjà pour cette formation.");
        } catch (DataAccessException | TransactionException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof MongoException mongoException
                        && !mongoException.hasErrorLabel("UnknownTransactionCommitResult")
                        && (mongoException.getCode() == 112
                        || mongoException.hasErrorLabel("TransientTransactionError"))) {
                    throw conflict("Modification simultanée, veuillez réessayer.");
                }
            }
            throw exception;
        }
    }

    private BusinessException validation(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    private BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    public record Creation(InscriptionResponse inscription, boolean created) {
    }
}

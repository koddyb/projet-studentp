package fr.iris.formation.inscription;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Formation;
import fr.iris.formation.domain.Inscription;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutInscription;
import fr.iris.formation.repository.EtudiantRepository;
import fr.iris.formation.security.CurrentUser;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class NoteService {

    private final InscriptionService inscriptions;
    private final EtudiantRepository etudiants;
    private final MongoTemplate mongo;

    public NoteService(InscriptionService inscriptions, EtudiantRepository etudiants, MongoTemplate mongo) {
        this.inscriptions = inscriptions;
        this.etudiants = etudiants;
        this.mongo = mongo;
    }

    /**
     * Grades a confirmed enrollment, or corrects its grade (RG-22, RG-27). Cancelling the enrollment or the formation
     * writes the same formation document: whichever commits second fails with a conflict, so a cancelled enrollment
     * can never receive a grade.
     */
    public InscriptionResponse grade(ObjectId id, BigDecimal note, CurrentUser user) {
        return inscriptions.write(() -> {
            Inscription inscription = inscriptions.findInscription(id);
            // Checked before locking: a request that is not allowed must not write anything
            if (user.role() != Role.ADMIN && !isResponsible(user, inscription.formationId())) {
                throw new AccessDeniedException("Accès interdit");
            }
            inscriptions.lockFormation(inscription.formationId());
            if (inscription.statut() != StatutInscription.CONFIRMEE) {
                throw inscriptions.conflict("Seule une inscription confirmée peut être notée.");
            }
            return InscriptionResponse.from(mongo.findAndModify(Query.query(Criteria.where("_id").is(id)),
                    Update.update("note", note), FindAndModifyOptions.options().returnNew(true), Inscription.class));
        });
    }

    /** Graded confirmed enrollments, latest first, with their simple average (RG-23). */
    public NotesEtudiant studentGrades(ObjectId etudiantId) {
        if (!etudiants.existsById(etudiantId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Étudiant inexistant.");
        }
        List<Inscription> graded = mongo.find(Query.query(Criteria.where("etudiantId").is(etudiantId)
                        .and("statut").is(StatutInscription.CONFIRMEE).and("note").ne(null))
                .with(Sort.by(Sort.Order.desc("dateInscription"), Sort.Order.asc("_id"))), Inscription.class);
        return new NotesEtudiant(etudiantId.toHexString(), graded.stream().map(InscriptionResponse::from).toList(),
                average(graded));
    }

    private boolean isResponsible(CurrentUser user, ObjectId formationId) {
        return user.role() == Role.FORMATEUR && mongo.exists(Query.query(Criteria.where("_id").is(formationId)
                .and("formateurId").is(user.id())), Formation.class);
    }

    /** Rounded half up to two decimals, like the /stats averages: 14.125 gives 14.13. Null without any grade. */
    private BigDecimal average(List<Inscription> graded) {
        if (graded.isEmpty()) {
            return null;
        }
        return graded.stream().map(Inscription::note).reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(graded.size()), 2, RoundingMode.HALF_UP);
    }
}

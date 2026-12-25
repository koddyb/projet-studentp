package fr.iris.formation.etudiant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Etudiant;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutInscription;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.formation.PageResponse;
import fr.iris.formation.repository.EtudiantRepository;
import fr.iris.formation.repository.UtilisateurRepository;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EtudiantService {

    private static final Map<String, String> SORT_FIELDS = Map.of(
            "nom", "nom", "prenom", "prenom", "email", "email", "dateCreation", "compte.dateCreation");

    private final EtudiantRepository etudiants;
    private final UtilisateurRepository utilisateurs;
    private final MongoTemplate mongo;

    public EtudiantService(EtudiantRepository etudiants, UtilisateurRepository utilisateurs, MongoTemplate mongo) {
        this.etudiants = etudiants;
        this.utilisateurs = utilisateurs;
        this.mongo = mongo;
    }

    public PageResponse<EtudiantResponse> list(String q, Niveau niveau, StatutCompte statut,
            int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw validation("Pagination invalide.");
        }
        String field = "nom";
        Sort.Direction direction = Sort.Direction.ASC;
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
        stages.add(Aggregation.lookup("utilisateurs", "_id", "_id", "compte"));
        stages.add(Aggregation.unwind("compte"));
        stages.add(Aggregation.match(Criteria.where("compte.role").is(Role.ETUDIANT.name())));
        if (q != null && !q.isBlank()) {
            String literal = Pattern.quote(q.strip());
            stages.add(Aggregation.match(new Criteria().orOperator(
                    Criteria.where("nom").regex(literal, "i"),
                    Criteria.where("prenom").regex(literal, "i"),
                    Criteria.where("email").regex(literal, "i"))));
        }
        if (niveau != null) {
            stages.add(Aggregation.match(Criteria.where("niveau").is(niveau.name())));
        }
        if (statut != null) {
            stages.add(Aggregation.match(Criteria.where("compte.statut").is(statut.name())));
        }

        List<AggregationOperation> countStages = new ArrayList<>(stages);
        countStages.add(Aggregation.count().as("total"));
        Document count = mongo.aggregate(Aggregation.newAggregation(countStages), "etudiants", Document.class)
                .getUniqueMappedResult();
        long total = count == null ? 0 : ((Number) count.get("total")).longValue();
        PageRequest pageable = PageRequest.of(page, size);
        stages.add(Aggregation.sort(Sort.by(direction, field).and(Sort.by(Sort.Direction.ASC, "_id"))));
        stages.add(Aggregation.skip(pageable.getOffset()));
        stages.add(Aggregation.limit(size));
        List<EtudiantResponse> content = mongo.aggregate(Aggregation.newAggregation(stages), "etudiants", Document.class)
                .getMappedResults().stream().map(document -> EtudiantResponse.from(
                        mongo.getConverter().read(Etudiant.class, document),
                        mongo.getConverter().read(Utilisateur.class, document.get("compte", Document.class)))).toList();
        return PageResponse.from(new PageImpl<>(content, pageable, total));
    }

    public EtudiantResponse get(ObjectId id) {
        Etudiant etudiant = findStudent(id);
        return EtudiantResponse.from(etudiant, findAccount(id));
    }

    @Transactional
    public EtudiantResponse update(ObjectId id, EtudiantController.UpdateRequest request) {
        findStudent(id);
        Utilisateur account = findAccount(id);
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        Utilisateur updatedAccount = new Utilisateur(id, email, account.motDePasseHash(),
                account.role(), account.statut(), account.dateCreation());
        Etudiant updatedStudent = new Etudiant(id, request.nom().strip(), request.prenom().strip(),
                email, request.niveau());
        try {
            utilisateurs.save(updatedAccount);
            etudiants.save(updatedStudent);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT", "Adresse email déjà utilisée.");
        }
        return EtudiantResponse.from(updatedStudent, updatedAccount);
    }

    @Transactional
    public void delete(ObjectId id) {
        findStudent(id);
        findAccount(id);
        // RG-20: pending, confirmed or graded inscriptions block the deletion.
        if (mongo.exists(Query.query(Criteria.where("etudiantId").is(id).orOperator(
                Criteria.where("statut").ne(StatutInscription.ANNULEE),
                Criteria.where("note").ne(null))), "inscriptions")) {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT", "L'étudiant possède des inscriptions.");
        }
        // RG-21: the remaining cancelled and ungraded inscriptions are purged.
        mongo.remove(Query.query(Criteria.where("etudiantId").is(id)
                .and("statut").is(StatutInscription.ANNULEE).and("note").is(null)), "inscriptions");
        etudiants.deleteById(id);
        utilisateurs.deleteById(id);
    }

    private Etudiant findStudent(ObjectId id) {
        return etudiants.findById(id).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Étudiant inexistant."));
    }

    private Utilisateur findAccount(ObjectId id) {
        Utilisateur account = utilisateurs.findById(id).orElseThrow(() ->
                new IllegalStateException("Compte associé à l'étudiant introuvable."));
        if (account.role() != Role.ETUDIANT) {
            throw new IllegalStateException("Rôle du compte étudiant incohérent.");
        }
        return account;
    }

    private BusinessException validation(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }
}

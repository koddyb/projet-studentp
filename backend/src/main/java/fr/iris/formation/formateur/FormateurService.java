package fr.iris.formation.formateur;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Formateur;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.Utilisateur;
import fr.iris.formation.formation.PageResponse;
import fr.iris.formation.repository.FormateurRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FormateurService {

    private static final Map<String, String> SORT_FIELDS = Map.of(
            "nom", "nom", "prenom", "prenom", "email", "email", "specialite", "specialite");

    private final FormateurRepository formateurs;
    private final UtilisateurRepository utilisateurs;
    private final MongoTemplate mongo;
    private final PasswordEncoder passwords;

    public FormateurService(FormateurRepository formateurs, UtilisateurRepository utilisateurs,
            MongoTemplate mongo, PasswordEncoder passwords) {
        this.formateurs = formateurs;
        this.utilisateurs = utilisateurs;
        this.mongo = mongo;
        this.passwords = passwords;
    }

    public PageResponse<FormateurResponse> list(String q, StatutCompte statut, int page, int size, String sort) {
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
        stages.add(Aggregation.match(Criteria.where("compte.role").is(Role.FORMATEUR.name())));
        if (q != null && !q.isBlank()) {
            String literal = Pattern.quote(q.strip());
            stages.add(Aggregation.match(new Criteria().orOperator(
                    Criteria.where("nom").regex(literal, "i"),
                    Criteria.where("prenom").regex(literal, "i"),
                    Criteria.where("email").regex(literal, "i"),
                    Criteria.where("specialite").regex(literal, "i"))));
        }
        if (statut != null) {
            stages.add(Aggregation.match(Criteria.where("compte.statut").is(statut.name())));
        }
        List<AggregationOperation> countStages = new ArrayList<>(stages);
        countStages.add(Aggregation.count().as("total"));
        Document count = mongo.aggregate(Aggregation.newAggregation(countStages), "formateurs", Document.class)
                .getUniqueMappedResult();
        long total = count == null ? 0 : ((Number) count.get("total")).longValue();
        PageRequest pageable = PageRequest.of(page, size);
        stages.add(Aggregation.sort(Sort.by(direction, field).and(Sort.by(Sort.Direction.ASC, "_id"))));
        stages.add(Aggregation.skip(pageable.getOffset()));
        stages.add(Aggregation.limit(size));
        List<FormateurResponse> content = mongo.aggregate(Aggregation.newAggregation(stages), "formateurs", Document.class)
                .getMappedResults().stream().map(document -> FormateurResponse.from(
                        mongo.getConverter().read(Formateur.class, document),
                        mongo.getConverter().read(Utilisateur.class, document.get("compte", Document.class)))).toList();
        return PageResponse.from(new PageImpl<>(content, pageable, total));
    }

    @Transactional(readOnly = true)
    public FormateurResponse get(ObjectId id) {
        return FormateurResponse.from(findFormateur(id), findAccount(id));
    }

    @Transactional
    public FormateurResponse create(FormateurController.CreateRequest request) {
        if (request.motDePasse().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw validation("Mot de passe trop long.");
        }
        ObjectId id = new ObjectId();
        String email = normalizeEmail(request.email());
        Utilisateur account = new Utilisateur(id, email, passwords.encode(request.motDePasse()),
                Role.FORMATEUR, StatutCompte.ACTIF, Instant.now());
        Formateur formateur = new Formateur(id, request.nom().strip(), request.prenom().strip(),
                email, request.specialite().strip());
        try {
            utilisateurs.insert(account);
            formateurs.insert(formateur);
        } catch (DuplicateKeyException exception) {
            throw conflict("Adresse email déjà utilisée.");
        }
        return FormateurResponse.from(formateur, account);
    }

    @Transactional
    public FormateurResponse update(ObjectId id, FormateurController.UpdateRequest request) {
        findFormateur(id);
        Utilisateur account = findAccount(id);
        String email = normalizeEmail(request.email());
        Utilisateur updatedAccount = new Utilisateur(id, email, account.motDePasseHash(),
                account.role(), account.statut(), account.dateCreation());
        Formateur updatedFormateur = new Formateur(id, request.nom().strip(), request.prenom().strip(),
                email, request.specialite().strip());
        try {
            utilisateurs.save(updatedAccount);
            formateurs.save(updatedFormateur);
        } catch (DuplicateKeyException exception) {
            throw conflict("Adresse email déjà utilisée.");
        }
        return FormateurResponse.from(updatedFormateur, updatedAccount);
    }

    @Transactional
    public void delete(ObjectId id) {
        findFormateur(id);
        findAccount(id);
        if (mongo.exists(Query.query(Criteria.where("formateurId").is(id)), "formations")) {
            throw conflict("Le formateur possède des formations.");
        }
        formateurs.deleteById(id);
        utilisateurs.deleteById(id);
    }

    private Formateur findFormateur(ObjectId id) {
        return formateurs.findById(id).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Formateur inexistant."));
    }

    private Utilisateur findAccount(ObjectId id) {
        Utilisateur account = utilisateurs.findById(id).orElseThrow(() ->
                new IllegalStateException("Compte associé au formateur introuvable."));
        if (account.role() != Role.FORMATEUR) {
            throw new IllegalStateException("Rôle du compte formateur incohérent.");
        }
        return account;
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private BusinessException validation(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    private BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, "CONFLICT", message);
    }
}

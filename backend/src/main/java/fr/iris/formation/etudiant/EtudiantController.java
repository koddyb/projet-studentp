package fr.iris.formation.etudiant;

import fr.iris.formation.auth.AuthService;
import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.formation.PageResponse;
import fr.iris.formation.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/etudiants")
public class EtudiantController {

    private final EtudiantService service;
    private final AuthService auth;

    public EtudiantController(EtudiantService service, AuthService auth) {
        this.service = service;
        this.auth = auth;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<EtudiantResponse> list(@RequestParam(required = false) String q,
            @RequestParam(required = false) Niveau niveau, @RequestParam(required = false) StatutCompte statut,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return service.list(q, niveau, statut, page, size, sort);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public EtudiantResponse create(@Valid @RequestBody CreateRequest request) {
        var result = auth.register(request.nom(), request.prenom(), request.email(),
                request.motDePasse(), request.niveau());
        var student = result.etudiant();
        return new EtudiantResponse(student.id().toHexString(), student.nom(), student.prenom(), student.email(),
                student.niveau(), StatutCompte.ACTIF, result.dateCreation());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ETUDIANT')")
    public EtudiantResponse get(@PathVariable String id, @AuthenticationPrincipal CurrentUser user) {
        ObjectId objectId = parseId(id);
        if (user.role() != Role.ADMIN && !user.id().equals(objectId)) {
            throw new AccessDeniedException("Accès interdit");
        }
        return service.get(objectId);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public EtudiantResponse update(@PathVariable String id, @Valid @RequestBody UpdateRequest request) {
        return service.update(parseId(id), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable String id) {
        service.delete(parseId(id));
    }

    private ObjectId parseId(String id) {
        if (!ObjectId.isValid(id)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Identifiant invalide.");
        }
        return new ObjectId(id);
    }

    public record CreateRequest(@NotBlank String nom, @NotBlank String prenom, @NotBlank @Email String email,
            @NotBlank @Size(min = 8) String motDePasse, @NotNull Niveau niveau) {
        public CreateRequest {
            email = email == null ? null : email.strip();
        }
    }

    public record UpdateRequest(@NotBlank String nom, @NotBlank String prenom, @NotBlank @Email String email,
            @NotNull Niveau niveau) {
        public UpdateRequest {
            email = email == null ? null : email.strip();
        }
    }
}

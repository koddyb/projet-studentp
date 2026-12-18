package fr.iris.formation.formateur;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.formation.FormationResponse;
import fr.iris.formation.formation.FormationService;
import fr.iris.formation.formation.PageResponse;
import fr.iris.formation.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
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
@RequestMapping("/formateurs")
public class FormateurController {

    private final FormateurService service;
    private final FormationService formations;

    public FormateurController(FormateurService service, FormationService formations) {
        this.service = service;
        this.formations = formations;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<FormateurResponse> list(@RequestParam(required = false) String q,
            @RequestParam(required = false) StatutCompte statut,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return service.list(q, statut, page, size, sort);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public FormateurResponse create(@Valid @RequestBody CreateRequest request) {
        return service.create(request);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FORMATEUR')")
    public FormateurResponse get(@PathVariable String id, @AuthenticationPrincipal CurrentUser user) {
        return service.get(authorizedId(id, user));
    }

    @GetMapping("/{id}/formations")
    @PreAuthorize("hasAnyRole('ADMIN', 'FORMATEUR')")
    public PageResponse<FormationResponse> formations(@PathVariable String id,
            @AuthenticationPrincipal CurrentUser user, @RequestParam(required = false) String q,
            @RequestParam(required = false) String categorie, @RequestParam(required = false) Niveau niveau,
            @RequestParam(required = false) StatutFormation statut,
            @RequestParam(required = false) String formateurId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        ObjectId objectId = authorizedId(id, user);
        service.get(objectId);
        return formations.listForFormateur(objectId, q, categorie, niveau, statut, formateurId, page, size, sort);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public FormateurResponse update(@PathVariable String id, @Valid @RequestBody UpdateRequest request) {
        return service.update(parseId(id), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable String id) {
        service.delete(parseId(id));
    }

    private ObjectId authorizedId(String id, CurrentUser user) {
        ObjectId objectId = parseId(id);
        if (user.role() != Role.ADMIN && !user.id().equals(objectId)) {
            throw new AccessDeniedException("Accès interdit");
        }
        return objectId;
    }

    private ObjectId parseId(String id) {
        if (!ObjectId.isValid(id)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Identifiant invalide.");
        }
        return new ObjectId(id);
    }

    public record CreateRequest(@NotBlank String nom, @NotBlank String prenom, @NotBlank @Email String email,
            @NotBlank @Size(min = 8) String motDePasse, @NotBlank String specialite) {
        public CreateRequest {
            email = email == null ? null : email.strip();
        }
    }

    public record UpdateRequest(@NotBlank String nom, @NotBlank String prenom, @NotBlank @Email String email,
            @NotBlank String specialite) {
        public UpdateRequest {
            email = email == null ? null : email.strip();
        }
    }
}

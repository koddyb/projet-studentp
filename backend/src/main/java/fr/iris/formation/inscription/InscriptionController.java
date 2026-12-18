package fr.iris.formation.inscription;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutInscription;
import fr.iris.formation.formation.PageResponse;
import fr.iris.formation.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inscriptions")
public class InscriptionController {

    private final InscriptionService service;

    public InscriptionController(InscriptionService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ETUDIANT')")
    public ResponseEntity<InscriptionResponse> create(@Valid @RequestBody CreateRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        ObjectId etudiantId = parseId(request.etudiantId());
        if (user.role() != Role.ADMIN && !user.id().equals(etudiantId)) {
            throw new AccessDeniedException("Accès interdit");
        }
        InscriptionService.Creation result = service.create(etudiantId, parseId(request.formationId()));
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.inscription());
    }

    @GetMapping
    public PageResponse<InscriptionResponse> list(@AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) String etudiantId, @RequestParam(required = false) String formationId,
            @RequestParam(required = false) StatutInscription statut,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return service.list(user, etudiantId == null ? null : parseId(etudiantId),
                formationId == null ? null : parseId(formationId), statut, page, size, sort);
    }

    @GetMapping("/{id}")
    public InscriptionResponse get(@PathVariable String id, @AuthenticationPrincipal CurrentUser user) {
        return service.get(parseId(id), user);
    }

    @PostMapping("/{id}/valider")
    @PreAuthorize("hasRole('ADMIN')")
    public InscriptionResponse validate(@PathVariable String id) {
        return service.validate(parseId(id));
    }

    @PostMapping("/{id}/refuser")
    @PreAuthorize("hasRole('ADMIN')")
    public InscriptionResponse refuse(@PathVariable String id) {
        return service.refuse(parseId(id));
    }

    @PostMapping("/{id}/annuler")
    @PreAuthorize("hasAnyRole('ADMIN', 'ETUDIANT')")
    public InscriptionResponse cancel(@PathVariable String id, @AuthenticationPrincipal CurrentUser user) {
        return service.cancel(parseId(id), user);
    }

    private ObjectId parseId(String id) {
        if (!ObjectId.isValid(id)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Identifiant invalide.");
        }
        return new ObjectId(id);
    }

    public record CreateRequest(@NotBlank String etudiantId, @NotBlank String formationId) {
    }
}

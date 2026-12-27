package fr.iris.formation.compte;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Role;
import fr.iris.formation.domain.StatutCompte;
import fr.iris.formation.formation.PageResponse;
import fr.iris.formation.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/utilisateurs")
@PreAuthorize("hasRole('ADMIN')")
public class CompteController {

    private final CompteService service;

    public CompteController(CompteService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<CompteResponse> list(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) StatutCompte statut,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return service.list(role, statut, page, size, sort);
    }

    @PatchMapping("/{id}/statut")
    public CompteResponse changeStatus(@PathVariable String id, @Valid @RequestBody StatutCompteUpdate request,
            @AuthenticationPrincipal CurrentUser user) {
        if (!ObjectId.isValid(id)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Identifiant invalide.");
        }
        return service.changeStatus(new ObjectId(id), request.statut(), user.id());
    }

    public record StatutCompteUpdate(@NotNull StatutCompte statut) {
    }
}

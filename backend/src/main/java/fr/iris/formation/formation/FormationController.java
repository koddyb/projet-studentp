package fr.iris.formation.formation;

import fr.iris.formation.domain.Niveau;
import fr.iris.formation.domain.StatutFormation;
import fr.iris.formation.security.CurrentUser;
import jakarta.validation.Valid;
import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/formations")
public class FormationController {

    private final FormationService service;

    public FormationController(FormationService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<FormationResponse> list(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String categorie,
            @RequestParam(required = false) Niveau niveau,
            @RequestParam(required = false) StatutFormation statut,
            @RequestParam(required = false) String formateurId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return service.listVisibleTo(user.role(), q, categorie, niveau, statut, formateurId, page, size, sort);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public FormationResponse create(@Valid @RequestBody FormationRequest request) {
        return service.create(request);
    }

    @GetMapping("/{id}")
    public FormationResponse get(@PathVariable String id, @AuthenticationPrincipal CurrentUser user) {
        return service.getVisibleTo(user, parseId(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public FormationResponse update(@PathVariable String id, @Valid @RequestBody FormationRequest request) {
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
            throw new fr.iris.formation.common.BusinessException(
                    HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Identifiant invalide.");
        }
        return new ObjectId(id);
    }
}

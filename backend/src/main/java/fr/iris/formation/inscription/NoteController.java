package fr.iris.formation.inscription;

import fr.iris.formation.common.BusinessException;
import fr.iris.formation.domain.Role;
import fr.iris.formation.security.CurrentUser;
import jakarta.validation.Valid;
import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NoteController {

    private final NoteService service;

    public NoteController(NoteService service) {
        this.service = service;
    }

    @PutMapping("/inscriptions/{id}/note")
    @PreAuthorize("hasAnyRole('ADMIN', 'FORMATEUR')")
    public InscriptionResponse grade(@PathVariable String id, @Valid @RequestBody NoteUpdate request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.grade(parseId(id), request.note(), user);
    }

    @GetMapping("/etudiants/{id}/notes")
    @PreAuthorize("hasAnyRole('ADMIN', 'ETUDIANT')")
    public NotesEtudiant studentGrades(@PathVariable String id, @AuthenticationPrincipal CurrentUser user) {
        ObjectId etudiantId = parseId(id);
        // Checked before any read, so that the answer never reveals whether another student exists
        if (user.role() != Role.ADMIN && !user.id().equals(etudiantId)) {
            throw new AccessDeniedException("Accès interdit");
        }
        return service.studentGrades(etudiantId);
    }

    private ObjectId parseId(String id) {
        if (!ObjectId.isValid(id)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Identifiant invalide.");
        }
        return new ObjectId(id);
    }
}

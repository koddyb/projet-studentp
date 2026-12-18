package fr.iris.formation.stats;

import java.util.List;

import fr.iris.formation.security.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/stats")
@PreAuthorize("hasRole('ADMIN')")
public class StatsController {

    private final StatsService service;

    public StatsController(StatsService service) {
        this.service = service;
    }

    @GetMapping("/totaux")
    public Totaux totaux() {
        return service.totaux();
    }

    @GetMapping("/inscriptions-par-formation")
    public List<InscriptionsParFormation> inscriptionsParFormation() {
        return service.inscriptionsParFormation();
    }

    @GetMapping("/formations-par-categorie")
    public List<FormationsParCategorie> formationsParCategorie() {
        return service.formationsParCategorie();
    }

    @GetMapping("/prix-moyen")
    public PrixMoyen prixMoyen() {
        return service.prixMoyen();
    }

    @GetMapping("/moyenne-generale")
    public MoyenneGenerale moyenneGenerale() {
        return service.moyenneGenerale();
    }

    @GetMapping("/top-formations")
    public List<InscriptionsParFormation> topFormations() {
        return service.topFormations();
    }

    @GetMapping("/top-etudiants")
    public List<TopEtudiant> topEtudiants() {
        return service.topEtudiants();
    }

    /** The trainer id comes from the session, never from the request. */
    @GetMapping("/mes-formations")
    @PreAuthorize("hasRole('FORMATEUR')")
    public List<StatistiquesFormation> mesFormations(@AuthenticationPrincipal CurrentUser user) {
        return service.mesFormations(user.id());
    }
}

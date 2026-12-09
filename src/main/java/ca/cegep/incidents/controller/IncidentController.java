package ca.cegep.incidents.controller;

import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.service.IncidentService;
import ca.cegep.incidents.utils.IncidentRequest;
import jakarta.validation.Valid;
import ca.cegep.incidents.utils.enums.*;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Arrays;

/** CONTRÔLEUR REST : signalement et suivi des incidents. */
@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService service; 

    public IncidentController(IncidentService service) {
        this.service = service;
    }

    @GetMapping
    public List<Incident> lister() {
        return service.lister();
    }

    @GetMapping("/{id}")
    public Incident trouver(@PathVariable Long id) {
        return service.trouver(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED) //FIXED modifier et créer ont de la logique doublée
    public Incident creer(@Valid @RequestBody IncidentRequest requete) {
        return service.creer(
            requete.description(),
            requete.priorite(),
            requete.posteId(),
            requete.technicienAssigne()
        );
    }

    @PutMapping("/{id}") //FIXED primitive obsession (ça converti tout en string à partir valeurs bruts, rends la vérifs pls dure, peut permettre des mauvais formats)
    public Incident modifier(@PathVariable Long id, @Valid @RequestBody IncidentRequest requete) {
        return service.modifier(
            id,
            requete.description(),
            requete.priorite(),
            requete.posteId(),
            requete.technicienAssigne()
        );
    }

    @PatchMapping("/{id}/statut")
    public Incident changerStatut(@PathVariable Long id, @RequestBody Map<String, String> corps) {
        return service.changerStatut(id, corps.get("statut"));
    }

    @PatchMapping("/{id}/assigner")
    public Incident assignerTechnicien(@PathVariable Long id, @RequestBody Map<String, String> corps) {
        return service.assignerTechnicien(id, corps.get("technicien"));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }

    @GetMapping("/{id}/delai-cible")
    public Map<String, Integer> delaiCible(@PathVariable Long id, @RequestParam int heuresEcoulees) {
        Incident incident = service.trouver(id);
        return Map.of("delaiCibleHeures", service.calculerDelaiCibleHeures(incident.getPriorite(), heuresEcoulees));
    }
}

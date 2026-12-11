package ca.cegep.incidents.controller;

import java.nio.charset.StandardCharsets;

import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.service.IncidentService;
import ca.cegep.incidents.utils.IncidentUtil;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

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

    @GetMapping(value = "/export", produces = "text/csv")
    public ResponseEntity<String> exporterIncidentsCsv() {
        return ResponseEntity.ok()
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename("incidents.csv").build().toString())
        .body(service.exporterCsv());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED) //FIXED modifier et créer ont de la logique doublée
    public Incident creer(@Valid @RequestBody IncidentUtil requete) {
        return service.creer(
            requete.description(),
            requete.priorite(),
            requete.posteId(),
            requete.technicienAssigne()
        );
    }

    @PutMapping("/{id}") //FIXED primitive obsession (ça converti tout en string à partir valeurs bruts, rends la vérifs pls dure, peut permettre des mauvais formats)
    public Incident modifier(@PathVariable Long id, @Valid @RequestBody IncidentUtil requete) {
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

package ca.cegep.incidents;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import ca.cegep.incidents.controller.IncidentController;
import ca.cegep.incidents.controller.PosteController;
import ca.cegep.incidents.exception.GestionnaireErreurs;
import ca.cegep.incidents.exception.RessourceIntrouvableException;
import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.model.Local;
import ca.cegep.incidents.model.Poste;
import ca.cegep.incidents.repository.IncidentRepository;
import ca.cegep.incidents.repository.LocalRepository;
import ca.cegep.incidents.repository.PosteRepository;
import ca.cegep.incidents.service.IncidentService;
import ca.cegep.incidents.service.LocalService;
import ca.cegep.incidents.service.PosteService;
import ca.cegep.incidents.utils.IncidentUtil;
import ca.cegep.incidents.utils.enums.Priorite;
import ca.cegep.incidents.utils.enums.Statut;

class ServicesAndControllersTest {

    @Test
    void localService_gereCreationRechercheModificationEtSuppression() {
        LocalRepository repository = new LocalRepository();
        LocalService service = new LocalService(repository);
        int nombreInitial = service.lister().size();

        Local cree = service.creer("S-100", "S");
        Local trouve = service.trouver(cree.getId());
        String nomTrouve = trouve.getNom();
        Local modifie = service.modifier(cree.getId(), "S-101", "R");
        service.supprimer(cree.getId());

        assertEquals(nombreInitial, service.lister().size());
        assertEquals("S-100", nomTrouve);
        assertEquals("S-101", modifie.getNom());
        assertEquals("R", modifie.getBatiment());
        assertThrows(RessourceIntrouvableException.class, () -> service.trouver(cree.getId()));
    }

    @Test
    void localService_refuseNomNulOuVideEtLocalInexistant() {
        LocalService service = new LocalService(new LocalRepository());

        assertThrows(IllegalArgumentException.class, () -> service.creer(null, "S"));
        assertThrows(IllegalArgumentException.class, () -> service.creer("   ", "S"));
        assertThrows(IllegalArgumentException.class, () -> service.modifier(1L, "", "S"));
        assertThrows(RessourceIntrouvableException.class, () -> service.trouver(999L));
        assertThrows(RessourceIntrouvableException.class, () -> service.modifier(999L, "S-100", "S"));
        assertThrows(RessourceIntrouvableException.class, () -> service.supprimer(999L));
    }

    @Test
    void posteService_gereListesRechercheCreationEtatEtSuppression() {
        PosteRepository repository = new PosteRepository();
        PosteService service = new PosteService(repository, new LocalRepository());
        int nombreInitial = service.lister().size();

        Poste cree = service.creer("Poste 99", "FONCTIONNEL", 1L);
        Poste trouve = service.trouver(cree.getId());
        List<Poste> postesDuLocal = service.listerParLocal(1L);
        Poste modifie = service.changerEtat(cree.getId(), "HORS_SERVICE");
        service.supprimer(cree.getId());

        assertEquals(4, postesDuLocal.size());
        assertEquals("Poste 99", trouve.getNumero());
        assertEquals("HORS_SERVICE", modifie.getEtat());
        assertFalse(service.lister().stream().anyMatch(poste -> poste.getId().equals(cree.getId())));
    }

    @Test
    void posteService_refuseNumeroVideEtLocalInexistant() {
        PosteService service = new PosteService(new PosteRepository(), new LocalRepository());

        assertThrows(IllegalArgumentException.class, () -> service.creer(null, "FONCTIONNEL", 1L));
        assertThrows(IllegalArgumentException.class, () -> service.creer("  ", "FONCTIONNEL", 1L));
        assertThrows(RessourceIntrouvableException.class,
                () -> service.creer("Poste 99", "FONCTIONNEL", 999L));
        assertThrows(RessourceIntrouvableException.class, () -> service.listerParLocal(999L));
        assertThrows(RessourceIntrouvableException.class, () -> service.trouver(999L));
        assertThrows(RessourceIntrouvableException.class, () -> service.supprimer(999L));
    }

    @Test
    void posteController_gereListeFiltreeCreationEtatEtSuppression() {
        PosteService service = new PosteService(new PosteRepository(), new LocalRepository());
        PosteController controller = new PosteController(service);
        int nombreInitial = controller.lister(null).size();

        Poste cree = controller.creer(Map.of("numero", "Poste 99", "localId", 1));
        Poste trouve = controller.trouver(cree.getId());
        String etatTrouve = trouve.getEtat();
        List<Poste> postesDuLocal = controller.lister(1L);
        Poste modifie = controller.changerEtat(cree.getId(), Map.of("etat", "HORS_SERVICE"));
        controller.supprimer(cree.getId());

        assertEquals(nombreInitial, controller.lister(null).size());
        assertEquals("Poste 99", trouve.getNumero());
        assertEquals("FONCTIONNEL", etatTrouve);
        assertTrue(postesDuLocal.stream().anyMatch(poste -> poste.getId().equals(cree.getId())));
        assertEquals("HORS_SERVICE", modifie.getEtat());
    }

    @Test
    void incidentController_gereOperationsEtExport() {
        IncidentRepository incidentRepository = new IncidentRepository();
        PosteRepository posteRepository = new PosteRepository();
        IncidentService service = new IncidentService(incidentRepository, posteRepository, 3);
        IncidentController controller = new IncidentController(service);

        Incident cree = controller.creer(new IncidentUtil("Panne", Priorite.BASSE, 1L, null));
        Incident trouve = controller.trouver(cree.getId());
        Incident modifie = controller.modifier(cree.getId(),
                new IncidentUtil("Panne modifiée", Priorite.MOYENNE, 1L, "Tech2"));
        Incident statutModifie = controller.changerStatut(cree.getId(), Map.of("statut", "EN_COURS"));
        Incident assigne = controller.assignerTechnicien(cree.getId(), Map.of("technicien", "Tech3"));
        Map<String, Integer> delai = controller.delaiCible(cree.getId(), 4);
        var export = controller.exporterIncidentsCsv();
        controller.supprimer(cree.getId());

        assertTrue(controller.lister().stream().noneMatch(incident -> incident.getId().equals(cree.getId())));
        assertNotNull(trouve.getDateSignalement());
        assertEquals("Panne modifiée", modifie.getDescription());
        assertEquals(Statut.EN_COURS, statutModifie.getStatut());
        assertEquals("Tech3", assigne.getTechnicienAssigne());
        assertEquals(4, delai.get("delaiCibleHeures"));
        assertEquals(HttpStatus.OK, export.getStatusCode());
        assertEquals(MediaType.parseMediaType("text/csv;charset=UTF-8"), export.getHeaders().getContentType());
        assertTrue(export.getHeaders().getFirst("Content-Disposition").contains("incidents.csv"));
        assertTrue(export.getBody().startsWith("id,description,priorite,statut,posteId,dateSignalement"));
    }

    @Test
    void gestionnaireErreurs_mappeLesExceptionsVersLeStatutHttpAttendu() {
        GestionnaireErreurs gestionnaire = new GestionnaireErreurs();

        var introuvable = gestionnaire.gererRessourceIntrouvable(
                new RessourceIntrouvableException("Incident", 77L));
        var argumentInvalide = gestionnaire.gererArgumentInvalide(new IllegalArgumentException("Invalide"));
        var etatInvalide = gestionnaire.gererEtatInvalide(new IllegalStateException("Interdit"));

        assertEquals(HttpStatus.NOT_FOUND, introuvable.getStatusCode());
        assertEquals("Incident introuvable avec l'id 77", introuvable.getBody().get("erreur"));
        assertEquals(HttpStatus.BAD_REQUEST, argumentInvalide.getStatusCode());
        assertEquals("Invalide", argumentInvalide.getBody().get("erreur"));
        assertEquals(HttpStatus.CONFLICT, etatInvalide.getStatusCode());
        assertEquals("Interdit", etatInvalide.getBody().get("erreur"));
    }
}
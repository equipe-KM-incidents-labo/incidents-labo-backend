package ca.cegep.incidents.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import ca.cegep.incidents.exception.RessourceIntrouvableException;
import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.model.Poste;
import ca.cegep.incidents.repository.IncidentRepository;
import ca.cegep.incidents.repository.PosteRepository;
import ca.cegep.incidents.utils.enums.Priorite;
import ca.cegep.incidents.utils.enums.Statut;

/**
 * Squelettes de tests à compléter (voir ENONCE_PROJET.md).
 * Implémentez les 3 tests ci-dessous : 1 simple (sans mock), 1 sur une exception
 * (assertThrows), 1 avec mock (Mockito, vérifiez les interactions avec verify(...)).
 */
@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    @Mock
    private IncidentRepository repository;

    @Mock
    private PosteRepository posteRepository;

    @Test
    void calculerDelaiCibleHeures_prioritesRespectentLeursPlafonds() {
        // Arrange : service sans dépendance à mocker pour ce test
        IncidentService service = creerService(new IncidentRepository(), new PosteRepository(), 3);

        // Act : appeler calculerDelaiCibleHeures("HAUTE", ...) avec une valeur qui dépasse le plafond
        int delaiHaute = service.calculerDelaiCibleHeures(Priorite.HAUTE, 5);
        int delaiMoyenne = service.calculerDelaiCibleHeures(Priorite.MOYENNE, 25);
        int delaiBasse = service.calculerDelaiCibleHeures(Priorite.BASSE, 200);

        // Assert : le résultat ne doit jamais dépasser 4
        assertEquals(4, delaiHaute);
        assertEquals(24, delaiMoyenne);
        assertEquals(72, delaiBasse);
    }

    @Test
    void calculerDelaiCibleHeures_heuresNullesOuNegatives_retourneZero() {
        IncidentService service = creerService(new IncidentRepository(), new PosteRepository(), 3);

        int delaiNul = service.calculerDelaiCibleHeures(Priorite.HAUTE, 0);
        int delaiNegatif = service.calculerDelaiCibleHeures(Priorite.BASSE, -2);

        assertEquals(0, delaiNul);
        assertEquals(0, delaiNegatif);
    }

    @Test
    void calculerDelaiCibleHeures_prioriteNulle_lanceIllegalArgumentException() {
        IncidentService service = creerService(new IncidentRepository(), new PosteRepository(), 3);

        assertThrows(IllegalArgumentException.class,
                () -> service.calculerDelaiCibleHeures(null, 2));
    }

    @Test
    void changerStatut_incidentDejaFerme_lanceIllegalStateExceptionSansSauvegarder() {
        // Arrange : mock repository.findById(...) retournant un incident avec statut FERME
        Incident incident = creerIncident(10L, "Incident fermé", Priorite.BASSE, Statut.FERME, 1L, null);
        when(repository.findById(10L)).thenReturn(Optional.of(incident));
        IncidentService service = creerService(repository, posteRepository, 3);

        // Act + Assert : assertThrows(IllegalStateException.class, () -> ...)
        assertThrows(IllegalStateException.class, () -> service.changerStatut(10L, "OUVERT"));
        // Vérifiez aussi que repository.save(...) n'est jamais appelé (verify(repository, never())...)
        verify(repository, never()).save(any(Incident.class));
    }

    @Test
    void creer_incidentValide_estSauvegardeParLeRepository() {
        // Arrange : when(repository.save(any())).thenAnswer(...) pour retourner l'argument
        when(posteRepository.findById(1L)).thenReturn(Optional.of(new Poste(1L, "Poste 1", "FONCTIONNEL", 1L)));
        when(repository.findAll()).thenReturn(List.of());
        when(repository.save(any(Incident.class))).thenAnswer(invocation -> {
            Incident incident = invocation.getArgument(0);
            incident.setId(101L);
            return incident;
        });
        IncidentService service = creerService(repository, posteRepository, 3);

        // Act : service.creer(...)
        Incident cree = service.creer("Écran noir", Priorite.HAUTE, 1L, null);

        // Assert : verify(repository).save(any())
        assertEquals(101L, cree.getId());
        assertEquals("Tech1", cree.getTechnicienAssigne());
        assertEquals(Statut.ASSIGNE, cree.getStatut());
        verify(repository).save(any(Incident.class));
    }

    @Test
        void creer_donneesInvalides_neSauvegardePasIncident() {
        IncidentRepository incidents = repositoryVide();
        IncidentService service = creerService(incidents, new PosteRepository(), 3);
        int nombreAvant = incidents.findAll().size();

        assertAll(
            () -> assertThrows(IllegalArgumentException.class,
                () -> service.creer(null, Priorite.BASSE, 1L, null)),
            () -> assertThrows(IllegalArgumentException.class,
                () -> service.creer("   ", Priorite.BASSE, 1L, null)),
            () -> assertThrows(IllegalArgumentException.class,
                () -> service.creer("Panne", null, 1L, null)),
            () -> assertThrows(IllegalArgumentException.class,
                () -> service.creer("Panne", Priorite.BASSE, null, null)),
            () -> assertThrows(RessourceIntrouvableException.class,
                () -> service.creer("Panne", Priorite.BASSE, 999L, null)));
        assertEquals(nombreAvant, incidents.findAll().size());
    }

    @Test
    void creer_sansTechnicien_choisitLeTechnicienAvecLaChargeMinimale() {
        IncidentRepository incidents = repositoryVide();
        PosteRepository postes = new PosteRepository();
        ajouterTache(incidents, "Tech1", Statut.OUVERT, 1L);
        ajouterTache(incidents, "Tech1", Statut.EN_COURS, 1L);
        ajouterTache(incidents, "Tech2", Statut.ASSIGNE, 1L);
        IncidentService service = creerService(incidents, postes, 3);

        Incident cree = service.creer("Panne", Priorite.MOYENNE, 1L, null);

        assertEquals("Tech3", cree.getTechnicienAssigne());
        assertEquals(Statut.ASSIGNE, cree.getStatut());
        assertNotNull(cree.getDateSignalement());
    }

    @Test
    void creer_techniciensAvecChargeEgale_choisitLePremierDeLaListe() {
        IncidentRepository incidents = repositoryVide();
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        Incident cree = service.creer("Panne", Priorite.BASSE, 1L, null);

        assertEquals("Tech1", cree.getTechnicienAssigne());
        assertEquals(Statut.ASSIGNE, cree.getStatut());
    }

    @Test
    void creer_incidentsResolusEtFermesNeComptentPasDansLaCharge() {
        IncidentRepository incidents = repositoryVide();
        PosteRepository postes = new PosteRepository();
        ajouterTache(incidents, "Tech1", Statut.OUVERT, 1L);
        ajouterTache(incidents, "Tech1", Statut.EN_COURS, 1L);
        ajouterTache(incidents, "Tech2", Statut.ASSIGNE, 1L);
        ajouterTache(incidents, "Tech3", Statut.RESOLU, 1L);
        ajouterTache(incidents, "Tech3", Statut.FERME, 1L);
        IncidentService service = creerService(incidents, postes, 3);

        Incident cree = service.creer("Panne", Priorite.BASSE, 1L, null);

        assertEquals("Tech3", cree.getTechnicienAssigne());
    }

    @Test
    void creer_technicienFourni_conserveLeTechnicienEtLaisseIncidentOuvert() {
        IncidentService service = creerService(repositoryVide(), new PosteRepository(), 3);

        Incident cree = service.creer("Panne", Priorite.BASSE, 1L, "Technicien manuel");

        assertEquals("Technicien manuel", cree.getTechnicienAssigne());
        assertEquals(Statut.OUVERT, cree.getStatut());
    }

    @Test
    void creer_unIncidentHauteSousLeSeuilEtSurUnAutrePosteNeMetPasLePosteHorsService() {
        IncidentRepository incidents = repositoryVide();
        PosteRepository postes = new PosteRepository();
        ajouterIncident(incidents, "Panne haute autre poste", Priorite.HAUTE, Statut.OUVERT, 2L, null);
        IncidentService service = creerService(incidents, postes, 2);

        service.creer("Panne haute", Priorite.HAUTE, 1L, null);

        assertEquals("FONCTIONNEL", postes.findById(1L).orElseThrow().getEtat());
        assertEquals("FONCTIONNEL", postes.findById(2L).orElseThrow().getEtat());
    }

    @Test
    void creer_unIncidentHauteAuSeuilMetLePosteHorsService() {
        IncidentRepository incidents = repositoryVide();
        PosteRepository postes = new PosteRepository();
        IncidentService service = creerService(incidents, postes, 2);

        service.creer("Panne haute 1", Priorite.HAUTE, 1L, null);
        service.creer("Panne haute 2", Priorite.HAUTE, 1L, null);

        assertEquals("HORS_SERVICE", postes.findById(1L).orElseThrow().getEtat());
    }

    @Test
    void creer_incidentsResolusFermesOuNonHauteNeFontPasAtteindreLeSeuil() {
        IncidentRepository incidents = repositoryVide();
        PosteRepository postes = new PosteRepository();
        ajouterIncident(incidents, "Haute résolu", Priorite.HAUTE, Statut.RESOLU, 1L, null);
        ajouterIncident(incidents, "Haute fermé", Priorite.HAUTE, Statut.FERME, 1L, null);
        ajouterIncident(incidents, "Moyen actif", Priorite.MOYENNE, Statut.OUVERT, 1L, null);
        IncidentService service = creerService(incidents, postes, 2);

        service.creer("Haute active", Priorite.HAUTE, 1L, null);

        assertEquals("FONCTIONNEL", postes.findById(1L).orElseThrow().getEtat());
    }

    @Test
    void creer_seuilNulOuNegatif_desactiveLaMiseHorsService() {
        List<Integer> seuilsDesactives = List.of(0, -1);

        for (int seuil : seuilsDesactives) {
            IncidentRepository incidents = repositoryVide();
            PosteRepository postes = new PosteRepository();
            IncidentService service = creerService(incidents, postes, seuil);

            service.creer("Panne haute", Priorite.HAUTE, 1L, null);

            assertEquals("FONCTIONNEL", postes.findById(1L).orElseThrow().getEtat());
        }
    }

    @Test
    void creer_posteDejaHorsService_neLeSauvegardePasUneSecondeFois() {
        IncidentRepository incidents = repositoryVide();
        ajouterIncident(incidents, "Première panne", Priorite.HAUTE, Statut.OUVERT, 1L, null);
        Poste posteHorsService = new Poste(1L, "Poste 1", "HORS_SERVICE", 1L);
        when(posteRepository.findById(1L)).thenReturn(Optional.of(posteHorsService));
        IncidentService service = creerService(incidents, posteRepository, 2);

        service.creer("Deuxième panne", Priorite.HAUTE, 1L, null);

        assertEquals("HORS_SERVICE", posteHorsService.getEtat());
        verify(posteRepository, never()).save(any(Poste.class));
    }

    @Test
    void changerStatut_statutInvalideOuVide_neSauvegardePasIncident() {
        Incident incident = creerIncident(20L, "Incident ouvert", Priorite.BASSE, Statut.OUVERT, 1L, null);
        when(repository.findById(20L)).thenReturn(Optional.of(incident));
        IncidentService service = creerService(repository, posteRepository, 3);

        assertThrows(IllegalArgumentException.class, () -> service.changerStatut(20L, "INCONNU"));
        assertThrows(IllegalArgumentException.class, () -> service.changerStatut(20L, ""));
        assertThrows(IllegalArgumentException.class, () -> service.changerStatut(20L, "   "));
        assertThrows(IllegalArgumentException.class, () -> service.changerStatut(20L, null));
        verify(repository, never()).save(any(Incident.class));
    }

    @Test
    void changerStatut_incidentInexistant_lanceRessourceIntrouvableException() {
        IncidentRepository incidents = repositoryVide();
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        assertThrows(RessourceIntrouvableException.class,
                () -> service.changerStatut(999L, "EN_COURS"));
    }

    @Test
    void changerStatut_statutValide_estSauvegarde() {
        IncidentRepository incidents = repositoryVide();
        Incident incident = ajouterIncident(incidents, "Incident ouvert", Priorite.BASSE, Statut.OUVERT, 1L, null);
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        Incident modifie = service.changerStatut(incident.getId(), "EN_COURS");

        assertEquals(Statut.EN_COURS, modifie.getStatut());
        assertEquals(Statut.EN_COURS, incidents.findById(incident.getId()).orElseThrow().getStatut());
    }

    @Test
    void assignerTechnicien_nomVide_lanceIllegalArgumentException() {
        IncidentRepository incidents = repositoryVide();
        Incident incident = ajouterIncident(incidents, "Incident ouvert", Priorite.BASSE, Statut.OUVERT, 1L, null);
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        assertThrows(IllegalArgumentException.class,
                () -> service.assignerTechnicien(incident.getId(), "   "));
        assertEquals(Statut.OUVERT, incidents.findById(incident.getId()).orElseThrow().getStatut());
    }

    @Test
    void assignerTechnicien_nomEstNettoyeEtStatutPasseAAssigne() {
        IncidentRepository incidents = repositoryVide();
        Incident incident = ajouterIncident(incidents, "Incident ouvert", Priorite.BASSE, Statut.OUVERT, 1L, null);
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        Incident modifie = service.assignerTechnicien(incident.getId(), "  tEcHnIcIeN  ");

        assertEquals("Technicien", modifie.getTechnicienAssigne());
        assertEquals(Statut.ASSIGNE, modifie.getStatut());
    }

    @Test
    void assignerTechnicien_incidentFerme_lanceIllegalStateExceptionSansSauvegarder() {
        Incident incident = creerIncident(30L, "Incident fermé", Priorite.BASSE, Statut.FERME, 1L, null);
        when(repository.findById(30L)).thenReturn(Optional.of(incident));
        IncidentService service = creerService(repository, posteRepository, 3);

        assertThrows(IllegalStateException.class,
                () -> service.assignerTechnicien(30L, "Tech1"));
        verify(repository, never()).save(any(Incident.class));
    }

    @Test
    void exporterCsv_champsSontDansLeBonOrdreEtLigneTermineeParCrLf() {
        IncidentRepository incidents = repositoryVide();
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        String csvVide = service.exporterCsv();
        assertEquals("id,description,priorite,statut,posteId,dateSignalement,technicienAssigne\r\n", csvVide);

        incidents.save(new Incident(null, "Panne écran", Priorite.HAUTE, Statut.ASSIGNE, 1L,
            LocalDateTime.of(2026, 1, 2, 3, 4), "Tech1"));
        String csv = service.exporterCsv();

        assertTrue(csv.startsWith("id,description,priorite,statut,posteId,dateSignalement,technicienAssigne\r\n"));
        assertTrue(csv.endsWith("3,Panne écran,HAUTE,ASSIGNE,1,2026-01-02T03:04,Tech1\r\n"));
        assertFalse(csv.replace("\r\n", "").contains("\n"));
    }

    @Test
    void exporterCsv_champsNulsSontExportesCommeCellulesVides() {
        IncidentRepository incidents = repositoryVide();
        incidents.save(new Incident(null, null, null, null, null, null, null));
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        String csv = service.exporterCsv();

        assertTrue(csv.endsWith("3,,,,,,\r\n"));
    }

    @Test
    void exporterCsv_echappeVirgulesGuillemetsEtRetoursDeLigne() {
        IncidentRepository incidents = repositoryVide();
        incidents.save(new Incident(null, "Panne, écran \"noir\"\nau démarrage", Priorite.HAUTE,
                Statut.OUVERT, 1L, LocalDateTime.of(2026, 1, 2, 3, 4), null));
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        String csv = service.exporterCsv();

        assertTrue(csv.contains("\"Panne, écran \"\"noir\"\"\nau démarrage\""));
    }

    @Test
    void exporterCsv_prefixeLesFormulesPotentielles() {
        IncidentRepository incidents = repositoryVide();
        incidents.save(new Incident(null, "=SUM(1,1)", Priorite.BASSE, Statut.OUVERT, 1L,
                LocalDateTime.of(2026, 1, 2, 3, 4), null));
        IncidentService service = creerService(incidents, new PosteRepository(), 3);

        String csv = service.exporterCsv();

        assertTrue(csv.contains("\"'=SUM(1,1)\""));
    }

    private IncidentService creerService(IncidentRepository incidents, PosteRepository postes, int seuil) {
        return new IncidentService(incidents, postes, seuil);
    }

    private IncidentRepository repositoryVide() {
        IncidentRepository incidents = new IncidentRepository();
        incidents.findAll().forEach(incident -> incidents.deleteById(incident.getId()));
        return incidents;
    }

    private Incident ajouterTache(IncidentRepository incidents, String technicien, Statut statut, Long posteId) {
        return ajouterIncident(incidents, "Tâche de " + technicien, Priorite.BASSE, statut, posteId, technicien);
    }

    private Incident ajouterIncident(IncidentRepository incidents, String description, Priorite priorite,
            Statut statut, Long posteId, String technicien) {
        return incidents.save(new Incident(null, description, priorite, statut, posteId, LocalDateTime.now(),
                technicien));
    }

    private Incident creerIncident(Long id, String description, Priorite priorite, Statut statut,
            Long posteId, String technicien) {
        return new Incident(id, description, priorite, statut, posteId, LocalDateTime.now(), technicien);
    }
}
package ca.cegep.incidents.service;

import ca.cegep.incidents.exception.RessourceIntrouvableException;
import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.repository.IncidentRepository;
import ca.cegep.incidents.repository.PosteRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ca.cegep.incidents.utils.enums.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.Comparator;

/** Logique métier des incidents. */
@Service
public class IncidentService {

    private static final int MULTIPLICATEUR_HAUTE = 2;
    private static final int MAX_HAUTE_HEURES = 4;
    private static final int MULTIPLICATEUR_MOYENNE = 1;
    private static final int MAX_MOYENNE_HEURES = 24;
    private static final int MAX_BASSE_HEURES = 72;
    private static final List<String> TECHNICIENS = new ArrayList<String>(List.of("Tech1", "Tech2", "Tech3"));
    private final IncidentRepository repository;
    private final PosteRepository posteRepository;
    private final int maxAvantHorsService;
    private static final String DEBUTS_DANGEREUX_CSV = "=+-@\t\r";
    private static final String ENTETE_CSV = "id,description,priorite,statut,posteId,dateSignalement,technicienAssigne";
    private static final String FIN_DE_LIGNE_CSV = "\r\n";


    public IncidentService(IncidentRepository repository, PosteRepository posteRepository, @Value("${incidents.max-avant-hs:3}") int maxAvantHs) {
        this.repository = repository;
        this.posteRepository = posteRepository;
        this.maxAvantHorsService = maxAvantHs;
    }

    public String exporterCsv() {
        //fait la first line du csv
        StringBuilder csv = new StringBuilder(ENTETE_CSV).append(FIN_DE_LIGNE_CSV);
        for (Incident incident : repository.findAll()) {
            csv.append(String.join(",",
                    faireChampCsv(incident.getId()),
                    faireChampCsv(incident.getDescription()),
                    faireChampCsv(incident.getPriorite()),
                    faireChampCsv(incident.getStatut()),
                    faireChampCsv(incident.getPosteId()),
                    faireChampCsv(incident.getDateSignalement()),
                    faireChampCsv(incident.getTechnicienAssigne())));
            csv.append(FIN_DE_LIGNE_CSV);
        }
            return csv.toString();
    }

    static String faireChampCsv(Object valeur) {
        if (valeur == null) {
            return "";
        }
        String texte = valeur.toString();
        if (!texte.isEmpty() && DEBUTS_DANGEREUX_CSV.indexOf(texte.charAt(0)) >= 0) {
            texte = "'" + texte; //pr pas qu'un truc qui lise les csv voit les charactères et bug
        }
        boolean mettreGuillements = texte.contains(",") || texte.contains("\"") //pour pas que du texte avec une virgule/any symbol qui peut affecter le csv soit vu comme une autre valeur csv
                || texte.contains("\n") || texte.contains("\r");
        return mettreGuillements ? "\"" + texte.replace("\"", "\"\"") + "\"" : texte;
    }

    public List<Incident> lister() {
        return repository.findAll();
    }

    public Incident trouver(Long id) {
        return repository.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Incident", id));
    }

    private void verifierPosteExiste(Long posteId) {
        if (posteRepository.findById(posteId).isEmpty()) {
            throw new RessourceIntrouvableException("Poste", posteId);
        }
    }

    //FIXED NOTE (bogue connu, à corriger) : posteId n'est jamais validé ici contre PosteRepository.
    // Un incident peut donc être créé avec un posteId qui ne correspond à aucun poste existant.
    public Incident creer(String description, Priorite priorite, Long posteId, String technicienAssigne) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("La description est obligatoire");
        }
        if (priorite == null) {
            throw new IllegalArgumentException("La priorité est obligatoire");
        }
        if (posteId == null) {
            throw new IllegalArgumentException("Le posteId est obligatoire");
        }
        verifierPosteExiste(posteId);
        String technicien = technicienAssigne;
        Statut statut = Statut.OUVERT;
        if (technicien == null || technicien.isBlank()) {
            technicien = choisirTechnicien();
            if (technicien != null) {
                statut = Statut.ASSIGNE;
            }
        }
        Incident incident = new Incident(null, description, priorite, statut, posteId,
                LocalDateTime.now(), technicien);
        //vu que la verif pour la mise hors service verifie le repository, on save avant
        Incident cree = repository.save(incident);
        verifMettreHorsService(posteId);
        return cree;
    }

    public Incident modifier(Long id, String description, Priorite priorite, Long posteId, String technicienAssigne) {
        Incident incident = trouver(id);
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("La description est obligatoire");
        }
        if (priorite == null) {
            throw new IllegalArgumentException("La priorité est obligatoire");
        }
        if (posteId == null) {
            throw new IllegalArgumentException("Le posteId est obligatoire");
        }
        verifierPosteExiste(posteId);
        incident.setDescription(description);
        incident.setPriorite(priorite);
        incident.setPosteId(posteId);
        incident.setTechnicienAssigne(technicienAssigne);
        //same thing que creer
        Incident cree = repository.save(incident);
        verifMettreHorsService(posteId);
        return cree;
    }

    public void supprimer(Long id) {
        trouver(id);
        repository.deleteById(id);
    }

    //FIXED NOTE (bogue connu, à corriger) : aucune vérification n'empêche de changer le statut d'un
    // incident déjà FERME. Un incident fermé devrait rester immuable.
    public Incident changerStatut(Long id, String nouveauStatut) {
        Incident incident = trouver(id);
        if (incident.getStatut().equals(Statut.FERME)) {
            throw new IllegalStateException("l'incident est déjà fermé, impossible de changer le statut");
        }
        if (nouveauStatut == null || nouveauStatut.isBlank()) {
            throw new IllegalArgumentException("Le statut est obligatoire");
        }
        Statut statutAAppliquer = Statut.valueOf(nouveauStatut.trim().toUpperCase());
        incident.setStatut(statutAAppliquer);
        return repository.save(incident);
    }

    /** FIXED
     * Assigne un technicien à un incident et met à jour son statut.
     * Code smell volontaire (semaine 6) : Long Method — cette méthode mélange validation,
     * mise en forme du nom, journalisation et transition de statut, au lieu de déléguer
     * chacune de ces responsabilités à une méthode dédiée.
     */
    private String formatageNomTechniciens(String nom) {
        String nomNettoye = nom.trim();
        StringBuilder nomMisEnForme = new StringBuilder();
        for (int i = 0; i < nomNettoye.length(); i++) {
            char caractere = nomNettoye.charAt(i);
            if (i == 0) {
                nomMisEnForme.append(Character.toUpperCase(caractere));
            } else {
                nomMisEnForme.append(Character.toLowerCase(caractere));
            }
        }
        return nomMisEnForme.toString();
    }

    private void miseAJourStatutIncident (Incident incident){
        if (incident.getStatut().equals(Statut.OUVERT)) {
            incident.setStatut(Statut.ASSIGNE);
        } else if (incident.getStatut().equals(Statut.ASSIGNE)) {
            incident.setStatut(Statut.ASSIGNE);
        } else if (incident.getStatut().equals(Statut.EN_COURS)) {
            incident.setStatut(Statut.EN_COURS);
        } else {
            incident.setStatut(Statut.ASSIGNE);
        }
    }

    private void affichageAssignationIncident(Incident incident) {
        System.out.println("Technicien " + incident.getTechnicienAssigne()
                + " assigné à l'incident #" + incident.getId());
    }

    public Incident assignerTechnicien(Long id, String technicien) {
        Incident incident = trouver(id);
        if (incident.getStatut().equals(Statut.FERME)) {
            throw new IllegalStateException("l'incident est déjà fermé, impossible de changer le statut");
        }
        if (technicien == null || technicien.isBlank()) {
            throw new IllegalArgumentException("Le nom du technicien est obligatoire");
        }        
        incident.setTechnicienAssigne(formatageNomTechniciens(technicien));
        miseAJourStatutIncident(incident);
        affichageAssignationIncident(incident);
        return repository.save(incident);
    }

    /** FIXED
     * Calcule le délai cible de résolution (en heures) selon la priorité, plafonné.
     * Deux smells volontaires (semaine 6) : nombres magiques (plafonds/facteurs codés en dur)
     * et chaîne de conditions répétée sur une String (la même structure « facteur × heures,
     * plafonné » est répétée 3 fois). À réusiner avec des constantes nommées et un enum Priorite
     * (voir aussi le smell Primitive Obsession documenté sur {@link ca.cegep.incidents.model.Incident}).
     */
    public int calculerDelaiCibleHeures(Priorite priorite, int heuresEcoulees) {
        int delai;
        int delaiMax;

        if (priorite == null) {
            throw new IllegalArgumentException("priorité obligatoire");
        }
        if (heuresEcoulees <= 0) {
            return 0;
        }

        switch (priorite){
            case Priorite.HAUTE:
                delai = MULTIPLICATEUR_HAUTE * heuresEcoulees;
                delaiMax = MAX_HAUTE_HEURES;
                break;
            case Priorite.MOYENNE:
                delai = MULTIPLICATEUR_MOYENNE * heuresEcoulees;
                delaiMax = MAX_MOYENNE_HEURES;
                break;
            default:
                delai = heuresEcoulees / 2;
                delaiMax = MAX_BASSE_HEURES;
                break;
        }
        if (delai > delaiMax) {
            delai = delaiMax;
        }
        return delai;
    }

    private static boolean estActif(Incident incident) {
        return !Statut.RESOLU.equals(incident.getStatut()) && !Statut.FERME.equals(incident.getStatut());
    }

    private String choisirTechnicien() {
        if (TECHNICIENS.isEmpty()) {
            return null;
        }
        Map<String, Long> tachesParTech = repository.findAll().stream()
        .filter(IncidentService::estActif).filter(incident -> incident.getTechnicienAssigne() != null)
        .collect(Collectors.groupingBy(Incident::getTechnicienAssigne, Collectors.counting()));
        return TECHNICIENS.stream()
        .min(Comparator.comparingLong(technicien -> tachesParTech.getOrDefault(technicien, 0L)))
        .orElse(null);
    }

    private void verifMettreHorsService(Long posteId) {
        if (maxAvantHorsService <= 0) {
            return;
        }
        //liste les incidents haute priorité qui sont actifs rn
        long hautePrioriteActifs = repository.findAll().stream()
            .filter(incident -> posteId.equals(incident.getPosteId()))
            .filter(incident -> Priorite.HAUTE.equals(incident.getPriorite()))
            .filter(IncidentService::estActif).count();

        if (hautePrioriteActifs >= maxAvantHorsService) {
            posteRepository.findById(posteId).ifPresent(poste -> {
                if (!"HORS_SERVICE".equals(poste.getEtat())) {
                    poste.setEtat("HORS_SERVICE");
                    posteRepository.save(poste);
                }
            });
    }

    }
}

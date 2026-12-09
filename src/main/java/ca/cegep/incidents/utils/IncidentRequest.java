package ca.cegep.incidents.utils;

import ca.cegep.incidents.utils.enums.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

//Créer et modifier dans le controller ont du code dupliqué donc le DTO peut simplifier
public record IncidentRequest(
    @NotBlank(message = "description obligatoire")
    String description,

    @NotNull (message = "priorité obligatoire")
    Priorite priorite,

    @NotNull(message = "identifiant obligatoire")
    Long posteId,

    String technicienAssigne
) {}

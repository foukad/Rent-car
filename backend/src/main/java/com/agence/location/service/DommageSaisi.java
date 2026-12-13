package com.agence.location.service;

import com.agence.location.domain.Dommage;
import com.agence.location.domain.GraviteDommage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param nouveau au retour : dommage absent au départ (imputable au client)
 */
public record DommageSaisi(
        @NotBlank @Size(max = 80) String zone,
        @Size(max = 255) String description,
        GraviteDommage gravite,
        Boolean nouveau) {

    Dommage versEntite(boolean auRetour) {
        return new Dommage(zone.trim(), description, gravite, auRetour && Boolean.TRUE.equals(nouveau));
    }
}

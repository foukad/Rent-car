package com.agence.location.service.fichier;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * @param repertoire  dossier où sont rangés les PV et photos d'états des lieux
 * @param photosMax   nombre maximal de photos par état des lieux
 */
@ConfigurationProperties(prefix = "location.fichiers")
public record FichiersProperties(Path repertoire, Integer photosMax) {

    public FichiersProperties {
        if (repertoire == null) repertoire = Path.of("donnees", "fichiers");
        if (photosMax == null) photosMax = 20;
    }
}

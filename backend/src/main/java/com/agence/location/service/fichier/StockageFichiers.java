package com.agence.location.service.fichier;

import org.springframework.core.io.Resource;

/**
 * Stockage des fichiers envoyés (PV, photos). Implémentation par défaut sur disque ;
 * une implémentation S3 / Azure Blob peut la remplacer sans toucher aux services.
 */
public interface StockageFichiers {

    /** Enregistre le contenu et renvoie la clé générée pour le relire. */
    String enregistrer(byte[] contenu, String extension);

    Resource lire(String cle);

    void supprimer(String cle);
}

package com.agence.location.service;

public class RessourceIntrouvableException extends RuntimeException {
    public RessourceIntrouvableException(String ressource, Long id) {
        super(ressource + " introuvable : " + id);
    }

    public RessourceIntrouvableException(String ressource, String id) {
        super(ressource + " introuvable : " + id);
    }
}

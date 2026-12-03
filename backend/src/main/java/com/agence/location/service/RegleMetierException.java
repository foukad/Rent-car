package com.agence.location.service;

/** Violation d'une règle de gestion (conflit de dates, statut incompatible...). */
public class RegleMetierException extends RuntimeException {
    public RegleMetierException(String message) {
        super(message);
    }
}

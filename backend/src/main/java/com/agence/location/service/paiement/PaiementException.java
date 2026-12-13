package com.agence.location.service.paiement;

/** Le prestataire de paiement a refusé l'opération ou n'a pas répondu. */
public class PaiementException extends RuntimeException {
    public PaiementException(String message, Throwable cause) {
        super(message, cause);
    }
}

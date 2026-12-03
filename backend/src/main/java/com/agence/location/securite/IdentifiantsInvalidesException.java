package com.agence.location.securite;

public class IdentifiantsInvalidesException extends RuntimeException {
    public IdentifiantsInvalidesException() {
        super("E-mail ou mot de passe incorrect.");
    }
}

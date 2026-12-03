package com.agence.location.securite;

import com.agence.location.domain.Role;

import java.time.Instant;

/** Réponse de connexion : le jeton à envoyer dans l'en-tête « Authorization: Bearer … ». */
public record Session(String jeton, Instant expireLe, Role role, String nom, String email, Long clientId) {
}

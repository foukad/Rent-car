package com.agence.location.securite;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

/** Création de compte depuis l'application mobile client. */
public record Inscription(
        @NotBlank @Size(max = 60) String nom,
        @NotBlank @Size(max = 60) String prenom,
        @NotBlank @Email String email,
        @NotBlank @Size(max = 20) String telephone,
        @NotBlank @Size(max = 30) String numeroPermis,
        @NotNull @PastOrPresent LocalDate datePermis,
        @Past LocalDate dateNaissance,
        @NotBlank @Size(min = 8, max = 72, message = "8 caractères minimum") String motDePasse) {
}

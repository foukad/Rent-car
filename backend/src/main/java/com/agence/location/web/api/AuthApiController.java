package com.agence.location.web.api;

import com.agence.location.repository.UtilisateurRepository;
import com.agence.location.securite.AuthService;
import com.agence.location.securite.IdentifiantsInvalidesException;
import com.agence.location.securite.Inscription;
import com.agence.location.securite.Session;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    public record Connexion(@NotBlank String email, @NotBlank String motDePasse) {
    }

    private final AuthService authService;
    private final UtilisateurRepository utilisateurs;

    public AuthApiController(AuthService authService, UtilisateurRepository utilisateurs) {
        this.authService = authService;
        this.utilisateurs = utilisateurs;
    }

    @PostMapping("/connexion")
    public Session connexion(@Valid @RequestBody Connexion cmd) {
        return authService.connecter(cmd.email(), cmd.motDePasse());
    }

    @PostMapping("/inscription")
    @ResponseStatus(HttpStatus.CREATED)
    public Session inscription(@Valid @RequestBody Inscription cmd) {
        return authService.inscrire(cmd);
    }

    /** Renouvelle le jeton d'un utilisateur encore connecté (et toujours actif). */
    @PostMapping("/renouvellement")
    public Session renouveler(@AuthenticationPrincipal Jwt jwt) {
        return utilisateurs.findByEmailIgnoreCase(jwt.getSubject())
                .filter(u -> u.isActif())
                .map(authService::session)
                .orElseThrow(IdentifiantsInvalidesException::new);
    }
}

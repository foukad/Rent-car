package com.agence.location.securite;

import com.agence.location.domain.Role;
import com.agence.location.repository.UtilisateurRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * En production (sans données de démo), crée le premier compte gestionnaire à partir de
 * ADMIN_EMAIL / ADMIN_PASSWORD si aucun gestionnaire n'existe encore.
 */
@Component
public class PremierGestionnaire implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PremierGestionnaire.class);

    private final SecuriteProperties props;
    private final UtilisateurRepository utilisateurs;
    private final AuthService authService;

    public PremierGestionnaire(SecuriteProperties props, UtilisateurRepository utilisateurs, AuthService authService) {
        this.props = props;
        this.utilisateurs = utilisateurs;
        this.authService = authService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(props.adminEmail()) || !StringUtils.hasText(props.adminMotDePasse())) return;
        if (utilisateurs.existsByRole(Role.GESTIONNAIRE)) return;
        authService.creerCompte(props.adminEmail(), props.adminMotDePasse(), Role.GESTIONNAIRE, null);
        log.info("Compte gestionnaire initial créé : {}", props.adminEmail());
    }
}

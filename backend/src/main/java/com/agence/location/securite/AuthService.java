package com.agence.location.securite;

import com.agence.location.domain.Client;
import com.agence.location.domain.Role;
import com.agence.location.domain.Utilisateur;
import com.agence.location.repository.ClientRepository;
import com.agence.location.repository.UtilisateurRepository;
import com.agence.location.service.ClientService;
import com.agence.location.service.RegleMetierException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UtilisateurRepository utilisateurs;
    private final ClientService clientService;
    private final ClientRepository clientRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final SecuriteProperties props;
    private final Clock clock;

    public AuthService(UtilisateurRepository utilisateurs, ClientService clientService,
                       ClientRepository clientRepository, PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder, SecuriteProperties props, Clock clock) {
        this.utilisateurs = utilisateurs;
        this.clientService = clientService;
        this.clientRepository = clientRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.props = props;
        this.clock = clock;
    }

    public Session connecter(String email, String motDePasse) {
        Utilisateur u = utilisateurs.findByEmailIgnoreCase(email == null ? "" : email.trim())
                .filter(Utilisateur::isActif)
                .filter(x -> passwordEncoder.matches(motDePasse == null ? "" : motDePasse, x.getMotDePasse()))
                .orElseThrow(IdentifiantsInvalidesException::new);
        return session(u);
    }

    /** Crée la fiche client et son compte de connexion, puis connecte directement le client. */
    @Transactional
    public Session inscrire(Inscription cmd) {
        if (utilisateurs.existsByEmailIgnoreCase(cmd.email().trim())) {
            throw new RegleMetierException("Un compte existe déjà avec l'e-mail " + cmd.email().trim() + ".");
        }
        // Client déjà connu de l'agence (saisi au comptoir) : on rattache le compte à sa fiche si le permis correspond.
        Client existant = clientRepository.findByEmailIgnoreCase(cmd.email().trim()).orElse(null);
        if (existant != null) {
            if (!existant.getNumeroPermis().equalsIgnoreCase(cmd.numeroPermis().trim())) {
                throw new RegleMetierException("Cet e-mail est déjà enregistré avec un autre numéro de permis. Contactez l'agence.");
            }
            return session(creerCompte(existant.getEmail(), cmd.motDePasse(), Role.CLIENT, existant));
        }
        Client c = new Client();
        c.setNom(cmd.nom().trim());
        c.setPrenom(cmd.prenom().trim());
        c.setEmail(cmd.email());
        c.setTelephone(cmd.telephone().trim());
        c.setNumeroPermis(cmd.numeroPermis());
        c.setDatePermis(cmd.datePermis());
        c.setDateNaissance(cmd.dateNaissance());
        c = clientService.creer(c);
        return session(creerCompte(c.getEmail(), cmd.motDePasse(), Role.CLIENT, c));
    }

    /** Crée un compte (utilisé par les données de démo et l'initialisation du premier gestionnaire). */
    @Transactional
    public Utilisateur creerCompte(String email, String motDePasse, Role role, Client client) {
        Utilisateur u = new Utilisateur();
        u.setEmail(email.trim().toLowerCase());
        u.setMotDePasse(passwordEncoder.encode(motDePasse));
        u.setRole(role);
        u.setClient(client);
        u.setNomAffiche(client != null ? client.getNomComplet() : email.trim());
        return utilisateurs.save(u);
    }

    public Session session(Utilisateur u) {
        Instant maintenant = clock.instant();
        Instant expiration = maintenant.plus(props.dureeJeton());
        Long clientId = u.getClient() == null ? null : u.getClient().getId();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("location-vehicules")
                .subject(u.getEmail())
                .issuedAt(maintenant)
                .expiresAt(expiration)
                .claim(SecuriteConfig.CLAIM_ROLE, u.getRole().name())
                .claim(SecuriteConfig.CLAIM_NOM, u.getNomAffiche());
        if (clientId != null) claims.claim(SecuriteConfig.CLAIM_CLIENT_ID, clientId);
        String jeton = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
        return new Session(jeton, expiration, u.getRole(), u.getNomAffiche(), u.getEmail(), clientId);
    }
}

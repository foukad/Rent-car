package com.agence.location.securite;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Deux chaînes de sécurité :
 * <ul>
 *   <li><b>/api/**</b> : sans session, authentification par jeton JWT (applications mobiles) ;</li>
 *   <li><b>le reste</b> : back-office Thymeleaf, formulaire de connexion réservé aux gestionnaires.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecuriteConfig {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_CLIENT_ID = "clientId";
    public static final String CLAIM_NOM = "nom";

    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/connexion", "/api/auth/inscription").permitAll()
                        // Webhook du prestataire de paiement : public, authentifié par sa signature
                        .requestMatchers(HttpMethod.POST, "/api/paiements/webhook").permitAll()
                        // Catalogue consultable avant de créer un compte
                        .requestMatchers(HttpMethod.GET, "/api/vehicules/disponibles").permitAll()
                        .requestMatchers("/api/moi/**").hasRole("CLIENT")
                        .requestMatchers("/api/auth/**").authenticated()
                        .anyRequest().hasRole("GESTIONNAIRE"))
                .oauth2ResourceServer(o -> o.jwt(jwt -> jwt.jwtAuthenticationConverter(convertisseurRoles())));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain backOffice(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/favicon.ico", "/error", "/h2-console/**").permitAll()
                        // Page de fin de paiement, et PV/photos via un lien signé temporaire
                        .requestMatchers("/paiement-termine.html").permitAll()
                        .requestMatchers(HttpMethod.GET, "/fichiers/**").permitAll()
                        .anyRequest().hasRole("GESTIONNAIRE"))
                .formLogin(Customizer.withDefaults())
                .logout(Customizer.withDefaults())
                .csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
                .headers(h -> h.frameOptions(f -> f.sameOrigin()));
        return http.build();
    }

    /** Le claim « role » (CLIENT / GESTIONNAIRE) devient l'autorité ROLE_CLIENT / ROLE_GESTIONNAIRE. */
    private static JwtAuthenticationConverter convertisseurRoles() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(CLAIM_ROLE);
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecretKey cleJwt(SecuriteProperties props) {
        return new SecretKeySpec(props.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey cleJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(cleJwt));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey cleJwt) {
        return NimbusJwtDecoder.withSecretKey(cleJwt).macAlgorithm(MacAlgorithm.HS256).build();
    }

    /** Utile pour la version web de l'application Flutter en développement ; sans effet sur iOS / Android. */
    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOriginPatterns(List.of("http://localhost:*", "http://127.0.0.1:*"));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}

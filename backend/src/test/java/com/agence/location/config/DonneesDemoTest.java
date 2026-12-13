package com.agence.location.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Le fichier donnees-demo.json est lisible et ses références (emails, immatriculations) existent. */
class DonneesDemoTest {

    @Test
    void fichierJsonValide() throws Exception {
        var jeu = DonneesDemo.lire(JsonMapper.builder().build(), new ClassPathResource("donnees-demo.json"));

        assertThat(jeu.vehicules()).hasSize(7);
        assertThat(jeu.clients()).hasSize(3);
        Set<String> emails = jeu.clients().stream().map(DonneesDemo.ClientDemo::email).collect(Collectors.toSet());
        Set<String> immats = jeu.vehicules().stream().map(DonneesDemo.VehiculeDemo::immatriculation).collect(Collectors.toSet());
        jeu.comptes().stream().filter(c -> c.client() != null).forEach(c -> assertThat(emails).contains(c.client()));
        jeu.reservations().forEach(r -> {
            assertThat(emails).contains(r.client());
            assertThat(immats).contains(r.vehicule());
        });
        assertThat(jeu.reservations().getFirst().depart().dommages()).singleElement()
                .satisfies(d -> assertThat(d.zone()).isEqualTo("Pare-chocs arrière"));
        assertThat(jeu.clients()).allSatisfy(c -> assertThat(c.datePermis() != null || c.permisDepuisMois() != null).isTrue());
    }
}

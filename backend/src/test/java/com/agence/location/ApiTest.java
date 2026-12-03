package com.agence.location;

import com.agence.location.domain.Client;
import com.agence.location.domain.TypeVehicule;
import com.agence.location.domain.Vehicule;
import com.agence.location.service.ClientService;
import com.agence.location.service.VehiculeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static com.agence.location.HorlogeDeTest.AUJOURDHUI;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(HorlogeDeTest.class)
@Transactional
class ApiTest {

    @Autowired WebApplicationContext context;
    @Autowired VehiculeService vehicules;
    @Autowired ClientService clients;

    MockMvc mvc;
    Vehicule master;
    Client client;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .defaultRequest(get("/").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE")))).build();
        master = vehicules.creer(Fixtures.vehicule(TypeVehicule.UTILITAIRE, "79.00"));
        client = clients.creer(Fixtures.client(AUJOURDHUI.minusYears(10)));
    }

    private String reservation(String debut, String fin) {
        return """
                {"clientId": %d, "vehiculeId": %d, "dateDebut": "%s", "dateFin": "%s"}
                """.formatted(client.getId(), master.getId(), debut, fin);
    }

    @Test
    void reserverPuisConflitEn409() throws Exception {
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                        .content(reservation("2027-01-10", "2027-01-12")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reference", startsWith("LOC-2027-")))
                .andExpect(jsonPath("$.montantPrevu").value(158.0))
                .andExpect(jsonPath("$.statut").value("RESERVEE"));

        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                        .content(reservation("2027-01-11", "2027-01-13")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail", containsString("déjà réservé")));
    }

    @Test
    void disponibilitesFiltreesParType() throws Exception {
        mvc.perform(get("/api/vehicules/disponibles")
                        .param("debut", "2027-01-10").param("fin", "2027-01-12").param("type", "UTILITAIRE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].immatriculation", hasItem(master.getImmatriculation())))
                .andExpect(jsonPath("$[*].type", everyItem(is("UTILITAIRE"))));
    }

    @Test
    void validationEn400() throws Exception {
        mvc.perform(post("/api/clients").contentType(MediaType.APPLICATION_JSON).content("{\"nom\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.email").exists());
    }

    @Test
    void ressourceIntrouvableEn404() throws Exception {
        mvc.perform(get("/api/reservations/999999")).andExpect(status().isNotFound());
    }

    @Test
    void pagesWebAccessibles() throws Exception {
        for (String page : new String[]{"/", "/vehicules", "/clients", "/reservations", "/reservations/nouvelle?debut=2027-01-10&fin=2027-01-12",
                "/vehicules/nouveau", "/clients/nouveau", "/vehicules/" + master.getId(), "/clients/" + client.getId()}) {
            mvc.perform(get(page).with(user("gestionnaire").roles("GESTIONNAIRE"))).andExpect(status().isOk());
        }
    }
}

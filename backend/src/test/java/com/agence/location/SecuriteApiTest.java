package com.agence.location;

import com.agence.location.domain.Client;
import com.agence.location.domain.Role;
import com.agence.location.domain.TypeVehicule;
import com.agence.location.domain.Vehicule;
import com.agence.location.securite.AuthService;
import com.agence.location.service.ClientService;
import com.agence.location.service.VehiculeService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static com.agence.location.HorlogeDeTest.AUJOURDHUI;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Authentification JWT de bout en bout : vrais jetons émis par /api/auth. */
@SpringBootTest
@ActiveProfiles("test")
@Import(HorlogeDeTest.class)
@Transactional
class SecuriteApiTest {

    @Autowired WebApplicationContext context;
    @Autowired VehiculeService vehicules;
    @Autowired ClientService clients;
    @Autowired AuthService comptes;

    MockMvc mvc;
    Vehicule clio;
    Client autreClient;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        clio = vehicules.creer(Fixtures.vehicule(TypeVehicule.VOITURE, "40.00"));
        autreClient = clients.creer(Fixtures.client(AUJOURDHUI.minusYears(5)));
        comptes.creerCompte(autreClient.getEmail(), "motdepasse", Role.CLIENT, autreClient);
        comptes.creerCompte("chef@agence.fr", "gestion123", Role.GESTIONNAIRE, null);
    }

    private String connexion(String email, String mdp) throws Exception {
        String json = mvc.perform(post("/api/auth/connexion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"motDePasse\":\"%s\"}".formatted(email, mdp)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(json, "$.jeton");
    }

    private String inscription() throws Exception {
        String json = mvc.perform(post("/api/auth/inscription").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"Nouveau","prenom":"Sam","email":"sam@example.com","telephone":"0600000001",
                                 "numeroPermis":"NP123","datePermis":"2015-01-01","motDePasse":"secret123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.clientId").isNumber())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(json, "$.jeton");
    }

    @Test
    void sansJetonLApiRepond401() throws Exception {
        mvc.perform(get("/api/reservations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/moi/reservations")).andExpect(status().isUnauthorized());
    }

    @Test
    void catalogueConsultableSansCompte() throws Exception {
        mvc.perform(get("/api/vehicules/disponibles").param("debut", "2027-01-10").param("fin", "2027-01-12"))
                .andExpect(status().isOk());
    }

    @Test
    void mauvaisMotDePasseEn401() throws Exception {
        mvc.perform(post("/api/auth/connexion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"chef@agence.fr\",\"motDePasse\":\"faux\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail", containsString("incorrect")));
    }

    @Test
    void unClientNAccedePasAuxEcransGestionnaire() throws Exception {
        String jeton = connexion(autreClient.getEmail(), "motdepasse");
        mvc.perform(get("/api/tableau-de-bord").header(HttpHeaders.AUTHORIZATION, jeton)).andExpect(status().isForbidden());
        mvc.perform(get("/api/clients").header(HttpHeaders.AUTHORIZATION, jeton)).andExpect(status().isForbidden());
    }

    @Test
    void leGestionnaireAccedeAuTableauDeBordMaisPasALEspaceClient() throws Exception {
        String jeton = connexion("chef@agence.fr", "gestion123");
        mvc.perform(get("/api/tableau-de-bord").header(HttpHeaders.AUTHORIZATION, jeton)).andExpect(status().isOk());
        mvc.perform(get("/api/moi/reservations").header(HttpHeaders.AUTHORIZATION, jeton)).andExpect(status().isForbidden());
    }

    @Test
    void leClientReserveVoitSesReservationsEtPasCellesDesAutres() throws Exception {
        String sam = inscription();
        String json = mvc.perform(post("/api/moi/reservations").header(HttpHeaders.AUTHORIZATION, sam)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehiculeId\":%d,\"dateDebut\":\"2027-01-10\",\"dateFin\":\"2027-01-12\"}".formatted(clio.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.client").value("Sam Nouveau"))
                .andExpect(jsonPath("$.montantPrevu").value(80.0))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(json, "$.id");

        mvc.perform(get("/api/moi/reservations").header(HttpHeaders.AUTHORIZATION, sam))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        String autre = connexion(autreClient.getEmail(), "motdepasse");
        mvc.perform(get("/api/moi/reservations/" + id).header(HttpHeaders.AUTHORIZATION, autre)).andExpect(status().isNotFound());
        mvc.perform(post("/api/moi/reservations/" + id + "/annulation").header(HttpHeaders.AUTHORIZATION, autre))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/moi/reservations/" + id + "/annulation").header(HttpHeaders.AUTHORIZATION, sam))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULEE"));
    }

    @Test
    void inscriptionRattacheUnClientExistantSiLePermisCorrespond() throws Exception {
        Client connu = clients.creer(Fixtures.client(AUJOURDHUI.minusYears(3)));
        mvc.perform(post("/api/auth/inscription").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"X","prenom":"Y","email":"%s","telephone":"0600000002",
                                 "numeroPermis":"%s","datePermis":"2015-01-01","motDePasse":"secret123"}
                                """.formatted(connu.getEmail(), connu.getNumeroPermis())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clientId").value(connu.getId().intValue()));
    }

    @Test
    void backOfficeRedirigeVersLaConnexion() throws Exception {
        mvc.perform(get("/vehicules")).andExpect(status().is3xxRedirection());
    }
}

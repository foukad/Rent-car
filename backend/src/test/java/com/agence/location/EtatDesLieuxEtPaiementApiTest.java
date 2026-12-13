package com.agence.location;

import com.agence.location.domain.Client;
import com.agence.location.domain.Reservation;
import com.agence.location.domain.TypeVehicule;
import com.agence.location.domain.Vehicule;
import com.agence.location.service.ClientService;
import com.agence.location.service.NouvelleReservation;
import com.agence.location.service.ReservationService;
import com.agence.location.service.VehiculeService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.net.URI;

import static com.agence.location.EtatDesLieuxEtPaiementTest.PDF;
import static com.agence.location.HorlogeDeTest.AUJOURDHUI;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(HorlogeDeTest.class)
@Transactional
class EtatDesLieuxEtPaiementApiTest {

    @Autowired WebApplicationContext context;
    @Autowired VehiculeService vehicules;
    @Autowired ClientService clients;
    @Autowired ReservationService reservations;

    MockMvc mvc;
    Client client;
    Reservation reservation;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Vehicule v = vehicules.creer(Fixtures.vehicule(TypeVehicule.VOITURE, "50.00"));
        client = clients.creer(Fixtures.client(AUJOURDHUI.minusYears(8)));
        reservation = reservations.reserver(new NouvelleReservation(client.getId(), v.getId(), AUJOURDHUI, AUJOURDHUI.plusDays(2), null));
    }

    private static RequestPostProcessor gestionnaire() {
        return jwt().jwt(j -> j.subject("agent@agence.fr")).authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"));
    }

    private static RequestPostProcessor client(Long clientId) {
        return jwt().jwt(j -> j.claim("clientId", clientId)).authorities(new SimpleGrantedAuthority("ROLE_CLIENT"));
    }

    @Test
    void departAvecEtatDesLieuxPuisPvEtLienDeTelechargement() throws Exception {
        Long id = reservation.getId();
        mvc.perform(post("/api/reservations/{id}/depart", id).with(gestionnaire()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kilometrage": 10020, "carburant": 8, "proprete": "PROPRE",
                                 "dommages": [{"zone": "Jante avant gauche", "gravite": "LEGER"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kmDepart").value(10020))
                .andExpect(jsonPath("$.etatsDesLieux[0].moment").value("DEPART"))
                .andExpect(jsonPath("$.etatsDesLieux[0].realisePar").value("agent@agence.fr"))
                .andExpect(jsonPath("$.etatsDesLieux[0].dommages[0].zone").value("Jante avant gauche"));

        String pv = mvc.perform(multipart("/api/reservations/{id}/etats-des-lieux/DEPART/pv", id).with(gestionnaire())
                        .file(new MockMultipartFile("fichier", "PV départ.pdf", "application/pdf", PDF)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("PV_PDF"))
                .andReturn().getResponse().getContentAsString();
        Integer pieceId = JsonPath.read(pv, "$.id");

        mvc.perform(multipart("/api/reservations/{id}/etats-des-lieux/DEPART/photos", id).with(gestionnaire())
                        .file(new MockMultipartFile("fichier", "x.jpg", "image/jpeg", "pas une image".getBytes())))
                .andExpect(status().isConflict());

        // Le client voit le PV de sa location et obtient un lien signé
        String lien = mvc.perform(get("/api/moi/reservations/{id}/pieces/{p}/lien", id, pieceId).with(client(client.getId())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        URI url = URI.create(JsonPath.read(lien, "$.url"));
        mvc.perform(get(url.getPath() + "?" + url.getRawQuery()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", startsWith("inline")))
                .andExpect(content().bytes(PDF));
        mvc.perform(get(url.getPath() + "?expire=9999999999&signature=falsifiee")).andExpect(status().isForbidden());

        // Back-office : fiche avec les états des lieux et accès direct au PV
        mvc.perform(get("/reservations/{id}", id).with(user("gestionnaire").roles("GESTIONNAIRE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PV départ.pdf")));
        mvc.perform(get("/reservations/{id}/pieces/{p}", id, pieceId).with(user("gestionnaire").roles("GESTIONNAIRE")))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PDF));

        // Un autre client ne voit rien
        mvc.perform(get("/api/moi/reservations/{id}/pieces/{p}/lien", id, pieceId).with(client(-1L)))
                .andExpect(status().isNotFound());
    }

    @Test
    void clientPaieEnLigneEtPreautoriseLaCaution() throws Exception {
        Long id = reservation.getId();
        mvc.perform(post("/api/moi/reservations/{id}/caution/preautorisation", id).with(client(client.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nature").value("CAUTION"))
                .andExpect(jsonPath("$.statut").value("AUTORISEE"))
                .andExpect(jsonPath("$.montant").value(800.0));

        mvc.perform(post("/api/moi/reservations/{id}/paiement-en-ligne", id).with(client(client.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("PAYEE"));

        mvc.perform(get("/api/moi/reservations/{id}", id).with(client(client.getId())))
                .andExpect(jsonPath("$.resteAPayer").value(0))
                .andExpect(jsonPath("$.statutCaution").value("AUTORISEE"))
                .andExpect(jsonPath("$.cautionPreautorisee").value(800.0))
                .andExpect(jsonPath("$.transactions", hasSize(2)));

        mvc.perform(post("/api/moi/reservations/{id}/paiement-en-ligne", id).with(client(-1L)))
                .andExpect(status().isNotFound());
    }

    @Test
    void regularisationDeCautionParLeGestionnaire() throws Exception {
        Long id = reservation.getId();
        mvc.perform(post("/api/reservations/{id}/caution/preautorisation", id).with(gestionnaire()))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/reservations/{id}/caution/regularisation", id).with(gestionnaire())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"retenue\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("LIBEREE"));
    }

    @Test
    void webhookPublicEtClientInterditSurLesRoutesGestionnaire() throws Exception {
        mvc.perform(post("/api/paiements/webhook").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/reservations/{id}/caution/regularisation", reservation.getId()).with(client(client.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"retenue\": 0}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/notifications").with(client(client.getId()))).andExpect(status().isForbidden());
    }
}

package com.agence.location;

import com.agence.location.domain.*;
import com.agence.location.service.*;
import com.agence.location.service.fichier.LiensFichiers;
import com.agence.location.service.paiement.PaiementEnLigneService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.agence.location.HorlogeDeTest.AUJOURDHUI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(HorlogeDeTest.class)
@Transactional
class EtatDesLieuxEtPaiementTest {

    static final byte[] PDF = "%PDF-1.7\n1 0 obj <<>> endobj\n%%EOF".getBytes(StandardCharsets.US_ASCII);
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    @Autowired ReservationService reservations;
    @Autowired EtatDesLieuxService etatsDesLieux;
    @Autowired PaiementEnLigneService paiements;
    @Autowired VehiculeService vehicules;
    @Autowired ClientService clients;
    @Autowired LiensFichiers liens;

    Vehicule clio;
    Client client;

    @BeforeEach
    void setUp() {
        clio = vehicules.creer(Fixtures.vehicule(TypeVehicule.VOITURE, "40.00"));
        client = clients.creer(Fixtures.client(AUJOURDHUI.minusYears(5)));
    }

    private Reservation reserver(int dansJours, int duree) {
        return reservations.reserver(new NouvelleReservation(client.getId(), clio.getId(),
                AUJOURDHUI.plusDays(dansJours), AUJOURDHUI.plusDays(dansJours + duree), null));
    }

    private Reservation demarrer(Reservation r) {
        return reservations.demarrer(r.getId(), new EtatDesLieuxSaisi(10_050, 8, Proprete.PROPRE,
                List.of(new DommageSaisi("Pare-chocs arrière", "Rayure 5 cm", GraviteDommage.LEGER, false)),
                "RAS"), "agent@agence.fr");
    }

    // ------------------------------------------------------------------ États des lieux

    @Test
    void departAvecEtatDesLieuxReprendLeKilometrageReleve() {
        Reservation r = demarrer(reserver(0, 3));

        assertThat(r.getKmDepart()).isEqualTo(10_050);
        assertThat(r.getVehicule().getKilometrage()).isEqualTo(10_050);
        EtatDesLieux edl = r.etatDesLieux(MomentEtatDesLieux.DEPART).orElseThrow();
        assertThat(edl.getCarburant()).isEqualTo(8);
        assertThat(edl.getRealisePar()).isEqualTo("agent@agence.fr");
        assertThat(edl.getDommages()).singleElement().satisfies(d -> assertThat(d.isNouveau()).isFalse());
    }

    @Test
    void refuseUnKilometrageDeDepartInferieurAuCompteur() {
        Reservation r = reserver(0, 3);
        assertThatThrownBy(() -> reservations.demarrer(r.getId(),
                new EtatDesLieuxSaisi(9_000, 8, null, null, null), "agent@agence.fr"))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("inférieur");
    }

    @Test
    void retourFactureLeCarburantManquantEtMarqueLesNouveauxDommages() {
        Reservation r = demarrer(reserver(0, 3));
        reservations.cloturer(r.getId(), new RetourVehicule(10_400, AUJOURDHUI.plusDays(3), new BigDecimal("150"),
                "Choc portière", false, 6, Proprete.CORRECT, List.of(
                new DommageSaisi("Pare-chocs arrière", "Rayure 5 cm", GraviteDommage.LEGER, false),
                new DommageSaisi("Portière avant droite", "Enfoncement", GraviteDommage.MOYEN, true))), "agent@agence.fr");

        assertThat(r.getFraisCarburant()).isEqualByComparingTo("30.00"); // 2 huitièmes × 15 €
        assertThat(r.getMontantTotal()).isEqualByComparingTo("300.00"); // 120 + 150 dommages + 30 carburant
        EtatDesLieux retour = r.etatDesLieux(MomentEtatDesLieux.RETOUR).orElseThrow();
        assertThat(retour.getNombreDommagesNouveaux()).isEqualTo(1);
        assertThat(retour.getKilometrage()).isEqualTo(10_400);
    }

    @Test
    void pvEnPdfUniquementEtRemplaceLePrecedent() {
        Reservation r = demarrer(reserver(0, 3));

        PieceJointe pv1 = etatsDesLieux.ajouterPiece(r.getId(), MomentEtatDesLieux.DEPART, TypePieceJointe.PV_PDF, "pv.pdf", PDF);
        assertThat(pv1.getTypeContenu()).isEqualTo("application/pdf");
        etatsDesLieux.ajouterPiece(r.getId(), MomentEtatDesLieux.DEPART, TypePieceJointe.PV_PDF, "pv-signe.pdf", PDF);
        EtatDesLieux edl = r.etatDesLieux(MomentEtatDesLieux.DEPART).orElseThrow();
        assertThat(edl.getPv()).get().extracting(PieceJointe::getNomOrigine).isEqualTo("pv-signe.pdf");
        assertThat(edl.getPieces()).hasSize(1);

        assertThatThrownBy(() -> etatsDesLieux.ajouterPiece(r.getId(), MomentEtatDesLieux.DEPART,
                TypePieceJointe.PV_PDF, "faux.pdf", PNG))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("PDF");
        assertThat(etatsDesLieux.ajouterPiece(r.getId(), MomentEtatDesLieux.DEPART, TypePieceJointe.PHOTO,
                "../../etc/photo.png", PNG).getNomOrigine()).doesNotContain("/");
    }

    @Test
    void pasDePieceSansEtatDesLieux() {
        Reservation r = reserver(0, 3);
        assertThatThrownBy(() -> etatsDesLieux.ajouterPiece(r.getId(), MomentEtatDesLieux.RETOUR,
                TypePieceJointe.PV_PDF, "pv.pdf", PDF))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void lienSigneValideUniquementPourSaPiece() {
        String chemin = liens.chemin(42L);
        long expire = Long.parseLong(chemin.replaceAll(".*expire=(\\d+).*", "$1"));
        String signature = chemin.replaceAll(".*signature=", "");

        assertThat(liens.valide(42L, expire, signature)).isTrue();
        assertThat(liens.valide(43L, expire, signature)).isFalse();
        assertThat(liens.valide(42L, expire + 1, signature)).isFalse();
    }

    // ------------------------------------------------------------------ Paiement et caution (prestataire simulé)

    @Test
    void paiementEnLigneDuResteAPayer() {
        Reservation r = reserver(2, 3);

        TransactionEnLigne t = paiements.payer(r.getId(), null);

        assertThat(t.getStatut()).isEqualTo(StatutTransaction.PAYEE);
        assertThat(t.getPrestataire()).isEqualTo("simulation");
        assertThat(r.getResteAPayer()).isEqualByComparingTo("0");
        assertThat(r.getPaiements()).singleElement().extracting(Paiement::getType).isEqualTo(TypePaiement.SOLDE);
        assertThatThrownBy(() -> paiements.payer(r.getId(), null)).hasMessageContaining("plus rien à payer");
    }

    @Test
    void cautionPreautoriseeTropTotEstRefusee() {
        Reservation r = reserver(5, 3);
        assertThatThrownBy(() -> paiements.preautoriserCaution(r.getId()))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("à partir du");
    }

    @Test
    void cautionRetenuePartiellementAuRetour() {
        Reservation r = reserver(1, 2);
        TransactionEnLigne caution = paiements.preautoriserCaution(r.getId());
        assertThat(caution.getStatut()).isEqualTo(StatutTransaction.AUTORISEE);
        assertThat(r.getCautionPreautorisee()).isEqualByComparingTo("800");
        assertThatThrownBy(() -> paiements.preautoriserCaution(r.getId())).hasMessageContaining("déjà");

        paiements.payer(r.getId(), null);                       // 80 € de location réglés
        Reservation depart = demarrer(r);
        reservations.cloturer(depart.getId(), new RetourVehicule(10_300, AUJOURDHUI.plusDays(3), new BigDecimal("120"),
                null, false, 7, Proprete.PROPRE, List.of()), "agent@agence.fr");
        // Reste dû : 120 € de dommages + 15 € de carburant
        assertThat(r.getRetenueCautionProposee()).isEqualByComparingTo("135.00");
        assertThatThrownBy(() -> paiements.regulariserCaution(r.getId(), new BigDecimal("500")))
                .hasMessageContaining("reste à payer");

        TransactionEnLigne regularisee = paiements.regulariserCaution(r.getId(), new BigDecimal("135.00"));

        assertThat(regularisee.getStatut()).isEqualTo(StatutTransaction.CAPTUREE);
        assertThat(regularisee.getMontantCapture()).isEqualByComparingTo("135.00");
        assertThat(r.getResteAPayer()).isEqualByComparingTo("0");
        assertThat(r.getCautionPreautorisee()).isEqualByComparingTo("0");
        assertThat(r.getPaiements()).extracting(Paiement::getType).contains(TypePaiement.RETENUE_CAUTION);
    }

    @Test
    void cautionLibereeSansRetenue() {
        Reservation r = reserver(0, 2);
        paiements.preautoriserCaution(r.getId());

        TransactionEnLigne t = paiements.regulariserCaution(r.getId(), BigDecimal.ZERO);

        assertThat(t.getStatut()).isEqualTo(StatutTransaction.LIBEREE);
        assertThat(r.getCautionPreautorisee()).isEqualByComparingTo("0");
        assertThatThrownBy(() -> paiements.regulariserCaution(r.getId(), BigDecimal.ZERO))
                .hasMessageContaining("Aucune caution");
    }

    @Test
    void retenueManuelleInterdite() {
        Reservation r = reserver(0, 2);
        assertThatThrownBy(() -> reservations.enregistrerPaiement(r.getId(),
                new NouveauPaiement(BigDecimal.TEN, ModePaiement.CARTE, TypePaiement.RETENUE_CAUTION, null)))
                .isInstanceOf(RegleMetierException.class);
    }
}

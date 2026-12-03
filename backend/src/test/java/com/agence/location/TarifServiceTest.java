package com.agence.location;

import com.agence.location.config.LocationProperties;
import com.agence.location.service.TarifService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class TarifServiceTest {

    private final TarifService tarif = new TarifService(
            new LocationProperties(200, new BigDecimal("0.25"), new BigDecimal("1.5"), 1, 2));

    private static final LocalDate LUNDI = LocalDate.of(2027, 1, 4);

    @Test
    void factureAuMoinsUnJour() {
        assertThat(tarif.joursFactures(LUNDI, LUNDI)).isEqualTo(1);
        assertThat(tarif.joursFactures(LUNDI, LUNDI.plusDays(3))).isEqualTo(3);
        assertThat(tarif.montantPrevu(new BigDecimal("39.90"), LUNDI, LUNDI.plusDays(3))).isEqualByComparingTo("119.70");
    }

    @Test
    void fraisDeRetardMajores() {
        // 2 jours de retard à 40 € x 1,5
        assertThat(tarif.fraisRetard(new BigDecimal("40"), LUNDI, LUNDI.plusDays(2))).isEqualByComparingTo("120.00");
        assertThat(tarif.fraisRetard(new BigDecimal("40"), LUNDI, LUNDI.minusDays(1))).isEqualByComparingTo("0");
    }

    @Test
    void kilometresAuDelaDuForfait() {
        // 3 jours => 600 km inclus ; 750 parcourus => 150 x 0,25
        assertThat(tarif.fraisKilometrage(750, LUNDI, LUNDI.plusDays(3), LUNDI.plusDays(3))).isEqualByComparingTo("37.50");
        assertThat(tarif.fraisKilometrage(500, LUNDI, LUNDI.plusDays(3), LUNDI.plusDays(3))).isEqualByComparingTo("0");
        // un jour de retard ajoute 200 km au forfait
        assertThat(tarif.fraisKilometrage(750, LUNDI, LUNDI.plusDays(3), LUNDI.plusDays(4))).isEqualByComparingTo("0");
    }

    @Test
    void ancienneteDePermis() {
        assertThat(tarif.permisSuffisant(LUNDI.minusYears(1), LUNDI, false)).isTrue();
        assertThat(tarif.permisSuffisant(LUNDI.minusYears(1), LUNDI, true)).isFalse();
        assertThat(tarif.permisSuffisant(LUNDI.minusYears(2), LUNDI, true)).isTrue();
    }
}

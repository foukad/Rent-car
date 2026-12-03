package com.agence.location.service;

import com.agence.location.config.LocationProperties;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Calculs tarifaires purs (sans accès base) pour être facilement testables. */
@Service
public class TarifService {

    private final LocationProperties props;

    public TarifService(LocationProperties props) {
        this.props = props;
    }

    /** Nombre de jours facturés : du 3 au 5 = 2 jours ; même jour = 1 jour. */
    public long joursFactures(LocalDate debut, LocalDate fin) {
        return Math.max(1, ChronoUnit.DAYS.between(debut, fin));
    }

    public BigDecimal montantPrevu(BigDecimal tarifJournalier, LocalDate debut, LocalDate fin) {
        return arrondi(tarifJournalier.multiply(BigDecimal.valueOf(joursFactures(debut, fin))));
    }

    public long joursRetard(LocalDate finPrevue, LocalDate retourEffectif) {
        return Math.max(0, ChronoUnit.DAYS.between(finPrevue, retourEffectif));
    }

    public BigDecimal fraisRetard(BigDecimal tarifJournalier, LocalDate finPrevue, LocalDate retourEffectif) {
        long jours = joursRetard(finPrevue, retourEffectif);
        return arrondi(tarifJournalier
                .multiply(props.majorationRetard())
                .multiply(BigDecimal.valueOf(jours)));
    }

    public long kmInclus(LocalDate debut, LocalDate finPrevue, LocalDate retourEffectif) {
        long jours = joursFactures(debut, finPrevue) + joursRetard(finPrevue, retourEffectif);
        return jours * props.kmInclusParJour();
    }

    public BigDecimal fraisKilometrage(int kmParcourus, LocalDate debut, LocalDate finPrevue, LocalDate retourEffectif) {
        long depassement = Math.max(0, kmParcourus - kmInclus(debut, finPrevue, retourEffectif));
        return arrondi(props.prixKmSupplementaire().multiply(BigDecimal.valueOf(depassement)));
    }

    public boolean permisSuffisant(LocalDate datePermis, LocalDate dateDebut, boolean utilitaire) {
        int annees = utilitaire ? props.anneesPermisUtilitaire() : props.anneesPermisVoiture();
        return !datePermis.plusYears(annees).isAfter(dateDebut);
    }

    public int anneesPermisRequises(boolean utilitaire) {
        return utilitaire ? props.anneesPermisUtilitaire() : props.anneesPermisVoiture();
    }

    private static BigDecimal arrondi(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}

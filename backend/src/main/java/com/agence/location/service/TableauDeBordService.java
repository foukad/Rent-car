package com.agence.location.service;

import com.agence.location.domain.StatutReservation;
import com.agence.location.domain.StatutVehicule;
import com.agence.location.repository.PaiementRepository;
import com.agence.location.repository.ReservationRepository;
import com.agence.location.repository.VehiculeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Service
@Transactional(readOnly = true)
public class TableauDeBordService {

    private final VehiculeRepository vehiculeRepository;
    private final ReservationRepository reservationRepository;
    private final PaiementRepository paiementRepository;
    private final Clock clock;

    public TableauDeBordService(VehiculeRepository vehiculeRepository, ReservationRepository reservationRepository,
                                PaiementRepository paiementRepository, Clock clock) {
        this.vehiculeRepository = vehiculeRepository;
        this.reservationRepository = reservationRepository;
        this.paiementRepository = paiementRepository;
        this.clock = clock;
    }

    public TableauDeBord calculer() {
        LocalDate aujourdhui = LocalDate.now(clock);
        LocalDate debutMois = aujourdhui.withDayOfMonth(1);
        long total = vehiculeRepository.count();
        long horsService = vehiculeRepository.countByStatut(StatutVehicule.HORS_SERVICE);
        long loues = vehiculeRepository.countByStatut(StatutVehicule.LOUE);
        long flotteActive = total - horsService;
        return new TableauDeBord(
                total,
                vehiculeRepository.countByStatut(StatutVehicule.DISPONIBLE),
                loues,
                vehiculeRepository.countByStatut(StatutVehicule.MAINTENANCE),
                reservationRepository.countByStatut(StatutReservation.EN_COURS),
                reservationRepository.countByStatut(StatutReservation.RESERVEE),
                paiementRepository.chiffreAffaires(debutMois.atStartOfDay(), debutMois.plusMonths(1).atStartOfDay()),
                flotteActive == 0 ? 0 : (int) Math.round(100.0 * loues / flotteActive),
                reservationRepository.departsDuJour(aujourdhui),
                reservationRepository.retoursAttendus(aujourdhui));
    }
}

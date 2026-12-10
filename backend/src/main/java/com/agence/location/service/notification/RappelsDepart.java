package com.agence.location.service.notification;

import com.agence.location.domain.Reservation;
import com.agence.location.repository.ReservationRepository;
import com.agence.location.service.EvenementReservation;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** Chaque jour (9 h par défaut), rappelle aux clients que leur location commence le lendemain. */
@Component
public class RappelsDepart {

    private final ReservationRepository reservations;
    private final ApplicationEventPublisher evenements;
    private final Clock clock;

    public RappelsDepart(ReservationRepository reservations, ApplicationEventPublisher evenements, Clock clock) {
        this.reservations = reservations;
        this.evenements = evenements;
        this.clock = clock;
    }

    @Scheduled(cron = "${location.notifications.cron-rappel:0 0 9 * * *}")
    @Transactional
    public int envoyerRappels() {
        int n = 0;
        for (Reservation r : reservations.aRappeler(LocalDate.now(clock).plusDays(1))) {
            r.setRappelEnvoye(true);
            evenements.publishEvent(new EvenementReservation(r.getId(), EvenementReservation.Type.RAPPEL_DEPART));
            n++;
        }
        return n;
    }
}

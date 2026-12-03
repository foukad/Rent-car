package com.agence.location;

import com.agence.location.domain.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

final class Fixtures {

    private static final AtomicInteger SEQ = new AtomicInteger();

    private Fixtures() {
    }

    static Vehicule vehicule(TypeVehicule type, String tarif) {
        int n = SEQ.incrementAndGet();
        Vehicule v = new Vehicule();
        v.setImmatriculation("TS-%03d-XX".formatted(n));
        v.setMarque("Renault");
        v.setModele(type == TypeVehicule.UTILITAIRE ? "Master" : "Clio");
        v.setType(type);
        v.setCarburant(Carburant.DIESEL);
        v.setPlaces(5);
        v.setKilometrage(10_000);
        v.setTarifJournalier(new BigDecimal(tarif));
        v.setCaution(new BigDecimal("800"));
        return v;
    }

    static Client client(LocalDate datePermis) {
        int n = SEQ.incrementAndGet();
        Client c = new Client();
        c.setNom("Test" + n);
        c.setPrenom("Client");
        c.setEmail("client" + n + "@example.com");
        c.setTelephone("0600000000");
        c.setNumeroPermis("P" + n);
        c.setDatePermis(datePermis);
        return c;
    }
}

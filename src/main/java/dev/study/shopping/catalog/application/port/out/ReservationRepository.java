package dev.study.shopping.catalog.application.port.out;

import dev.study.shopping.catalog.domain.Reservation;

import java.util.Optional;

/** Outbound port for inventory reservations. */
public interface ReservationRepository {

    Optional<Reservation> find(String orderId);

    void save(Reservation reservation);
}

package com.garage.inventory.reservation;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface ReservationRepository extends JpaRepository<Reservation, Long> {

	@Query("select r.id from Reservation r where r.status = PENDING order by r.id")
	List<Long> pending();

	/** The reservation is always locked before its parts. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r where r.id = :id")
	Optional<Reservation> lock(long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r where r.repairOrderId = :repairOrderId")
	Optional<Reservation> lockForOrder(long repairOrderId);

}

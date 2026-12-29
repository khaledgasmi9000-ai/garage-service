package com.garage.workshop.appointment;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

	/** Visits that need an action come first, soonest first. Then the others, latest first. */
	@Query("""
			select a from Appointment a
			where coalesce(a.scheduledAt, a.preferredAt) between :from and :to
			order by case a.status when REQUESTED then 1 when CONFIRMED then 2 else 3 end,
			         case when a.status in (REQUESTED, CONFIRMED) then coalesce(a.scheduledAt, a.preferredAt) end,
			         coalesce(a.scheduledAt, a.preferredAt) desc, a.id""")
	Page<Appointment> list(Instant from, Instant to, Pageable page);

	@Query("""
			select a from Appointment a
			where a.customer.id = :customerId and a.status in (REQUESTED, CONFIRMED)
			order by coalesce(a.scheduledAt, a.preferredAt), a.id""")
	List<Appointment> toCome(long customerId);

	long countByStatus(AppointmentStatus status);

	/** Confirmed visits whose car has not arrived yet. */
	@Query("""
			select count(a) from Appointment a
			where a.status = CONFIRMED and a.scheduledAt >= :from and a.scheduledAt < :before""")
	long countExpected(Instant from, Instant before);

	Optional<Appointment> findByTrackingToken(String token);

}

package com.garage.workshop.order;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.garage.workshop.appointment.Appointment;

public interface RepairOrderRepository extends JpaRepository<RepairOrder, Long> {

	/**
	 * @param mechanic Keycloak id, or null for every order
	 * @param key prepared by Search.key, like the columns compared with it
	 */
	@Query("""
			select o from RepairOrder o
			join o.appointment.vehicle v
			left join o.mechanic m
			where (:mechanic is null or m.keycloakId = :mechanic)
			  and o.status in :statuses
			  and (locate(:key, replace(lower(o.number), '-', '')) > 0
			       or locate(:key, replace(replace(replace(lower(v.plateNumber), ' ', ''), '-', ''), 'tu', '')) > 0)
			order by o.updatedAt desc, o.id desc""")
	Page<RepairOrder> search(String mechanic, Collection<OrderStatus> statuses, String key, Pageable page);

	/** The repairs of one company, with the same key as above. */
	@Query("""
			select o from RepairOrder o
			join o.appointment.vehicle v
			where o.appointment.customer.id = :customerId
			  and o.status in :statuses
			  and (locate(:key, replace(lower(o.number), '-', '')) > 0
			       or locate(:key, replace(replace(replace(lower(v.plateNumber), ' ', ''), '-', ''), 'tu', '')) > 0)
			order by o.updatedAt desc, o.id desc""")
	Page<RepairOrder> searchOfCustomer(long customerId, Collection<OrderStatus> statuses, String key, Pageable page);

	@Query("select o from RepairOrder o where o.appointment.customer.id = :customerId order by o.id desc")
	List<RepairOrder> ofCustomer(long customerId);

	record StatusCount(OrderStatus status, long number) {
	}

	@Query("select o.status, count(o) from RepairOrder o group by o.status")
	List<StatusCount> countByStatus();

	List<RepairOrder> findByAppointmentIn(Collection<Appointment> appointments);

	Optional<RepairOrder> findByAppointmentId(long appointmentId);

}
